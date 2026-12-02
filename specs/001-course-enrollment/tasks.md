# Tasks: Single Offering Enrollment

| Task | Description | Status | Evidence |
|---|---|---|---|
| T-01 | Define offering configuration and learner-record contract | Complete | `domain/CourseOffering.java`, `application/port/LearnerRecords.java`, `infrastructure/InMemoryLearnerRecords.java` |
| T-02 | Implement application use cases and explicit enroll/drop outcomes | Complete | `application/EnrollmentService.java`, `domain/Status.java`, `domain/EnrollmentResult.java` |
| T-03 | Implement FIFO waitlist and skip-and-retain promotion in the aggregate | Complete | `domain/CourseOffering.fillOpenSeats()` and functional tests |
| T-04 | Implement reconciliation and immutable offering snapshot | Complete | `application/EnrollmentService.reconcile()`, `domain/OfferingSnapshot.java` |
| T-05 | Guard aggregate state and multi-step operations against concurrent calls | Complete | `domain/CourseOffering.java`, `EnrollmentConcurrencyTest.java` |
| T-06 | Cover acceptance behavior and aggregate invariants | Complete | `EnrollmentServiceTest.java`, `EnrollmentConcurrencyTest.java` |
| T-07 | Record assessment traceability, known limits, and AI assistance transparently | Complete | `docs/ASSESSMENT_TRACEABILITY.md`, `docs/LIMITATIONS.md`, `docs/AI_USAGE_RECORD.md` |
| T-08 | Run the Maven/JUnit suite locally before submission | Complete | Candidate reports successful `mvn clean install` with Apache Maven 3.10.0 and JDK 17; 26 tests passed, 0 failures, 0 errors. See `docs/AI_USAGE_RECORD.md`. |
| T-09 | Separate the domain aggregate, application service, learner-record port, and in-memory adapter | Complete | `domain/CourseOffering.java`, `application/EnrollmentService.java`, `application/port/LearnerRecords.java`, `infrastructure/InMemoryLearnerRecords.java` |
| T-10 | Re-run the Maven/JUnit suite after the DDD package refactor | Complete | Candidate reports successful `mvn clean install` after T-09 with Apache Maven 3.10.0 and JDK 17; 26 tests passed, 0 failures, 0 errors. |

## Change workflow for future work

1. Edit the feature specification first when behavior or scope changes.
2. Update the plan when architecture or invariants change.
3. Split implementation into tasks with acceptance criteria and file/test evidence.
4. Implement and add focused tests mapped to the criteria.
5. Update task status, limitations, and AI usage record based on what actually happened.
