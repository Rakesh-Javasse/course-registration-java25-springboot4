package com.example.registration.model;

public record DropResult(
        String learnerId,
        boolean dropped,
        String promotedLearnerId,
        String message
) {}
