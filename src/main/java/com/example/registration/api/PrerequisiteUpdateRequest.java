package com.example.registration.api;

import jakarta.validation.constraints.NotNull;

public record PrerequisiteUpdateRequest(@NotNull Boolean prerequisiteSatisfied) {}
