package com.racing.repository;

import com.racing.model.RaceParticipantEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ParticipantJpaRepository
        extends JpaRepository<RaceParticipantEntity, Long>, JpaSpecificationExecutor<RaceParticipantEntity> {

    List<RaceParticipantEntity> findByRaceIdOrderByScoreDesc(UUID raceId);

    List<RaceParticipantEntity> findTop3ByRaceIdOrderByScoreDesc(UUID raceId);

    boolean existsByRaceIdAndUserId(UUID raceId, UUID userId);

    @Query(value =
            "SELECT EXISTS (" +
            "  SELECT 1 FROM race_participants participants " +
            "  JOIN races race ON race.id = participants.race_id " +
            "  WHERE participants.user_id = :userId AND race.status = 'PENDING'" +
            ")",
            nativeQuery = true)
    boolean existsByUserIdInAnyPendingRace(@Param("userId") UUID userId);

    Optional<RaceParticipantEntity> findByRaceIdAndUserId(UUID raceId, UUID userId);

    @Query(value =
            "SELECT frozen_until IS NOT NULL AND frozen_until > NOW() " +
            "FROM race_participants " +
            "WHERE race_id = :raceId AND user_id = :userId",
            nativeQuery = true)
    boolean isFrozen(@Param("raceId") UUID raceId, @Param("userId") UUID userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value =
            "UPDATE race_participants " +
            "SET score = score + :points " +
            "WHERE race_id = :raceId AND user_id = :userId " +
            "  AND EXISTS (SELECT 1 FROM races WHERE id = :raceId AND status = 'ACTIVE') " +
            "  AND (frozen_until IS NULL OR frozen_until < NOW())",
            nativeQuery = true)
    int incrementScoreIfActiveAndNotFrozen(
            @Param("raceId") UUID raceId,
            @Param("userId") UUID userId,
            @Param("points") int points);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE RaceParticipantEntity participant " +
           "SET participant.score = participant.score - :cost " +
           "WHERE participant.raceId = :raceId AND participant.userId = :userId AND participant.score >= :cost")
    int deductPointsIfSufficient(
            @Param("raceId") UUID raceId,
            @Param("userId") UUID userId,
            @Param("cost") int cost);

    @Modifying(clearAutomatically = true)
    @Query(value =
            "UPDATE race_participants " +
            "SET frozen_until = GREATEST(COALESCE(frozen_until, NOW()), NOW()) " +
            "                   + CAST(:freezeMs AS INTEGER) * INTERVAL '1 millisecond' " +
            "WHERE race_id = :raceId AND user_id != :userId",
            nativeQuery = true)
    void applyFreezeToOpponents(
            @Param("raceId") UUID raceId,
            @Param("userId") UUID userId,
            @Param("freezeMs") long freezeMs);

    List<RaceParticipantEntity> findByRaceId(UUID raceId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE RaceParticipantEntity participant SET participant.score = :score WHERE participant.raceId = :raceId AND participant.userId = :userId")
    void setScore(@Param("raceId") UUID raceId, @Param("userId") UUID userId, @Param("score") int score);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE RaceParticipantEntity participant SET participant.frozenUntil = :frozenUntil WHERE participant.raceId = :raceId AND participant.userId = :userId")
    void setFrozenUntil(@Param("raceId") UUID raceId, @Param("userId") UUID userId,
                       @Param("frozenUntil") OffsetDateTime frozenUntil);
}
