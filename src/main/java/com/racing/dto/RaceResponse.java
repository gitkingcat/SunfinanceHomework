package com.racing.dto;

import com.racing.model.RaceStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record RaceResponse(
        UUID raceId,
        int durationInSeconds,
        RaceStatus status,
        OffsetDateTime startedAt,
        List<ParticipantEntry> leaderboard,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public record ParticipantEntry(int rank, UUID racerId, int score) {}
}
