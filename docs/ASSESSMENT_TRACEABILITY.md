# Assessment Traceability

## Source

The Course Registration AI-Assisted Assessment brief defines the assignment requirements. This traceability matrix connects the course-enrollment requirements to the specification, implementation tasks, source files, and verification cases.

The supplied PDF could not be fully text-extracted in this environment. The requirements below are the documented course-enrollment scope; compare the complete brief with `specs/001-course-enrollment/spec.md` before submission and add any omitted requirements to this matrix.

## Requirement-to-delivery matrix

| Requirement | Acceptance criteria | Implementation task | Implementation | Verification |
|---|---|---|---|---|
| Offering configuration, capacity, and learner records | FR-01, AC-01 | T-01 | `domain/CourseOffering`, `application/port/LearnerRecords`, `infrastructure/InMemoryLearnerRecords` | `EnrollmentServiceTest`, `EnrollmentConcurrencyTest` |
| Enrollment, waitlisting, eligibility, invalid and duplicate requests | FR-02–FR-06, AC-01, AC-02, AC-08 | T-02 | `application/EnrollmentService.enroll`, `domain/Status`, `domain/EnrollmentResult` | `EnrollmentServiceTest`, `EnrollmentConcurrencyTest` |
| FIFO promotion, skipped ineligible learners, and queue fairness | FR-07, FR-08, FR-11, AC-03–AC-05, AC-07 | T-03 | `domain/CourseOffering.fillOpenSeats` | `EnrollmentServiceTest` |
| Drop, waitlist removal, reconciliation, and snapshot | FR-09, FR-10, FR-12, AC-06, AC-08, AC-09 | T-04 | `application/EnrollmentService.drop`, `reconcile`, `snapshot`, `domain/OfferingSnapshot` | `EnrollmentServiceTest` |
| Atomic behavior under concurrent calls | FR-13, AC-10, AC-11 | T-05 | `domain/CourseOffering` lock and invariants | `EnrollmentConcurrencyTest` |
| Functional and concurrency acceptance coverage | AC-01–AC-11 | T-06 | Test suite | `EnrollmentServiceTest`, `EnrollmentConcurrencyTest` |

## Verification status

The candidate reports a successful `mvn clean install` after the DDD package refactor using Apache Maven 3.10.0 and JDK 17, with 26 tests passing and no failures or errors. See `docs/AI_USAGE_RECORD.md` for the verification record. The PDF should still be compared against the feature specification before submission because its complete text was not available for verification in this environment.
