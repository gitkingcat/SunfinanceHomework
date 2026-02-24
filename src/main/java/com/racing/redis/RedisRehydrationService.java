package com.racing.redis;

import com.racing.model.Race;
import com.racing.model.RaceParticipant;
import com.racing.repository.ParticipantRepository;
import com.racing.repository.RaceRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Component
@Slf4j
public class RedisRehydrationService implements ApplicationRunner {

    private final RaceRepository raceRepository;
    private final ParticipantRepository participantRepository;
    private final RaceRedisRepository raceRedisRepository;

    public RedisRehydrationService(RaceRepository raceRepository,
                                   ParticipantRepository participantRepository,
                                   RaceRedisRepository raceRedisRepository) {
        this.raceRepository = raceRepository;
        this.participantRepository = participantRepository;
        this.raceRedisRepository = raceRedisRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info("Starting Redis rehydration...");

        List<Race> activeRaces = raceRepository.findAllActive();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        for (Race race : activeRaces) {
            try {
                List<RaceParticipant> participants = participantRepository.findAllByRaceId(race.id());
                raceRedisRepository.seedRace(race.id(), race.durationSeconds(), participants);

                for (RaceParticipant p : participants) {
                    if (p.frozenUntil() != null && p.frozenUntil().isAfter(now)) {
                        long ttlSeconds = Duration.between(now, p.frozenUntil()).getSeconds();
                        if (ttlSeconds > 0) {
                            raceRedisRepository.seedFreeze(race.id(), p.userId(), ttlSeconds);
                        }
                    }
                }

                log.info("Rehydrated race {} with {} participants", race.id(), participants.size());
            } catch (Exception e) {
                log.error("Failed to rehydrate race {}", race.id(), e);
            }
        }

        log.info("Redis rehydration complete — {} active race(s) loaded", activeRaces.size());
    }
}
