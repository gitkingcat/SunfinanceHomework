package com.racing.scheduler;

import com.racing.client.ReportingClient;
import com.racing.dto.Winner;
import com.racing.exception.ServiceException;
import com.racing.redis.RaceRedisRepository;
import com.racing.repository.ParticipantRepository;
import com.racing.repository.RaceRepository;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@Slf4j
public class RaceExpiryScheduler {

    private final RaceRepository raceRepository;
    private final ParticipantRepository participantRepository;
    private final ReportingClient reportingClient;
    private final RaceRedisRepository raceRedisRepository;

    public RaceExpiryScheduler(
            RaceRepository raceRepository,
            ParticipantRepository participantRepository,
            ReportingClient reportingClient,
            RaceRedisRepository raceRedisRepository) {
        this.raceRepository = raceRepository;
        this.participantRepository = participantRepository;
        this.reportingClient = reportingClient;
        this.raceRedisRepository = raceRedisRepository;
    }

    @Scheduled(fixedDelay = 500)
    @SchedulerLock(name = "raceExpiryTask", lockAtMostFor = "PT9S", lockAtLeastFor = "PT0.5S")
    public void expireFinishedRaces() {
        List<UUID> justFinished = raceRepository.finishElapsedRaces();

        if (!justFinished.isEmpty()) {
            log.info("Finished {} race(s): {}", justFinished.size(), justFinished);
        }

        justFinished.forEach(raceId -> {
            try {
                raceRedisRepository.markRaceFinished(raceId);
            } catch (ServiceException e) {
                log.warn("Could not mark race {} as finished in Redis", raceId);
            }

            List<Winner> top3;
            try {
                top3 = raceRedisRepository.getTop3(raceId);
                if (top3 == null) {
                    top3 = participantRepository.findTop3ByRaceIdOrderByScoreDesc(raceId);
                }
            } catch (ServiceException e) {
                top3 = participantRepository.findTop3ByRaceIdOrderByScoreDesc(raceId);
            }

            reportingClient.reportWinners(raceId, top3);
        });
    }
}
