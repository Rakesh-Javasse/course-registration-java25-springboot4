# AI-Assisted Engineering Use Record

This record documents the AI assistance used to create this assessment solution. Review and run the project before submission; do not represent unexecuted checks as passing.

## Activity 1 – Requirement decomposition

**Prompt used:**  
"Explain the exact requirement for this course-registration assessment, including the enrollment, drop, FIFO waitlist, prerequisite, duplicate-request, invalid-drop, testing and documentation expectations."

**AI summary:**  
The work should be limited to one course offering and three main operations: enroll, drop and promote. It must preserve capacity, prevent duplicate records, document prerequisite and waitlist eligibility policy, test edge cases, and include design and AI-use records.

**Disposition:** Accepted and converted into the scope, assumptions, test list and documentation. No frontend, catalog, payment or identity integration was added.

**Files/decisions informed:** `DESIGN.md`, `README.md`, service boundary and tests.

**Verification:** Compared the implemented endpoints and test cases against each acceptance criterion in the supplied assessment statement.

## Activity 2 – Architecture and implementation

**Prompt used:**  
"Generate a minimal Java 25 and Spring Boot 4 REST service for one course offering, with in-memory persistence, duplicate-safe enrollment, drop, FIFO waitlist promotion and prerequisite checks. Keep the scope bounded and include tests."

**AI summary:**  
Use a controller/service boundary, insertion-ordered waitlist, explicit result DTOs, and synchronized state transitions for the single-JVM fallback.

**Disposition:** Accepted with review. The implementation uses `LinkedHashMap` for FIFO ordering and synchronized service operations because the scope is one offering in one JVM.

**Files/decisions informed:** `EnrollmentService.java`, controller, model and API records.

**Verification:** Inspect the promotion loop and invariants; run the unit tests and manually exercise the REST flow. The synchronized approach is explicitly documented as unsuitable for multi-instance deployment.

## Activity 3 – Edge-case review and test design

**Prompt used:**  
"Review the enrollment/drop/waitlist workflow for edge cases. Include a learner who becomes ineligible after joining the waitlist, duplicate requests, repeated drops, and concurrent enrollment."

**AI summary:**  
Re-check current eligibility at promotion time, skip but retain ineligible waitlisted learners, ensure repeated drops are non-mutating, and test that concurrent requests cannot exceed capacity.

**Disposition:** Accepted. Added tests for skip-and-retain behavior, duplicate enrollment, repeated/invalid drops and concurrent enrollment.

**Files/decisions informed:** `EnrollmentServiceTest.java`, eligibility policy in `DESIGN.md`.

**Verification:** Run `mvn clean test`. Inspect the resulting test report and confirm all tests pass before submission.

## Independent review checklist

- [ ] Run `mvn clean test` using JDK 25.
- [ ] Confirm the test report shows all tests passing.
- [ ] Manually exercise enroll, full-capacity waitlist, drop and promotion with curl.
- [ ] Confirm an ineligible waitlisted learner is retained and the next eligible learner is promoted.
- [ ] Review the synchronization boundary and confirm no external side effects occur outside it.
- [ ] Check that no credentials or secrets are committed.

## Transparency

AI assisted with requirement decomposition, initial architecture/code generation, and test-case identification. The candidate/reviewer must independently inspect the implementation, execute the commands above, review test output and correct any issues found. This document is a starter record; update it with the actual commands, observed results, edits and rejected suggestions from your own review before submission.
