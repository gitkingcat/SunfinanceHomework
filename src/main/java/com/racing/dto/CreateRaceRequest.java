package com.racing.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record CreateRaceRequest(
        @Min(value = 1, message = "durationInSeconds must be between 1 and 3600")
        @Max(value = 3600, message = "durationInSeconds must be between 1 and 3600")
        int durationInSeconds
) {}
