package com.example.registration.service;

import com.example.registration.exception.LearnerNotFoundException;
import com.example.registration.exception.OfferingNotFoundException;
import com.example.registration.model.DropResult;
import com.example.registration.model.EnrollmentResult;
import com.example.registration.model.EnrollmentStatus;
import com.example.registration.model.OfferingSnapshot;
import org.springframework.beans.factory.annotation.Value;\nimport org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Single-offering in-memory implementation.
 *
 * All state-changing and snapshot methods are synchronized because this assessment
 * models exactly one offering in one JVM. This makes enrollment/drop/promotion atomic
 * relative to each other. Replace with a database transaction + offering-row lock
 * (or equivalent distributed coordination) for a multi-instance deployment.
 */
@Service
public class EnrollmentService {

    private static final String OFFERING_ID = "JAVA-ADV-2027";

    private final int capacity;

    // LinkedHashMap preserves insertion order, which is the FIFO waitlist order.
    private final Map<String, Boolean> learnerPrerequisites = new LinkedHashMap<>();
    private final Map<String, Boolean> enrolled = new LinkedHashMap<>();
    private final Map<String, Boolean> waitlist = new LinkedHashMap<>();

    public EnrollmentService(@Value("${course.capacity:3}") int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be greater than zero");
        }
        this.capacity = capacity;
    }

    public synchronized EnrollmentResult enroll(String offeringId,
                                                  String learnerId,
                                                  boolean prerequisiteSatisfied) {
        validateOffering(offeringId);
        validateLearnerId(learnerId);

        // Refresh the learner's current prerequisite state before evaluating eligibility.
        learnerPrerequisites.put(learnerId, prerequisiteSatisfied);

        if (enrolled.containsKey(learnerId)) {
            return new EnrollmentResult(learnerId, EnrollmentStatus.ALREADY_ENROLLED,
                    null, "Learner is already enrolled");
        }

        if (waitlist.containsKey(learnerId)) {
            return new EnrollmentResult(learnerId, EnrollmentStatus.ALREADY_WAITLISTED,
                    positionOf(learnerId), "Learner is already on the waitlist");
        }

        if (!prerequisiteSatisfied) {
            return new EnrollmentResult(learnerId, EnrollmentStatus.REJECTED_INELIGIBLE,
                    null, "Prerequisite is not satisfied");
        }

        if (enrolled.size() < capacity) {
            enrolled.put(learnerId, Boolean.TRUE);
            assertInvariants();
            return new EnrollmentResult(learnerId, EnrollmentStatus.ENROLLED,
                    null, "Enrollment successful");
        }

        waitlist.put(learnerId, Boolean.TRUE);
        assertInvariants();
        return new EnrollmentResult(learnerId, EnrollmentStatus.WAITLISTED,
                waitlist.size(), "Course is full; learner added to waitlist");
    }

    public synchronized DropResult drop(String offeringId, String learnerId) {
        validateOffering(offeringId);
        validateLearnerId(learnerId);

        if (!enrolled.containsKey(learnerId)) {
            return new DropResult(learnerId, false, null,
                    "Learner is not currently enrolled; no state changed");
        }

        enrolled.remove(learnerId);
        String promotedLearner = promoteEarliestEligible();
        assertInvariants();

        return new DropResult(learnerId, true, promotedLearner,
                promotedLearner == null
                        ? "Enrollment dropped; no eligible waitlisted learner to promote"
                        : "Enrollment dropped; " + promotedLearner + " promoted");
    }

    /**
     * Updates the current prerequisite state. This small support operation makes
     * eligibility re-evaluation explicit: a learner can become ineligible while
     * waiting, and can later become eligible without losing their queue position.
     */
    public synchronized void updatePrerequisite(String learnerId, boolean satisfied) {
        validateLearnerId(learnerId);
        if (!learnerPrerequisites.containsKey(learnerId)) {
            throw new LearnerNotFoundException(learnerId);
        }
        learnerPrerequisites.put(learnerId, satisfied);
    }

    public synchronized OfferingSnapshot snapshot(String offeringId) {
        validateOffering(offeringId);
        int available = capacity - enrolled.size();
        return new OfferingSnapshot(
                OFFERING_ID,
                capacity,
                enrolled.size(),
                available,
                List.copyOf(enrolled.keySet()),
                List.copyOf(waitlist.keySet())
        );
    }

    private String promoteEarliestEligible() {
        if (enrolled.size() >= capacity) {
            return null;
        }

        // Iterate in insertion order. Ineligible entries are skipped but retained.
        var iterator = waitlist.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Boolean> entry = iterator.next();
            String learnerId = entry.getKey();
            if (Boolean.TRUE.equals(learnerPrerequisites.get(learnerId))) {
                iterator.remove();
                enrolled.put(learnerId, Boolean.TRUE);
                return learnerId;
            }
        }
        return null;
    }

    private int positionOf(String learnerId) {
        int position = 1;
        for (String id : waitlist.keySet()) {
            if (id.equals(learnerId)) {
                return position;
            }
            position++;
        }
        return -1;
    }

    private void validateOffering(String offeringId) {
        if (!OFFERING_ID.equals(offeringId)) {
            throw new OfferingNotFoundException(offeringId);
        }
    }

    private void validateLearnerId(String learnerId) {
        if (learnerId == null || learnerId.isBlank()) {
            throw new IllegalArgumentException("learnerId must not be blank");
        }
    }

    private void assertInvariants() {
        if (enrolled.size() > capacity) {
            throw new IllegalStateException("Capacity invariant violated");
        }
        for (String learnerId : enrolled.keySet()) {
            if (waitlist.containsKey(learnerId)) {
                throw new IllegalStateException(
                        "Learner cannot be both enrolled and waitlisted: " + learnerId);
            }
        }
    }
}
