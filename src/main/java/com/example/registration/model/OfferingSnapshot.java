package com.example.registration.model;

import java.util.List;

public record OfferingSnapshot(
        String offeringId,
        int capacity,
        int enrolledCount,
        int availableSeats,
        List<String> enrolledLearners,
        List<String> waitlistedLearners
) {}
