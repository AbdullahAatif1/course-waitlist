# Feature Specification: Single Offering Enrollment and FIFO Waitlist

**Status:** Specification draft; assessment review pending  
**Source:** Course Registration AI-Assisted Assessment brief. Requirement links are maintained in `docs/ASSESSMENT_TRACEABILITY.md`.

## 1. Purpose

Provide a small service for registering learners in one course offering. The service must enforce capacity, keep a FIFO waitlist, promote eligible learners when seats open, and remain correct when calls happen concurrently.

## 2. Actors and user stories

- **Learner:** As a learner, I can request a seat or join the waitlist so my request is recorded once.
- **Learner:** As an enrolled learner, I can drop the course so my seat can be offered to the next eligible learner.
- **Learner:** As a waitlisted learner, I can leave the waitlist so I no longer hold my place.
- **Registrar/records integration:** As a records provider, I can update completed courses and ask the service to reconcile open seats against current eligibility.
- **Calling application:** As a caller, I receive a structured result explaining whether a request succeeded, was rejected, or caused promotions.

## 3. Functional requirements

| ID | Requirement |
|---|---|
| FR-01 | The service manages one configured offering with a nonblank course identifier and positive capacity. |
| FR-02 | A known learner may enroll when they have completed every prerequisite and capacity remains. |
| FR-03 | A known, eligible learner who requests enrollment when the offering is full joins the end of the waitlist. |
| FR-04 | A learner cannot appear more than once or be enrolled and waitlisted at the same time. Duplicate requests return an explicit result and do not change state. |
| FR-05 | An unknown learner or null/blank learner id is rejected as an invalid request without changing enrollment state. |
| FR-06 | A learner missing any prerequisite cannot enroll or join the waitlist. |
| FR-07 | Dropping an enrolled learner frees a seat and promotes the earliest currently eligible waitlisted learner. |
| FR-08 | At promotion time, ineligible waitlisted learners are skipped and retained in their original relative order; scanning continues for the earliest eligible learner. |
| FR-09 | Dropping a waitlisted learner removes them from the queue. Dropping someone in neither collection returns `NOT_ENROLLED` and has no effect. |
| FR-10 | `reconcile()` checks open seats against current learner records and promotes eligible waitlisted learners. |
| FR-11 | Before accepting a new enrollment request into an open seat, the service serves any eligible waitlisted learners first. |
| FR-12 | The caller can obtain an immutable snapshot of enrolled learners, the waitlist, capacity, and available seats. |
| FR-13 | Every operation over enrollment and waitlist state is atomic with respect to concurrent callers. |

## 4. Business rules and decisions

1. Eligibility means the learner has completed **all** configured prerequisite course ids. An empty prerequisite set makes every known learner eligible.
2. Eligibility is checked when a learner requests enrollment and again when they are considered for promotion.
3. A learner who becomes ineligible while waiting keeps their queue position. They are skipped for that promotion attempt and can be promoted later if eligibility returns.
4. If no currently eligible waitlisted learner exists, an open seat may be taken by a new eligible requester.
5. The waitlist has no configured maximum. A learner who drops and later re-requests while full joins the back of the queue.
6. Expected request outcomes are represented by `Status` and `EnrollmentResult`; invalid service configuration is a programmer error and may throw `IllegalArgumentException`.

## 5. Acceptance criteria

- **AC-01 Capacity:** no operation leaves more learners enrolled than the offering capacity.
- **AC-02 Prerequisites:** a learner missing at least one prerequisite gets `NOT_ELIGIBLE`, with no state mutation.
- **AC-03 FIFO:** when several eligible learners are waiting, the earliest is promoted first.
- **AC-04 Skip and retain:** an ineligible learner before an eligible learner is reported in `skipped`, remains ahead in the queue, and does not block promotion of the eligible learner.
- **AC-05 Open seat:** if all waitlisted learners are ineligible, the seat remains open; a new eligible learner may take it.
- **AC-06 Reconciliation:** if a waitlisted learner becomes eligible while a seat is open, `reconcile()` promotes them.
- **AC-07 No queue jumping:** an eligible waitlisted learner is served before a new request when an open seat exists.
- **AC-08 Idempotent rejection:** duplicate, malformed, unknown, ineligible, and repeated-drop requests do not introduce duplicate membership or unintended promotions.
- **AC-09 Snapshot isolation:** a caller cannot mutate service state through a returned snapshot.
- **AC-10 Concurrent capacity:** simultaneous enrollments never exceed capacity and record each learner at most once.
- **AC-11 Concurrent drops:** each freed seat causes at most one promotion and leaves state within all invariants.

## 6. Out of scope

Multiple offerings, persistence, web/API or UI, authentication, payments, term/catalog management, notifications, promotion acceptance windows, configurable eligibility policies, waitlist expiry, and deployment infrastructure.

## 7. Open decisions

The skip-and-retain behavior is an explicit product assumption because the assessment needs a defined policy for a learner who becomes ineligible while waiting. A production system should validate this policy with its registrar/product owner.
