# Design Specification

## 1. Scope and service boundary

The service owns the lifecycle of one course offering:
- accept an enrollment request;
- reject an ineligible learner;
- place an eligible learner on a FIFO waitlist when full;
- drop an active enrollment;
- promote the earliest currently eligible waitlisted learner.

Course catalog, identity, payment, multi-term registration, frontend and deployment are excluded.

## 2. API and data model

Base path: `/api/offerings/{offeringId}`

| Method | Path | Purpose |
|---|---|---|
| POST | `/enrollments` | Enroll or waitlist |
| DELETE | `/enrollments/{learnerId}` | Drop enrollment and promote |
| GET | `/` | Return offering snapshot |
| PUT | `/learners/{learnerId}/prerequisite` | Update current eligibility for demonstration |

The request includes `learnerId` and `prerequisiteSatisfied`. The service keeps:
- offering capacity;
- an insertion-ordered map of enrolled learners;
- an insertion-ordered map of waitlisted learners;
- each known learner's current prerequisite state.

`LinkedHashMap` is used so waitlist iteration order is FIFO. The first entry is the oldest entry.

## 3. Assumptions and eligibility policy

- There is exactly one offering, `JAVA-ADV-2027`, with default capacity 3.
- Prerequisite satisfaction is a boolean for this bounded exercise.
- A learner who is ineligible at initial enrollment is rejected and is not waitlisted.
- Eligibility is checked again when promoting. A learner who was eligible when queued may become ineligible before a seat opens.
- If a waitlisted learner is ineligible at promotion time, the service skips but retains that learner in the same queue position, then checks the next learner.
- If no waitlisted learner is eligible, the seat remains available.
- A later prerequisite update can make the retained learner eligible for a future promotion.

## 4. Invariants

1. `enrolledCount <= capacity`.
2. A learner cannot be both enrolled and waitlisted.
3. A learner appears at most once in either collection.
4. A learner must satisfy the prerequisite to be enrolled or promoted.
5. Waitlist insertion order is preserved when other entries are skipped.
6. An unsuccessful drop does not mutate enrollment or waitlist state.

## 5. Enrollment algorithm

Within one synchronized service operation:
1. Validate offering and learner identifier.
2. Record the current prerequisite state.
3. Return `ALREADY_ENROLLED` if already enrolled.
4. Return `ALREADY_WAITLISTED` if already waiting.
5. Return `REJECTED_INELIGIBLE` if prerequisite is false.
6. If a seat is available, add to enrolled.
7. Otherwise append to the waitlist.

## 6. Drop and promotion algorithm

Within one synchronized service operation:
1. Validate offering and learner identifier.
2. If learner is not enrolled, return a non-mutating unsuccessful result.
3. Remove the learner from enrolled.
4. Iterate waitlist in FIFO order.
5. Select the first learner whose current prerequisite state is true.
6. Remove only that learner from waitlist and add them to enrolled.
7. Leave skipped ineligible learners in their original positions.
8. If nobody is eligible, leave the seat available.

## 7. Concurrency and persistence

This implementation has one offering and in-memory state in one JVM. `synchronized` methods serialize enrollment, drop, prerequisite updates and snapshots, so capacity checking and promotion are atomic relative to each other in this process.

This is not a distributed lock and does not coordinate multiple application instances. If adapted to a relational database, execute the capacity check, insert/delete and promotion in a single transaction while locking the offering row (or use a carefully designed atomic seat-reservation mechanism). Add a unique constraint on `(offering_id, learner_id)` for active enrollment and waitlist membership, and enforce that a learner cannot be in both active states.

## 8. Trade-offs

- In-memory state keeps the exercise small and runnable without external infrastructure, but data is lost on restart.
- A boolean prerequisite is intentionally simpler than a configurable prerequisite engine.
- The prerequisite update endpoint exists to exercise re-evaluation of waitlisted eligibility; production eligibility should come from an authoritative academic record, not a client-controlled boolean.
- The implementation uses explicit result statuses for duplicate requests and unsuccessful drops rather than treating them as unexpected server errors.
