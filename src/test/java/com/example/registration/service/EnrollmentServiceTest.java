package com.example.registration.service;

import com.example.registration.model.DropResult;
import com.example.registration.model.EnrollmentResult;
import com.example.registration.model.EnrollmentStatus;
import com.example.registration.model.OfferingSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class EnrollmentServiceTest {

    private EnrollmentService service;
    private static final String OFFERING = "JAVA-ADV-2027";

    @BeforeEach
    void setUp() {
        service = new EnrollmentService(2);
    }

    @Test
    void enrollsWhenCapacityIsAvailable() {
        EnrollmentResult result = service.enroll(OFFERING, "L1", true);

        assertEquals(EnrollmentStatus.ENROLLED, result.status());
        assertEquals(List.of("L1"), service.snapshot(OFFERING).enrolledLearners());
        assertEquals(1, service.snapshot(OFFERING).availableSeats());
    }

    @Test
    void putsEligibleLearnerOnWaitlistWhenCourseIsFull() {
        service.enroll(OFFERING, "L1", true);
        service.enroll(OFFERING, "L2", true);

        EnrollmentResult result = service.enroll(OFFERING, "L3", true);

        assertEquals(EnrollmentStatus.WAITLISTED, result.status());
        assertEquals(1, result.waitlistPosition());
        assertEquals(List.of("L3"), service.snapshot(OFFERING).waitlistedLearners());
    }

    @Test
    void rejectsIneligibleLearnerAndDoesNotWaitlistThem() {
        EnrollmentResult result = service.enroll(OFFERING, "L1", false);

        assertEquals(EnrollmentStatus.REJECTED_INELIGIBLE, result.status());
        assertTrue(service.snapshot(OFFERING).enrolledLearners().isEmpty());
        assertTrue(service.snapshot(OFFERING).waitlistedLearners().isEmpty());
    }

    @Test
    void duplicateEnrollmentDoesNotCreateDuplicateEnrollmentOrWaitlistEntry() {
        service.enroll(OFFERING, "L1", true);
        EnrollmentResult enrolledAgain = service.enroll(OFFERING, "L1", true);
        assertEquals(EnrollmentStatus.ALREADY_ENROLLED, enrolledAgain.status());

        service.enroll(OFFERING, "L2", true);
        service.enroll(OFFERING, "L3", true);
        EnrollmentResult waitlistedAgain = service.enroll(OFFERING, "L3", true);

        assertEquals(EnrollmentStatus.ALREADY_WAITLISTED, waitlistedAgain.status());
        assertEquals(1, service.snapshot(OFFERING).waitlistedLearners().size());
    }

    @Test
    void droppingLearnerPromotesEarliestEligibleWaitlistedLearnerFifo() {
        service.enroll(OFFERING, "L1", true);
        service.enroll(OFFERING, "L2", true);
        service.enroll(OFFERING, "L3", true);
        service.enroll(OFFERING, "L4", true);

        DropResult result = service.drop(OFFERING, "L1");

        assertTrue(result.dropped());
        assertEquals("L3", result.promotedLearnerId());
        assertEquals(List.of("L2", "L3"), service.snapshot(OFFERING).enrolledLearners());
        assertEquals(List.of("L4"), service.snapshot(OFFERING).waitlistedLearners());
    }

    @Test
    void skipsButRetainsLearnerWhoBecomesIneligibleWhileWaiting() {
        service.enroll(OFFERING, "L1", true);
        service.enroll(OFFERING, "L2", true);
        service.enroll(OFFERING, "L3", true);
        service.enroll(OFFERING, "L4", true);

        // L3 was eligible when queued, but is now ineligible at promotion time.
        service.updatePrerequisite("L3", false);

        DropResult result = service.drop(OFFERING, "L1");

        assertEquals("L4", result.promotedLearnerId());
        assertEquals(List.of("L2", "L4"), service.snapshot(OFFERING).enrolledLearners());
        assertEquals(List.of("L3"), service.snapshot(OFFERING).waitlistedLearners());
    }

    @Test
    void repeatedOrInvalidDropDoesNotChangeState() {
        service.enroll(OFFERING, "L1", true);
        OfferingSnapshot before = service.snapshot(OFFERING);

        DropResult first = service.drop(OFFERING, "UNKNOWN");
        DropResult second = service.drop(OFFERING, "UNKNOWN");

        assertFalse(first.dropped());
        assertFalse(second.dropped());
        assertEquals(before, service.snapshot(OFFERING));

        assertTrue(service.drop(OFFERING, "L1").dropped());
        OfferingSnapshot afterFirstDrop = service.snapshot(OFFERING);
        assertFalse(service.drop(OFFERING, "L1").dropped());
        assertEquals(afterFirstDrop, service.snapshot(OFFERING));
    }

    @Test
    void rejectsUnknownOfferingAndBlankLearnerId() {
        assertThrows(RuntimeException.class,
                () -> service.enroll("UNKNOWN", "L1", true));
        assertThrows(IllegalArgumentException.class,
                () -> service.enroll(OFFERING, " ", true));
    }

    @Test
    void concurrentEnrollmentNeverExceedsCapacity() throws Exception {
        int capacity = 5;
        EnrollmentService concurrentService = new EnrollmentService(capacity);
        int requests = 30;
        ExecutorService executor = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<EnrollmentResult>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < requests; i++) {
                final String learnerId = "C" + i;
                futures.add(executor.submit(() -> {
                    start.await();
                    return concurrentService.enroll(OFFERING, learnerId, true);
                }));
            }
            start.countDown();
            for (Future<EnrollmentResult> future : futures) {
                future.get(5, TimeUnit.SECONDS);
            }

            OfferingSnapshot snapshot = concurrentService.snapshot(OFFERING);
            assertEquals(capacity, snapshot.enrolledCount());
            assertEquals(requests - capacity, snapshot.waitlistedLearners().size());
            assertTrue(snapshot.enrolledCount() <= snapshot.capacity());
        } finally {
            executor.shutdownNow();
        }
    }
}
