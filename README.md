# Course Waitlist – Enrollment, Drop & FIFO Promotion (single offering)

A small, thread-safe Java service that manages **one course offering**: enrollment up to a capacity,
a FIFO waitlist when full, and automatic promotion of the earliest *eligible* waitlisted learner when a
seat opens. No starter project was supplied, so this uses the brief's minimal fallback: a plain
service library with an in-memory store (no frontend, no database, no framework).

## Requirements
* JDK 17 or newer
* Maven 3.8 or newer (JUnit 5 dependencies are downloaded on first run)

## Build and run the tests
```bash
mvn clean install
```

The candidate reports a successful `mvn clean install` after the DDD package refactor with **Apache Maven 3.10.0 and JDK 17**. The build ran **26 tests**: 22 functional tests and 4 concurrency tests, with 0 failures and 0 errors. Each concurrency test repeats its scenario 300 rounds. To run only the test phase, use `mvn test`.

## Run the demo
```bash
mvn -q compile exec:java -Dexec.mainClass=com.assessment.waitlist.demo.Demo
```
(Or run `com.assessment.waitlist.demo.Demo` from your IDE.)

## Spec-driven development

This repository uses the feature specification as the behavior contract. For a behavior change, update the spec and acceptance criteria first, record the design and invariants in the plan, break implementation into traceable tasks, then verify each criterion with focused tests. See [`spec.md`](specs/001-course-enrollment/spec.md), [`plan.md`](specs/001-course-enrollment/plan.md), and [`tasks.md`](specs/001-course-enrollment/tasks.md). Assessment-source boundaries and requirement-to-code/test links are in [`docs/ASSESSMENT_TRACEABILITY.md`](docs/ASSESSMENT_TRACEABILITY.md).

The code uses a lightweight Domain-Driven Design structure: `CourseOffering` is the aggregate root for capacity, enrollment, waitlist ordering, and their invariants. The application service coordinates request validation and the learner-record port; an infrastructure adapter supplies the in-memory learner records. This keeps the domain rules central without adding persistence, a framework, or extra bounded contexts.

## Layout
```
src/main/java/com/assessment/waitlist/
  domain/
    CourseOffering.java    aggregate root: offering config, enrolled set, FIFO waitlist, invariants
    EnrollmentResult.java  immutable result with promoted/skipped learners
    OfferingSnapshot.java  immutable offering view
    Status.java            outcome codes
  application/
    EnrollmentService.java use-case orchestration and request validation
    port/LearnerRecords.java transcript/learner-records interface
  infrastructure/
    InMemoryLearnerRecords.java in-memory adapter implementing the records port
  demo/
    Demo.java              composition root and scripted walkthrough
src/test/java/com/assessment/waitlist/application/
  EnrollmentServiceTest.java       functional tests
  EnrollmentConcurrencyTest.java   contention tests
docs/
  DESIGN.md            design specification, invariants, assumptions
  AI_USAGE_RECORD.md   prompts, accept/edit/reject log, verification evidence
  LIMITATIONS.md       limitations and follow-up risks
  ASSESSMENT_TRACEABILITY.md assessment source boundary and requirement mapping
specs/001-course-enrollment/
  spec.md              user stories, functional requirements, acceptance criteria
  plan.md              architecture, invariants, verification approach
  tasks.md             implementation tasks and completion evidence
```

## API at a glance
```java
import com.assessment.waitlist.application.EnrollmentService;
import com.assessment.waitlist.domain.CourseOffering;
import com.assessment.waitlist.domain.EnrollmentResult;
import com.assessment.waitlist.infrastructure.InMemoryLearnerRecords;
import java.util.Set;

InMemoryLearnerRecords records = new InMemoryLearnerRecords();
records.register("alice", Set.of("CS100"));
EnrollmentService svc = new EnrollmentService(new CourseOffering("CS200", 2, Set.of("CS100")), records);
EnrollmentResult r = svc.enroll("alice");   // ENROLLED | WAITLISTED | ALREADY_* | NOT_ELIGIBLE | INVALID_REQUEST
EnrollmentResult d = svc.drop("alice");     // DROPPED (+promoted/skipped) | LEFT_WAITLIST | NOT_ENROLLED | INVALID_REQUEST
svc.reconcile();                            // re-run promotion after learner records change
svc.snapshot();                             // immutable enrolled + waitlist view
```
Expected failures are returned as `EnrollmentResult` statuses, never thrown; only programmer/config
errors (e.g. capacity <= 0) throw `IllegalArgumentException`.
