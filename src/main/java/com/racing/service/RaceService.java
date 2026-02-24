package com.racing.service;

import com.racing.dto.RaceResponse;
import com.racing.exception.RaceStateException;
import com.racing.exception.ServiceException;
import com.racing.model.Race;
import com.racing.model.RaceParticipant;
import com.racing.model.RaceStatus;
import com.racing.redis.RaceRedisRepository;
import com.racing.repository.ParticipantRepository;
import com.racing.repository.RaceRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

@Service
@Slf4j
public class RaceService {

    private final RaceGuard raceGuard;
    private final RaceRepository raceRepository;
    private final ParticipantRepository participantRepository;
    private final RaceRedisRepository raceRedisRepository;

    public RaceService(RaceGuard raceGuard,
                       RaceRepository raceRepository,
                       ParticipantRepository participantRepository,
                       RaceRedisRepository raceRedisRepository) {
        this.raceGuard = raceGuard;
        this.raceRepository = raceRepository;
        this.participantRepository = participantRepository;
        this.raceRedisRepository = raceRedisRepository;
    }

    public UUID createRace(int durationSeconds) {
        return raceRepository.create(durationSeconds);
    }

    public void joinRace(UUID raceId, UUID userId) {
        Race race = raceGuard.requireRace(raceId);

        if (race.status() != RaceStatus.PENDING) {
            throw new RaceStateException("Race already started or finished: " + raceId, HttpStatus.CONFLICT);
        }

        boolean inserted = participantRepository.joinRace(raceId, userId);
        if (!inserted) {
            throw new RaceStateException("Race already started or finished: " + raceId, HttpStatus.CONFLICT);
        }
    }

    public void startRace(UUID raceId) {
        Race race = raceGuard.requireRace(raceId);
        initRace(race);
    }

    @Transactional(readOnly = true)
    public RaceResponse getRace(UUID raceId) {
        Race race = raceGuard.requireRace(raceId);

        List<RaceParticipant> participants = getLeaderboard(raceId);

        List<RaceResponse.ParticipantEntry> leaderboard = IntStream.range(0, participants.size())
                .mapToObj(i -> new RaceResponse.ParticipantEntry(
                        i + 1,
                        participants.get(i).userId(),
                        participants.get(i).score()))
                .toList();

        return new RaceResponse(race.id(), race.durationSeconds(), race.status(), race.startedAt(),
                leaderboard, race.createdAt(), race.updatedAt());
    }

    private List<RaceParticipant> getLeaderboard(UUID raceId) {
        try {
            List<RaceParticipant> fromRedis = raceRedisRepository.getLeaderboard(raceId);
            if (fromRedis != null) {
                return fromRedis;
            }
        } catch (ServiceException e) {
            log.warn("Redis unavailable for leaderboard read of race {}, falling back to DB", raceId);
        }
        return participantRepository.findAllByRaceIdOrderByScoreDesc(raceId);
    }

    private void initRace(Race race) {
        if (!raceRepository.startRace(race.id())) {
            throw new RaceStateException("Race already started or finished: " + race.id(), HttpStatus.CONFLICT);
        }
        List<RaceParticipant> participants = participantRepository.findAllByRaceId(race.id());
        try {
            raceRedisRepository.seedRace(race.id(), race.durationSeconds(), participants);
        } catch (ServiceException e) {
            log.warn("Could not seed Redis for race {} — rehydration will repair on next startup", race.id());
        }
    }
}
