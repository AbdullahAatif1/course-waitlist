# AI Usage Record

## How AI was used

Generative AI was used as a coding and documentation assistant during a spec-driven workflow: understand the assessment, turn the requirement into a behavior specification, derive implementation tasks, implement against those tasks, and review the result against acceptance criteria.

The prompt and response summaries below are written as a clear record of that workflow, based on the resulting repository artifacts. The prompts are polished reconstructions, not guaranteed verbatim transcripts of earlier conversations. Update this record if the original prompt history becomes available or if any summary does not match the work actually performed. AI output was treated as a proposal; the candidate remains responsible for checking the assessment, code, and test results.

## AI contributions and candidate decisions

This section records concrete contributions and what was accepted, changed, or rejected. The earlier project log identifies Claude (Anthropic) as the assistant for the initial implementation. OpenAI Codex was used for the SDD documentation work recorded here. The initial implementation decisions and verification notes below were recorded in the project's earlier AI usage log; they are preserved as historical project evidence and have not been rerun or independently confirmed in this documentation session.

| SDD stage | AI contribution | Candidate action | Outcome |
|---|---|---|---|
| Requirement analysis and solution approach | The earlier assistant proposed a Python service with an in-memory store and `unittest`, based on the minimal service-library interpretation of the brief. | Rejected the language proposal and selected Java for the submission. | The Python proposal was not retained. |
| Design and task planning | The assistant proposed a Java 17 Maven/JUnit 5 structure, including `EnrollmentService`, `CourseOffering`, `LearnerRecords`, result/status types, and immutable snapshots. | Accepted the service boundary and core type breakdown. | Implemented as the current Maven project structure. |
| Policy decisions | The assistant proposed rejecting ineligible learners when they request enrollment, then rechecking eligibility during promotion and skipping-but-retaining waitlisted learners who are ineligible. | Accepted and documented this policy as an assumption. | Recorded in the feature spec and tested in `EnrollmentServiceTest`; candidate should still compare the assumption with the full assessment brief. |
| Concurrency design | The assistant proposed one `ReentrantLock` around service state and `LinkedHashSet` collections for duplicate prevention and FIFO order. | Accepted the simpler single-lock design for one offering. | Reflected in `EnrollmentService` and `specs/001-course-enrollment/plan.md`. |
| Domain architecture | During the architecture review, the assistant recommended a lightweight DDD structure because offering capacity, eligibility, queue ordering, and promotion rules form a cohesive domain. | Accepted the aggregate boundary and separated domain, application, port, and infrastructure packages while keeping the in-memory scope. | `CourseOffering` now owns enrollment and waitlist state; `EnrollmentService` coordinates the use case; `InMemoryLearnerRecords` implements the learner-record port. No persistence or framework was introduced. |
| Implementation review | An initial `enroll` behavior could return `ALREADY_WAITLISTED` when a waitlisted learner became eligible while an open seat existed. The earlier AI review identified that this could leave the queue improperly served. | Changed enrollment flow to serve eligible waitlisted learners before handling a new request; added coverage for queue fairness and the waitlisted learner case. | Current code calls `fillOpenSeats()` at the start of `enroll`; related cases are in `EnrollmentServiceTest`. |
| Test design and QA | The assistant drafted functional and concurrency scenarios. An earlier concurrency test draft was too weak: removing the lock still passed the single-round test. | Increased contention coverage to repeated rounds and retained assertions for capacity, uniqueness, promotions, and invariants. | `EnrollmentConcurrencyTest` repeats each scenario 300 rounds, per the earlier project record. |

The candidate's decisions were not limited to accepting generated output: the initial language proposal was rejected, the eligibility policy was explicitly selected as an assumption, and the enrollment behavior and concurrency tests were revised after review. The AI-authored design and tests remain subject to candidate review against the assignment.

### Rejected AI suggestion

- **AI provided:** A Python implementation plan using an in-memory store and `unittest`.
- **Candidate rejected it because:** The candidate chose Java for this submission.
- **Outcome:** The Python approach was discarded; the project was developed as a Java 17 Maven service with JUnit tests. No Python implementation from that proposal was kept.

