package com.example.registration.controller;

import com.example.registration.api.EnrollRequest;
import com.example.registration.api.PrerequisiteUpdateRequest;
import com.example.registration.model.DropResult;
import com.example.registration.model.EnrollmentResult;
import com.example.registration.model.OfferingSnapshot;
import com.example.registration.service.EnrollmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/offerings/{offeringId}")
public class EnrollmentController {

    private final EnrollmentService enrollmentService;

    public EnrollmentController(EnrollmentService enrollmentService) {
        this.enrollmentService = enrollmentService;
    }

    @PostMapping("/enrollments")
    @ResponseStatus(HttpStatus.OK)
    public EnrollmentResult enroll(@PathVariable String offeringId,
                                    @Valid @RequestBody EnrollRequest request) {
        return enrollmentService.enroll(offeringId, request.learnerId(),
                request.prerequisiteSatisfied());
    }

    @DeleteMapping("/enrollments/{learnerId}")
    public DropResult drop(@PathVariable String offeringId,
                           @PathVariable String learnerId) {
        return enrollmentService.drop(offeringId, learnerId);
    }

    @GetMapping
    public OfferingSnapshot getOffering(@PathVariable String offeringId) {
        return enrollmentService.snapshot(offeringId);
    }

    @PutMapping("/learners/{learnerId}/prerequisite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updatePrerequisite(@PathVariable String learnerId,
                                   @Valid @RequestBody PrerequisiteUpdateRequest request) {
        enrollmentService.updatePrerequisite(learnerId, request.prerequisiteSatisfied());
    }
}
