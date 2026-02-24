package com.racing.repository;

import com.racing.dto.Winner;
import com.racing.exception.RaceStateException;
import org.springframework.http.HttpStatus;
import com.racing.model.RaceEntity;
import com.racing.model.RaceStatus;
import com.racing.model.RaceParticipant;
import com.racing.model.RaceParticipantEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

@Repository
public class ParticipantRepository {

    private final ParticipantJpaRepository jpaRepository;
    private final EntityManager entityManager;

    public ParticipantRepository(ParticipantJpaRepository jpaRepository,
                                  EntityManager entityManager) {
        this.jpaRepository = jpaRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public boolean joinRace(UUID raceId, UUID userId) {
        entityManager.createNativeQuery("SELECT pg_advisory_xact_lock(:key)")
                .setParameter("key", userId.getMostSignificantBits() ^ userId.getLeastSignificantBits())
                .getSingleResult();

        RaceEntity race = entityManager.find(RaceEntity.class, raceId, LockModeType.PESSIMISTIC_WRITE);
        if (race == null || RaceStatus.PENDING != race.getStatus()) {
            return false;
        }
        if (jpaRepository.existsByUserIdInAnyPendingRace(userId)) {
            throw new RaceStateException("User is already registered in an upcoming race", HttpStatus.CONFLICT);
        }
        try {
            jpaRepository.saveAndFlush(new RaceParticipantEntity(raceId, userId));
            return true;
        } catch (DataIntegrityViolationException e) {
            throw new RaceStateException("User has already joined this race", HttpStatus.CONFLICT);
        }
    }

    @Transactional(readOnly = true)
    public boolean existsByRaceIdAndUserId(UUID raceId, UUID userId) {
        return !jpaRepository.existsByRaceIdAndUserId(raceId, userId);
    }

    @Transactional(readOnly = true)
    public boolean isFrozen(UUID raceId, UUID userId) {
        return jpaRepository.isFrozen(raceId, userId);
    }

    @Transactional
    public Optional<Integer> atomicDriveUpdate(UUID raceId, UUID userId, int points) {
        int rows = jpaRepository.incrementScoreIfActiveAndNotFrozen(raceId, userId, points);
        if (rows == 0) {
            return Optional.empty();
        }
        return jpaRepository.findByRaceIdAndUserId(raceId, userId)
                .map(RaceParticipantEntity::getScore);
    }

    @Transactional
    public Optional<Integer> deductPoints(UUID raceId, UUID userId, int cost) {
        int rows = jpaRepository.deductPointsIfSufficient(raceId, userId, cost);
        if (rows == 0) {
            return Optional.empty();
        }
        return jpaRepository.findByRaceIdAndUserId(raceId, userId)
                .map(RaceParticipantEntity::getScore);
    }

    @Transactional
    public void applyOilSlick(UUID raceId, UUID userId, long freezeMs) {
        jpaRepository.applyFreezeToOpponents(raceId, userId, freezeMs);
    }

    @Transactional
    public void applyEngineHack(UUID raceId, Map<UUID, Integer> drains) {
        drains.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> jpaRepository.findByRaceIdAndUserId(raceId, entry.getKey()).ifPresent(p -> {
                    int newScore = Math.max(0, p.getScore() - entry.getValue());
                    jpaRepository.setScore(raceId, entry.getKey(), newScore);
                }));
    }

    @Transactional(readOnly = true)
    public List<Winner> findTop3ByRaceIdOrderByScoreDesc(UUID raceId) {
        List<RaceParticipantEntity> top3 = jpaRepository.findTop3ByRaceIdOrderByScoreDesc(raceId);
        return IntStream.range(0, top3.size())
                .mapToObj(i -> new Winner(top3.get(i).getUserId(), top3.get(i).getScore(), i + 1))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RaceParticipant> findAllByRaceIdOrderByScoreDesc(UUID raceId) {
        return jpaRepository.findByRaceIdOrderByScoreDesc(raceId).stream()
                .map(RaceParticipantEntity::toRecord)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RaceParticipant> findAllByRaceId(UUID raceId) {
        return jpaRepository.findByRaceId(raceId).stream()
                .map(RaceParticipantEntity::toRecord)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<RaceParticipant> findByRaceIdAndUserId(UUID raceId, UUID userId) {
        return jpaRepository.findByRaceIdAndUserId(raceId, userId)
                .map(RaceParticipantEntity::toRecord);
    }

    @Transactional
    public void setScore(UUID raceId, UUID userId, int score) {
        jpaRepository.setScore(raceId, userId, score);
    }

    @Transactional
    public void setFrozenUntil(UUID raceId, UUID userId, OffsetDateTime frozenUntil) {
        jpaRepository.setFrozenUntil(raceId, userId, frozenUntil);
    }
}