## Prompt and response history

### 1. Understand and scope the assessment

**Persona:** Requirements analyst for a course registration assessment  
**Prompt:**

> I am completing the attached Course Registration AI-Assisted Assessment. Act as a requirements analyst. Read the brief and identify the required user-visible behavior, constraints, deliverables, and out-of-scope work. Summarize the requirements without designing or coding yet. Call out ambiguous policies as questions instead of making assumptions. Keep the assessment's instructions distinct from my own implementation preferences. If you cannot access or read part of the brief, tell me exactly what could not be verified and use the existing project files only as supporting context.

**AI response summary:** Identified the project as a single course offering with capacity, prerequisite eligibility, enrollment/drop operations, a FIFO waitlist, promotion, and concurrency considerations based on the assignment-related requirements already captured in the repository. It flagged that the complete PDF could not be text-extracted in this environment, so full PDF traceability still requires candidate review.

**Decision:** Used existing project artifacts to formalize the baseline and recorded the PDF access limitation in `docs/ASSESSMENT_TRACEABILITY.md`. No claim was made that the full PDF was independently verified.

### 2. Convert the requirement into a testable specification

**Persona:** Product owner and business analyst  
**Prompt:**

> Using the assessment requirements and the current course-waitlist behavior, write a feature specification before proposing implementation changes. Include the purpose, actors and user stories, functional requirements with stable IDs, business rules, acceptance criteria with observable outcomes, and out-of-scope items. Cover available capacity, full-capacity waitlisting, prerequisites, duplicate and invalid requests, dropping, FIFO promotion, eligibility changes while waiting, reconciliation, snapshots, and concurrent calls. Do not silently resolve ambiguous policy: state assumptions and identify decisions that need confirmation. Keep each acceptance criterion specific enough to map to a test.

**AI response summary:** Produced the behavior contract in `specs/001-course-enrollment/spec.md`, with FR and AC identifiers and an explicit assumption that an ineligible waiter is skipped but retains their queue position.

**Decision:** Accepted the existing skip-and-retain policy as the documented baseline because it matches the implementation and tests. Marked it as an assumption to validate against the full assessment brief.

### 3. Turn the specification into a design and ordered tasks

**Persona:** Senior Java service architect and technical planner  
**Prompt:**

> Treat `specs/001-course-enrollment/spec.md` as the behavior contract. Inspect the current Java source and tests. Create an implementation plan that explains the service boundary, state model, locking strategy, promotion algorithm, invariants, and verification approach. Then create a small ordered task list. For each task, reference the requirements or acceptance criteria it supports and identify the code and test evidence needed to call it complete. Distinguish already implemented work from work still needing candidate verification. Do not create tasks for features outside the specification.

**AI response summary:** Documented the bounded context, `CourseOffering` aggregate root, application service, learner-record port and in-memory adapter, insertion-ordered collections, aggregate locking, and scan/skip/promote algorithm in `specs/001-course-enrollment/plan.md`. Recorded implementation tasks and evidence in `tasks.md`.

**Decision:** Adopted lightweight DDD boundaries for the domain, application service, port, and adapter. Kept persistence, multi-offering support, UI, and notifications out of scope. The candidate later reported a successful local Maven build before this package refactor; that report does not verify the refactor.

### 4. Implement behavior through a spec-traced task

**Persona:** Java implementer working from an approved specification  
**Prompt:**

> Implement task **T-03: Implement FIFO waitlist and skip-and-retain promotion in the aggregate** from `specs/001-course-enrollment/tasks.md`. It covers acceptance criteria AC-03 and AC-04. Before editing, inspect those criteria and the promotion behavior in `domain.CourseOffering`, along with the application tests. Add or update focused tests for FIFO promotion and for skipping an ineligible learner while retaining their queue position, then make the smallest domain change needed to satisfy the spec. Preserve the invariant that only eligible learners are promoted and aggregate state remains protected against concurrent calls. Do not invent a policy to fill a spec gap; report the decision needed. At the end, report the task ID, criteria covered, files changed, exact verification commands run, results, and any limitation. Update task status only when the evidence supports completion.

