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
@Table(name = "races")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RaceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RaceStatus status;

    @Setter
    @Column(name = "started_at")
    private OffsetDateTime startedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Setter
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public RaceEntity(int durationSeconds) {
        this.durationSeconds = durationSeconds;
        this.status = RaceStatus.PENDING;
        this.createdAt = OffsetDateTime.now(ZoneOffset.UTC);
        this.updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }

    public Race toRecord() {
        return new Race(id, durationSeconds, status, startedAt, createdAt, updatedAt);
    }
}
