package com.racing.outbox;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.racing.repository.ParticipantRepository;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Component
@Slf4j
public class OutboxProcessor {

    private final OutboxEventRepository outboxRepository;
    private final ParticipantRepository participantRepository;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate txTemplate;

    public OutboxProcessor(OutboxEventRepository outboxRepository,
                           ParticipantRepository participantRepository,
                           ObjectMapper objectMapper,
                           PlatformTransactionManager txManager) {
        this.outboxRepository = outboxRepository;
        this.participantRepository = participantRepository;
        this.objectMapper = objectMapper;
        this.txTemplate = new TransactionTemplate(txManager);
    }

    @Scheduled(fixedDelay = 50)
    @SchedulerLock(name = "outboxProcessor", lockAtMostFor = "PT9S", lockAtLeastFor = "PT0.05S")
    public void processOutboxEvents() {
        List<OutboxEventEntity> batch = outboxRepository.findFirst500ByProcessedFalseOrderByIdAsc();
        if (batch.isEmpty()) return;

        Map<String, OutboxEventEntity> driveLatest = new LinkedHashMap<>();
        List<Long> supersededIds = new ArrayList<>();
        List<OutboxEventEntity> nonDriveEvents = new ArrayList<>();

        for (OutboxEventEntity event : batch) {
            if (event.getEventType() == OutboxEventType.DRIVE_SCORED) {
                try {
                    JsonNode p = objectMapper.readTree(event.getPayload());
                    String key = event.getRaceId() + ":" + p.get("userId").asText();
                    OutboxEventEntity prev = driveLatest.put(key, event);
                    if (prev != null) supersededIds.add(prev.getId());
                } catch (Exception e) {
                    log.error("Cannot parse DRIVE_SCORED event id={}, discarding", event.getId(), e);
                    supersededIds.add(event.getId());
                }
            } else {
                nonDriveEvents.add(event);
            }
        }

        List<OutboxEventEntity> toApply = new ArrayList<>(driveLatest.values());
        toApply.addAll(nonDriveEvents);

        List<Long> successIds = new ArrayList<>(supersededIds);
        for (OutboxEventEntity event : toApply) {
            try {
                txTemplate.execute(status -> {
                    applyEvent(event);
                    return null;
                });
                successIds.add(event.getId());
            } catch (Exception e) {
                log.warn("Failed to apply outbox event id={} type={}, retry: {}",
                        event.getId(), event.getEventType(), e.getMessage());
            }
        }

        if (!successIds.isEmpty()) {
            outboxRepository.markProcessedByIds(successIds, OffsetDateTime.now(ZoneOffset.UTC));
        }
    }

    private void applyEvent(OutboxEventEntity event) {
        try {
            JsonNode payload = objectMapper.readTree(event.getPayload());
            UUID raceId = event.getRaceId();

            switch (event.getEventType()) {
                case DRIVE_SCORED -> {
                    UUID userId = UUID.fromString(payload.get("userId").asText());
                    int newScore = payload.get("newScore").asInt();
                    participantRepository.setScore(raceId, userId, newScore);
                }
                case OIL_SLICK_USED -> {
                    UUID initiatorId = UUID.fromString(payload.get("initiatorId").asText());
                    int initiatorScore = payload.get("initiatorScore").asInt();
                    long freezeUntilEpochMs = payload.get("freezeUntilEpochMs").asLong();
                    OffsetDateTime freezeUntil = OffsetDateTime.ofInstant(
                            Instant.ofEpochMilli(freezeUntilEpochMs), ZoneOffset.UTC);

                    participantRepository.setScore(raceId, initiatorId, initiatorScore);
                    for (JsonNode opNode : payload.get("opponentIds")) {
                        UUID opponentId = UUID.fromString(opNode.asText());
                        participantRepository.setFrozenUntil(raceId, opponentId, freezeUntil);
                    }
                }
                case ENGINE_HACK_USED -> {
                    UUID initiatorId = UUID.fromString(payload.get("initiatorId").asText());
                    int initiatorScore = payload.get("initiatorScore").asInt();
                    JsonNode opponentDrainsNode = payload.get("opponentDrains");

                    List<String> sortedOpponentIds = new ArrayList<>();
                    opponentDrainsNode.fieldNames().forEachRemaining(sortedOpponentIds::add);
                    Collections.sort(sortedOpponentIds);

                    participantRepository.setScore(raceId, initiatorId, initiatorScore);
                    for (String opponentIdStr : sortedOpponentIds) {
                        UUID opponentId = UUID.fromString(opponentIdStr);
                        final int drain = opponentDrainsNode.get(opponentIdStr).asInt();
                        participantRepository.findByRaceIdAndUserId(raceId, opponentId).ifPresent(p -> {
                            int newOpScore = Math.max(0, p.score() - drain);
                            participantRepository.setScore(raceId, opponentId, newOpScore);
                        });
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to apply event id=" + event.getId(), e);
        }
    }
}
