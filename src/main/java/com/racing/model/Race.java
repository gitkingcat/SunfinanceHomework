package com.racing.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record Race(
        UUID id,
        int durationSeconds,
        RaceStatus status,
        OffsetDateTime startedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}
