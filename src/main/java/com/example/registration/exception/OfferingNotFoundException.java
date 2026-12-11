package com.example.registration.exception;

public class OfferingNotFoundException extends RuntimeException {
    public OfferingNotFoundException(String offeringId) {
        super("Course offering not found: " + offeringId);
    }
}
