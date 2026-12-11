package com.example.registration.exception;

public class LearnerNotFoundException extends RuntimeException {
    public LearnerNotFoundException(String learnerId) {
        super("Learner not found: " + learnerId);
    }
}
