package com.racing.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "race_participants",
        uniqueConstraints = @UniqueConstraint(columnNames = {"race_id", "user_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RaceParticipantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "race_id", nullable = false)
    private UUID raceId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Setter
    @Column(nullable = false)
    private int score;

    @Setter
    @Column(name = "frozen_until")
    private OffsetDateTime frozenUntil;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private OffsetDateTime joinedAt;

    public RaceParticipantEntity(UUID raceId, UUID userId) {
        this.raceId = raceId;
        this.userId = userId;
        this.score = 0;
        this.joinedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public RaceParticipant toRecord() {
        return new RaceParticipant(id, raceId, userId, score, frozenUntil, joinedAt);
    }
}
