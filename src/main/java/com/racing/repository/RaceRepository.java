package com.racing.repository;

import com.racing.model.Race;
import com.racing.model.RaceEntity;
import com.racing.model.RaceStatus;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RaceRepository {

    private final RaceJpaRepository jpaRepository;

    public RaceRepository(RaceJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Transactional
    public UUID create(int durationSeconds) {
        return jpaRepository.save(new RaceEntity(durationSeconds)).getId();
    }

    @Transactional(readOnly = true)
    public Optional<Race> findById(UUID raceId) {
        return jpaRepository.findById(raceId).map(RaceEntity::toRecord);
    }

    @Transactional
    public boolean startRace(UUID raceId) {
        return jpaRepository.startIfPending(raceId) > 0;
    }

    @Transactional(readOnly = true)
    public List<Race> findAllActive() {
        return jpaRepository.findAllActive().stream()
                .map(RaceEntity::toRecord)
                .toList();
    }

    @Transactional
    public List<UUID> finishElapsedRaces() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        List<RaceEntity> expired = jpaRepository.findAllActiveWithLock().stream()
                .filter(r -> r.getStartedAt() != null
                        && !r.getStartedAt().plusSeconds(r.getDurationSeconds()).isAfter(now))
                .toList();

        expired.forEach(race -> {
            race.setStatus(RaceStatus.FINISHED);
            race.setUpdatedAt(now);
        });
        jpaRepository.saveAll(expired);

        return expired.stream().map(RaceEntity::getId).toList();
    }
}
