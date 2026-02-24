package com.racing.outbox;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "outbox_events")
@Getter
@NoArgsConstructor
public class OutboxEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false)
    private OutboxEventType eventType;

    @Column(name = "race_id", nullable = false)
    private UUID raceId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Setter
    @Column(nullable = false)
    private boolean processed = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Setter
    @Column(name = "processed_at")
    private OffsetDateTime processedAt;

    public OutboxEventEntity(OutboxEventType eventType, UUID raceId, String payload) {
        this.eventType = eventType;
        this.raceId = raceId;
        this.payload = payload;
        this.createdAt = OffsetDateTime.now(ZoneOffset.UTC);
    }
}
