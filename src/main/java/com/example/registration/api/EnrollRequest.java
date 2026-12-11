package com.example.registration.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record EnrollRequest(
        @NotBlank String learnerId,
        @NotNull Boolean prerequisiteSatisfied
) {}
