package com.racing.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record RaceParticipant(
        Long id,
        UUID raceId,
        UUID userId,
        int score,
        OffsetDateTime frozenUntil,
        OffsetDateTime joinedAt
) {}
