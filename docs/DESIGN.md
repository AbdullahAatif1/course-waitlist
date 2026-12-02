# Design Specification – Course Waitlist

> This file records implementation-level design notes for the existing service. The feature contract and SDD workflow live in [`../specs/001-course-enrollment/spec.md`](../specs/001-course-enrollment/spec.md), [`plan.md`](../specs/001-course-enrollment/plan.md), and [`tasks.md`](../specs/001-course-enrollment/tasks.md). Keep behavior requirements in the feature spec and update these notes when implementation details or invariants change.

## 1. Scope, domain boundary, and packages
One bounded context and one course offering. `domain.CourseOffering` is the aggregate root: it owns
the course id, capacity, prerequisites, enrolled learners, ordered waitlist, and the operations that
preserve aggregate invariants. `application.EnrollmentService` validates incoming requests and
coordinates the aggregate with the outbound `application.port.LearnerRecords` interface.
`infrastructure.InMemoryLearnerRecords` implements that interface as a stand-in for an external
transcript system. `demo.Demo` wires the application service and adapter. Out of scope (per brief):
frontend, catalog, payments, identity, multi-term, deployment, database, configurable policy engine.

## 2. Data model
| State | Type | Why |
|---|---|---|
| `enrolled` (inside `CourseOffering`) | `LinkedHashSet<String>` | O(1) membership, no duplicates by construction, enrollment order kept |
| `waitlist` (inside `CourseOffering`) | `LinkedHashSet<String>` | same, plus stable FIFO order and O(1) removal |
Learner is identified by a non-blank string id. No domain class for learners is needed at this size.

## 3. API and results
Every call returns an immutable `EnrollmentResult(status, message, learnerId, promoted, skipped)`.

| Status | Meaning | State changed? |
|---|---|---|
| ENROLLED / WAITLISTED | success | yes |
| DROPPED / LEFT_WAITLIST | success | yes |
| ALREADY_ENROLLED / ALREADY_WAITLISTED | duplicate request | no |
| NOT_ELIGIBLE | prerequisites not met | no |
| INVALID_REQUEST | null/blank id, or unknown learner on enroll | no |
| NOT_ENROLLED | drop for learner in neither list (includes repeated drop) | no |

## 4. Assumptions (stated per the brief)
**Prerequisite rule.** A learner is eligible iff they have completed *all* of the offering's
prerequisite course ids (empty prerequisite set = everyone eligible). Learners unknown to the
`LearnerRecords` port are invalid requests.

**Ineligible learners.**
* At request time: an ineligible learner can neither enroll nor join the waitlist (`NOT_ELIGIBLE`).
* While waiting: eligibility is **re-checked at promotion time** because records can change after a
  learner joined. An ineligible learner at the front is **skipped but retained** in their original
  position (not removed). They are reported in `EnrollmentResult.skipped`. If they become eligible
  again, they are still ahead of everyone who joined after them.
* If nobody on the waitlist is eligible, the seat stays open and a new eligible requester may take it.

**Other.** Waitlist is unbounded. Dropping a waitlisted learner removes them from the queue. A learner
who drops and re-enrolls goes to the back of the queue if the course is full. The waitlist is
re-served before any new request (`enroll`), so a newcomer can't take a seat ahead of an eligible
waitlisted learner when a seat was left open by a skip.

## 5. Invariants (checked in tests via `checkInvariants()`)
1. `|enrolled| <= capacity`.
2. A learner is in at most one of `enrolled` / `waitlist`, and at most once in either.
3. Waitlist order is arrival order; only removal (promotion, drop, leave) changes it.
4. A seat is left open only if no waitlisted learner is currently eligible.
5. Failed/invalid/duplicate requests never mutate state; a repeated drop never promotes anyone.
6. Only eligible learners are ever promoted.

## 6. Waitlist promotion rule
`fillOpenSeats()` — while a seat is open: scan the waitlist from the front, pick the first eligible
learner, move them to `enrolled`; ineligible ones passed over are collected as `skipped` and left in
place. Stop when the course is full or nobody eligible remains. It is called after every successful
enrolled-drop, from `reconcile()`, and at the start of `enroll()`.

## 7. Concurrency and persistence
* The aggregate's single `ReentrantLock` guards reads/writes of both collections; each aggregate
  operation is one critical section, so drop and promotion are atomic and enroll's capacity check
  cannot interleave with another enrollment.
* `InMemoryLearnerRecords` uses a `ConcurrentHashMap` of immutable sets. It does not call back into
  the aggregate, avoiding a lock-order cycle.
* Request-shape and learner-existence checks happen in the application service before entering the
  aggregate. The aggregate receives eligibility as a predicate and owns all membership mutations.
* Persistence is in-memory only. A real adapter must preserve aggregate invariants transactionally
  (unique membership, capacity guard, and stable waitlist order). See `LIMITATIONS.md`.

## 8. Tradeoffs
* One aggregate and one coarse lock: suitable for one offering. A multi-offering service would use
  one aggregate/lock per offering and shared transactional persistence.
* Results as values instead of exceptions: callers must handle expected outcomes explicitly and
  invalid input can't corrupt state through exception paths.
* O(n) waitlist scan on promotion: fine for realistic waitlist sizes; trivial to optimize later.
* No policy engine: the single rule above is hard-coded and documented, as required.