**AI response summary:** The implementation approach is to scan waitlisted learners in arrival order, leave ineligible learners in place, and promote the earliest eligible learner. `CourseOffering.fillOpenSeats()` and the functional tests document this behavior. The prompt is a reconstructed example tied to T-03; it is not a verbatim historical transcript.

**Decision:** Kept the prompt specific to T-03 and its acceptance criteria. For a different implementation change, write a new prompt using that task's actual ID and description, rather than leaving a generic placeholder.

### 5. Review implementation and tests against the spec

**Persona:** Independent QA engineer  
**Prompt:**

> Review the current implementation and test suite against every acceptance criterion in `specs/001-course-enrollment/spec.md`. Build a criterion-to-test matrix. Check both expected outcomes and state after rejected requests. Pay special attention to capacity boundaries, FIFO order, skip-and-retain eligibility behavior, an open seat with no eligible waiter, queue fairness, repeated drops, immutable snapshots, and concurrent enroll/drop races. Identify missing cases or mismatches among the specification, code, tests, README, and `docs/LIMITATIONS.md`. Do not claim that a test passed unless you ran it and have its output. Return findings with criterion IDs and concrete evidence.

**AI response summary:** The project includes functional and concurrency test classes mapped to the acceptance criteria in `docs/ASSESSMENT_TRACEABILITY.md`. This documentation update did not run the test suite, so no new passing test result is claimed here.

**Decision:** Retained the existing tests as acceptance evidence. The candidate later reported a successful local Maven build; see the verification record below.

### 6. Maintain SDD artifacts as behavior evolves

**Persona:** SDD maintainer  
**Prompt:**

> For this assessment, formalize the existing single-offering course enrollment, prerequisite eligibility, FIFO waitlist, drop, and promotion behavior as a spec-driven development workflow. Use the supplied assessment brief as the requirement source and inspect the existing Java implementation and tests as evidence of the current baseline. Update the feature spec with stable requirement and acceptance-criteria IDs, document the architecture and invariants in the plan, and create tasks that map to existing code and test evidence. Clearly label assumptions and any assessment requirement that could not be verified. Do not claim the implementation or tests have changed or passed unless you made that change or ran the command. Check the README, design notes, limitations, and traceability document for consistency.

**AI response summary:** Establishes the ongoing workflow used by this repository: requirement → specification → plan → tasks → implementation/tests → review and record update.

**Decision:** Used this workflow to structure the SDD artifacts and link requirements to implementation and test evidence. The candidate subsequently completed local Maven verification, as recorded below.

## Verification and candidate review

- The assessment PDF was not fully extracted during this work. Compare every PDF instruction with the feature spec before submission and correct the traceability table if needed.
- The earlier project AI record reported compiling on JDK 21 and running 26 tests through a temporary JUnit shim because Maven/JUnit dependencies were unavailable in that environment. It also reported a lock-removal mutation check that failed as intended. These are historical results reported by that record; they are not a Maven/Surefire run.
- The candidate initially reported `mvn clean install` success before the DDD package refactor. After the refactor, the candidate again reported successful `mvn clean install` using Apache Maven 3.10.0 and JDK 17, with 26 tests run, 0 failures, and 0 errors (22 functional and 4 concurrency tests). Command output was not available in this session; both results are recorded as candidate-reported local runs.
- After the refactor, all main Java sources also compiled with `javac 17.0.11` into a temporary directory. Maven compilation could not run from this session because Maven's local repository lock file under `~/.m2` could not be opened. The candidate's subsequent successful Maven run verifies the current structure (T-10).
- The earlier record said Java 17 compatibility was not machine-checked in its environment; the candidate's later JDK 17 Maven build provides local verification for the Java 17 target.
- Review that the skip-and-retain assumption matches the assignment; update the specification and tests if the brief requires a different policy.
- Replace reconstructed prompt wording with exact transcripts if available. Add future prompts and responses only when they reflect actual interactions and decisions.
