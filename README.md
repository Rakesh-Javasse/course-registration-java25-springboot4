# Course Registration – Java 25 / Spring Boot 4

A deliberately bounded implementation of one course offering's enrollment, drop and FIFO waitlist-promotion workflow.

## Technology

- Java 25
- Spring Boot 4.2.0
- Maven
- Spring MVC REST API
- Jakarta Bean Validation
- In-memory state
- JUnit 5 / Spring Boot Test

Spring Boot 4.2.0 supports Java 25. See the official [Spring Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html).

## Assumptions and policy

1. The application models one offering: `JAVA-ADV-2027`, with default capacity 3.
2. A learner must satisfy the prerequisite at the time of an enrollment request.
3. An ineligible learner is rejected and is not put on the waitlist.
4. Only eligible learners join the waitlist.
5. Prerequisite eligibility is re-evaluated at promotion time. If a learner becomes ineligible while waiting, they are skipped but retained in their original FIFO position.
6. The first eligible learner is promoted when an enrolled learner drops.
7. Duplicate enrollment requests are idempotent in effect: they do not create additional records or change the original waitlist position.
8. Dropping a learner who is not enrolled returns `dropped=false`; state is unchanged.
9. State is in-memory and is lost when the process restarts.

## Prerequisites

- JDK 25
- Maven 3.6.3+ (Maven 3.9.x recommended)

Check versions:

```bash
java -version
mvn -version
```

## Run

```bash
mvn clean test
mvn spring-boot:run
```

The service listens on `http://localhost:8080`.

## API examples

Enroll learners (capacity defaults to 3):

```bash
curl -X POST http://localhost:8080/api/offerings/JAVA-ADV-2027/enrollments \
  -H 'Content-Type: application/json' \
  -d '{"learnerId":"L1","prerequisiteSatisfied":true}'
```

Fill the course and add a waitlisted learner by repeating the request for `L2`, `L3`, and `L4`.

Drop an enrolled learner:

```bash
curl -X DELETE http://localhost:8080/api/offerings/JAVA-ADV-2027/enrollments/L1
```

View enrollment and waitlist state:

```bash
curl http://localhost:8080/api/offerings/JAVA-ADV-2027
```

Update a learner's current prerequisite state (used to demonstrate re-checking a waitlisted learner at promotion time):

```bash
curl -X PUT http://localhost:8080/api/offerings/JAVA-ADV-2027/learners/L2/prerequisite \
  -H 'Content-Type: application/json' \
  -d '{"prerequisiteSatisfied":false}'
```

The prerequisite update endpoint is a small assessment support operation, not an identity or authorization design. In a real system, eligibility would be obtained from the authoritative academic record.

## Test coverage

`EnrollmentServiceTest` covers available capacity, full capacity, prerequisite rejection, duplicate enrollment, FIFO promotion, skip-and-retain eligibility policy, invalid/repeated drops, invalid identifiers/offering, and concurrent enrollment requests.

## Limitations and follow-up risks

- In-memory storage is not durable and is not shared across multiple application instances.
- `synchronized` protects this single JVM and single offering only. A production database-backed implementation should use a transaction and offering-level row lock (or an equivalent atomic capacity reservation strategy); waitlist selection and promotion must occur in the same transaction.
- There is no authentication/authorization because identity integration is outside the requested scope.
- The prerequisite update endpoint is intentionally minimal and would be replaced by an authoritative prerequisite/learner service.
- No pagination is implemented because this is one bounded offering and a minimal assessment slice.

## Suggested reviewer walkthrough

1. Run `mvn clean test`.
2. Start the application.
3. Enroll three eligible learners.
4. Enroll a fourth learner and observe `WAITLISTED`.
5. Drop an enrolled learner and observe the first eligible learner promoted.
6. Change a waitlisted learner's prerequisite state to false, then drop another enrolled learner; verify that the ineligible learner remains waiting and the next eligible learner is promoted.
