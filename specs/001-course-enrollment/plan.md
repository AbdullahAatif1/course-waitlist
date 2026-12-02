# Implementation Plan: Single Offering Enrollment

## Architecture

- Use the course-waitlist domain as one bounded context in a plain Java 17 library, with Maven and JUnit 5.
- `domain.CourseOffering` is the aggregate root. It owns offering configuration, enrollment and waitlist state, FIFO promotion, and the invariants that protect that state.
- `application.EnrollmentService` is the use-case/application service. It validates request shape, checks learner existence, and coordinates the aggregate with a learner-records port.
- `application.port.LearnerRecords` is the outbound interface for learner identity and completed-course data. `infrastructure.InMemoryLearnerRecords` is the in-memory adapter.
- `LinkedHashSet` inside the aggregate preserves enrollment and waitlist order while preventing duplicate membership.
- One `ReentrantLock` inside the aggregate protects every read/write of enrollment and waitlist state. A drop and any resulting promotion happen in one critical section.
- `EnrollmentResult`, `OfferingSnapshot`, and `Status` are domain value types returned to the application caller.
- `demo.Demo` is the composition root that wires the application service to the in-memory adapter.

## Promotion algorithm

While there is an open seat, walk the waitlist in arrival order. Record ineligible learners as skipped without removing or reordering them. Remove and enroll the first eligible learner, then continue until the offering is full or no eligible learner remains. Report promotions and skipped learners to the caller.

## Invariants

1. Enrolled count never exceeds configured capacity.
2. Enrolled and waitlisted memberships are disjoint and duplicate-free.
3. Waitlist order changes only through removal or appending a new request.
4. A seat can remain open only when no currently eligible waiter is available at the time of the scan.
5. Rejected requests do not mutate membership.
6. Only eligible learners are promoted.

## Verification approach

Map each acceptance criterion to functional or concurrency tests in `src/test/java/com/assessment/waitlist/application`. Exercise domain behavior through the application service, and use invariant checks and immutable snapshots for observable state. After architecture changes, rerun `mvn clean install`; see `tasks.md` and `docs/AI_USAGE_RECORD.md` for verification status.

## Known implementation tradeoffs

The adapter and aggregate state are intentionally in-memory and single-process. Promotion scans the waitlist linearly. See `docs/LIMITATIONS.md` before adapting it for production use.
