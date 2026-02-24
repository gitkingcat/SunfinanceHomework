package com.racing.service;

import com.racing.client.EngineClient;
import com.racing.dto.DriveResponse;
import com.racing.exception.ParticipantException;
import com.racing.exception.RaceStateException;
import com.racing.exception.ServiceException;
import com.racing.outbox.OutboxEventType;
import com.racing.outbox.OutboxWriter;
import com.racing.redis.RaceRedisRepository;
import com.racing.repository.ParticipantRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@Slf4j
public class DriveService {

    private final EngineClient engineClient;
    private final RaceGuard raceGuard;
    private final ParticipantRepository participantRepository;
    private final RaceRedisRepository raceRedisRepository;
    private final OutboxWriter outboxWriter;

    public DriveService(EngineClient engineClient,
                        RaceGuard raceGuard,
                        ParticipantRepository participantRepository,
                        RaceRedisRepository raceRedisRepository,
                        OutboxWriter outboxWriter) {
        this.engineClient = engineClient;
        this.raceGuard = raceGuard;
        this.participantRepository = participantRepository;
        this.raceRedisRepository = raceRedisRepository;
        this.outboxWriter = outboxWriter;
    }

    public DriveResponse drive(UUID raceId, UUID userId) {
        int points = fetchPoints();

        try {
            Long result = raceRedisRepository.executeDrive(raceId, userId, points);

            if (result == null || result == -2L) {
                return driveViaDb(raceId, userId, points);
            }
            if (result == -1L) {
                throw new RaceStateException("Race is not active: " + raceId, HttpStatus.BAD_REQUEST);
            }
            if (result == -3L) {
                throw new ParticipantException("User " + userId + " is not a participant in this race", HttpStatus.FORBIDDEN);
            }
            if (result == -4L) {
                return new DriveResponse(0);
            }

            outboxWriter.save(raceId, OutboxEventType.DRIVE_SCORED,
                    Map.of("userId", userId.toString(), "newScore", result));
            return new DriveResponse(points);

        } catch (ServiceException e) {
            log.warn("Redis unavailable for drive race={} user={}, falling back to DB", raceId, userId);
            return driveViaDb(raceId, userId, points);
        }
    }

    private DriveResponse driveViaDb(UUID raceId, UUID userId, int points) {
        raceGuard.requireActiveRace(raceId);
        raceGuard.requireParticipant(raceId, userId);
        if (participantRepository.isFrozen(raceId, userId)) {
            return new DriveResponse(0);
        }
        Optional<Integer> newScore = participantRepository.atomicDriveUpdate(raceId, userId, points);
        return new DriveResponse(newScore.isPresent() ? points : 0);
    }

    private int fetchPoints() {
        try {
            return engineClient.earnPoints();
        } catch (Exception exception) {
            throw new ServiceException("Engine API unavailable.", exception);
        }
    }
}
