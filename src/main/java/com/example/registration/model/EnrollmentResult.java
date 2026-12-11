package com.example.registration.model;

public record EnrollmentResult(
        String learnerId,
        EnrollmentStatus status,
        Integer waitlistPosition,
        String message
) {}
