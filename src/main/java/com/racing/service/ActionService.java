package com.racing.service;

import com.racing.exception.ParticipantException;
import com.racing.exception.RaceStateException;
import com.racing.exception.ServiceException;
import com.racing.model.Race;
import com.racing.model.RaceParticipant;
import com.racing.outbox.OutboxEventType;
import com.racing.outbox.OutboxWriter;
import com.racing.redis.RaceRedisRepository;
import com.racing.repository.ParticipantRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
@Slf4j
public class ActionService {

    private final RaceGuard raceGuard;
    private final ParticipantRepository participantRepository;
    private final RaceRedisRepository raceRedisRepository;
    private final OutboxWriter outboxWriter;

    public ActionService(RaceGuard raceGuard,
                         ParticipantRepository participantRepository,
                         RaceRedisRepository raceRedisRepository,
                         OutboxWriter outboxWriter) {
        this.raceGuard = raceGuard;
        this.participantRepository = participantRepository;
        this.raceRedisRepository = raceRedisRepository;
        this.outboxWriter = outboxWriter;
    }

    public void useOilSlick(UUID raceId, UUID userId) {
        Race race = raceGuard.requireActiveRace(raceId);
        raceGuard.requireParticipant(raceId, userId);
        long freezeMs = race.durationSeconds() * 10L;
        int ttlSeconds = Math.max(1, (int) (freezeMs / 1000));

        if (!tryOilSlickViaRedis(raceId, userId, ttlSeconds)) {
            applyOilSlickViaDb(raceId, userId, freezeMs);
        }
    }

    public void useEngineHack(UUID raceId, UUID userId) {
        raceGuard.requireActiveRace(raceId);
        raceGuard.requireParticipant(raceId, userId);

        if (!tryEngineHackViaRedis(raceId, userId)) {
            applyEngineHackViaDb(raceId, userId);
        }
    }

    private boolean tryOilSlickViaRedis(UUID raceId, UUID userId, int ttlSeconds) {
        try {
            List<UUID> participantIds = raceRedisRepository.getParticipantIds(raceId);
            if (participantIds == null) return false;

            List<UUID> opponentIds = filterOpponents(participantIds, userId);
            Long result = raceRedisRepository.executeOilSlick(raceId, userId, ttlSeconds, opponentIds);
            return handleOilSlickResult(raceId, userId, result, ttlSeconds, opponentIds);
        } catch (ServiceException e) {
            log.warn("Redis unavailable for oil-slick race={} user={}, falling back to DB", raceId, userId);
            return false;
        }
    }

    private boolean handleOilSlickResult(UUID raceId, UUID userId, Long result, int ttlSeconds, List<UUID> opponentIds) {
        if (result == null || result == -2L || result == -4L) return false;
        if (result == -1L) throw new RaceStateException("Race is not active: " + raceId, HttpStatus.BAD_REQUEST);
        if (result == -3L) throw new ParticipantException("Insufficient points, required: 10", HttpStatus.PAYMENT_REQUIRED);

        long freezeUntilEpochMs = System.currentTimeMillis() + (ttlSeconds * 1000L);
        outboxWriter.save(raceId, OutboxEventType.OIL_SLICK_USED, Map.of(
                "initiatorId", userId.toString(),
                "initiatorScore", result,
                "freezeUntilEpochMs", freezeUntilEpochMs,
                "opponentIds", opponentIds.stream().map(UUID::toString).toList()));
        return true;
    }

    private void applyOilSlickViaDb(UUID raceId, UUID userId, long freezeMs) {
        participantRepository.deductPoints(raceId, userId, 10)
                .orElseThrow(() -> new ParticipantException("Insufficient points, required: 10", HttpStatus.PAYMENT_REQUIRED));
        participantRepository.applyOilSlick(raceId, userId, freezeMs);
    }

    private boolean tryEngineHackViaRedis(UUID raceId, UUID userId) {
        try {
            List<UUID> participantIds = raceRedisRepository.getParticipantIds(raceId);
            if (participantIds == null) return false;

            List<UUID> opponentIds = filterOpponents(participantIds, userId);
            Map<UUID, Integer> opponentDrains = generateOpponentDrains(opponentIds);
            Long result = raceRedisRepository.executeEngineHack(raceId, userId, opponentDrains);
            return handleEngineHackResult(raceId, userId, result, opponentDrains);
        } catch (ServiceException e) {
            log.warn("Redis unavailable for engine-hack race={} user={}, falling back to DB", raceId, userId);
            return false;
        }
    }

    private boolean handleEngineHackResult(UUID raceId, UUID userId, Long result, Map<UUID, Integer> opponentDrains) {
        if (result == null || result == -2L || result == -4L) return false;
        if (result == -1L) throw new RaceStateException("Race is not active: " + raceId, HttpStatus.BAD_REQUEST);
        if (result == -3L) throw new ParticipantException("Insufficient points, required: 20", HttpStatus.PAYMENT_REQUIRED);

        saveEngineHackOutboxEvent(raceId, userId, result, opponentDrains);
        return true;
    }

    private void saveEngineHackOutboxEvent(UUID raceId, UUID userId, long initiatorScore, Map<UUID, Integer> opponentDrains) {
        Map<String, Integer> serialisableDrains = new LinkedHashMap<>();
        opponentDrains.forEach((id, drain) -> serialisableDrains.put(id.toString(), drain));

        Map<String, Object> payload = new HashMap<>();
        payload.put("initiatorId", userId.toString());
        payload.put("initiatorScore", initiatorScore);
        payload.put("opponentDrains", serialisableDrains);
        outboxWriter.save(raceId, OutboxEventType.ENGINE_HACK_USED, payload);
    }

    private void applyEngineHackViaDb(UUID raceId, UUID userId) {
        participantRepository.deductPoints(raceId, userId, 20)
                .orElseThrow(() -> new ParticipantException("Insufficient points, required: 20", HttpStatus.PAYMENT_REQUIRED));
        List<RaceParticipant> allParticipants = participantRepository.findAllByRaceId(raceId);
        Map<UUID, Integer> dbOpponentDrains = new LinkedHashMap<>();
        allParticipants.stream()
                .filter(p -> !p.userId().equals(userId))
                .forEach(p -> dbOpponentDrains.put(p.userId(), ThreadLocalRandom.current().nextInt(11)));
        participantRepository.applyEngineHack(raceId, dbOpponentDrains);
    }

    private List<UUID> filterOpponents(List<UUID> participantIds, UUID userId) {
        return participantIds.stream().filter(id -> !id.equals(userId)).toList();
    }

    private Map<UUID, Integer> generateOpponentDrains(List<UUID> opponentIds) {
        Map<UUID, Integer> drains = new LinkedHashMap<>();
        opponentIds.forEach(id -> drains.put(id, ThreadLocalRandom.current().nextInt(11)));
        return drains;
    }

}
