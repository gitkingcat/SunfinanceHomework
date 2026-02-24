package com.racing.redis;

import com.racing.dto.Winner;
import com.racing.exception.ServiceException;
import com.racing.model.RaceParticipant;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.DefaultTypedTuple;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static com.racing.model.RaceStatus.FINISHED;

@Repository
@Slf4j
public class RaceRedisRepository {

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> driveScript;
    private final DefaultRedisScript<Long> oilSlickScript;
    private final DefaultRedisScript<Long> engineHackScript;
    private final CircuitBreaker circuitBreaker;

    public RaceRedisRepository(StringRedisTemplate redisTemplate,
                               DefaultRedisScript<Long> driveScript,
                               DefaultRedisScript<Long> oilSlickScript,
                               DefaultRedisScript<Long> engineHackScript,
                               CircuitBreaker redisCircuitBreaker) {
        this.redisTemplate = redisTemplate;
        this.driveScript = driveScript;
        this.oilSlickScript = oilSlickScript;
        this.engineHackScript = engineHackScript;
        this.circuitBreaker = redisCircuitBreaker;
    }

    private String metaKey(UUID raceId) {
        return "race:" + raceId + ":meta";
    }

    private String leaderboardKey(UUID raceId) {
        return "race:" + raceId + ":leaderboard";
    }

    private String freezeKey(UUID raceId, String userId) {
        return "race:" + raceId + ":freeze:" + userId;
    }

    private <T> T executeWithBreaker(Supplier<T> supplier) {
        try {
            return circuitBreaker.executeSupplier(supplier);
        } catch (Exception e) {
            throw new ServiceException("Redis unavailable", e);
        }
    }

    public void seedRace(UUID raceId, int durationSeconds, List<RaceParticipant> participants) {
        executeWithBreaker(() -> {
            redisTemplate.opsForHash().putAll(metaKey(raceId),
                    java.util.Map.of("status", "ACTIVE",
                            "durationSeconds", String.valueOf(durationSeconds)));

            if (!participants.isEmpty()) {
                Set<ZSetOperations.TypedTuple<String>> tuples = participants.stream()
                        .map(p -> new DefaultTypedTuple<>(p.userId().toString(), (double) p.score()))
                        .collect(Collectors.toSet());
                redisTemplate.opsForZSet().add(leaderboardKey(raceId), tuples);
            }
            return null;
        });
    }

    public void seedFreeze(UUID raceId, UUID userId, long ttlSeconds) {
        executeWithBreaker(() -> {
            redisTemplate.opsForValue().set(freezeKey(raceId, userId.toString()), "1",
                    Duration.ofSeconds(ttlSeconds));
            return null;
        });
    }

    public void markRaceFinished(UUID raceId) {
        executeWithBreaker(() -> {
            redisTemplate.opsForHash().put(metaKey(raceId), "status", FINISHED.name());
            return null;
        });
    }

    public List<UUID> getParticipantIds(UUID raceId) {
        return executeWithBreaker(() -> {
            Boolean metaExists = redisTemplate.hasKey(metaKey(raceId));
            if (!metaExists) {
                return null;
            }
            return Optional.ofNullable(redisTemplate.opsForZSet().range(leaderboardKey(raceId), 0, -1))
                    .map(members -> members.stream().map(UUID::fromString).toList())
                    .orElse(List.of());
        });
    }

    public List<RaceParticipant> getLeaderboard(UUID raceId) {
        return executeWithBreaker(() -> {
            Boolean metaExists = redisTemplate.hasKey(metaKey(raceId));
            if (!metaExists) {
                return null;
            }
            return Optional.ofNullable(
                    redisTemplate.opsForZSet().reverseRangeWithScores(leaderboardKey(raceId), 0, -1))
                    .map(entries -> entries.stream()
                            .map(t -> new RaceParticipant(null, raceId,
                                    UUID.fromString(Objects.requireNonNull(t.getValue())),
                                    Objects.requireNonNull(t.getScore()).intValue(), null, null))
                            .toList())
                    .orElse(List.of());
        });
    }

    public List<Winner> getTop3(UUID raceId) {
        return executeWithBreaker(() -> {
            Boolean metaExists = redisTemplate.hasKey(metaKey(raceId));
            if (!metaExists) {
                return null;
            }
            AtomicInteger rank = new AtomicInteger(1);
            return Optional.ofNullable(
                    redisTemplate.opsForZSet().reverseRangeWithScores(leaderboardKey(raceId), 0, 2))
                    .map(top3 -> top3.stream()
                            .map(t -> new Winner(UUID.fromString(Objects.requireNonNull(t.getValue())),
                                    Objects.requireNonNull(t.getScore()).intValue(), rank.getAndIncrement()))
                            .toList())
                    .orElse(List.of());
        });
    }

    public Long executeDrive(UUID raceId, UUID userId, int points) {
        return executeWithBreaker(() -> {
            List<String> keys = List.of(
                    metaKey(raceId),
                    leaderboardKey(raceId),
                    freezeKey(raceId, userId.toString()));
            return redisTemplate.execute(driveScript, keys,
                    userId.toString(), String.valueOf(points));
        });
    }

    public Long executeOilSlick(UUID raceId, UUID userId, int ttlSeconds, List<UUID> opponentIds) {
        return executeWithBreaker(() -> {
            List<String> keys = new ArrayList<>();
            keys.add(metaKey(raceId));
            keys.add(leaderboardKey(raceId));
            opponentIds.forEach(opId -> keys.add(freezeKey(raceId, opId.toString())));

            return redisTemplate.execute(oilSlickScript, keys,
                    userId.toString(), "10", String.valueOf(ttlSeconds));
        });
    }

    public Long executeEngineHack(UUID raceId, UUID userId, Map<UUID, Integer> opponentDrains) {
        return executeWithBreaker(() -> {
            List<String> keys = List.of(metaKey(raceId), leaderboardKey(raceId));

            List<String> args = new ArrayList<>();
            args.add(userId.toString());
            args.add("20");
            opponentDrains.forEach((opId, drain) -> {
                args.add(opId.toString());
                args.add(String.valueOf(drain));
            });

            return redisTemplate.execute(engineHackScript, keys, args.toArray(new String[0]));
        });
    }
}
