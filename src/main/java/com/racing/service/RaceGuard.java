package com.racing.service;

import com.racing.exception.ParticipantException;
import com.racing.exception.RaceStateException;
import com.racing.model.Race;
import com.racing.model.RaceStatus;
import com.racing.repository.ParticipantRepository;
import com.racing.repository.RaceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class RaceGuard {

    private final RaceRepository raceRepository;
    private final ParticipantRepository participantRepository;

    public RaceGuard(RaceRepository raceRepository, ParticipantRepository participantRepository) {
        this.raceRepository = raceRepository;
        this.participantRepository = participantRepository;
    }

    public Race requireRace(UUID raceId) {
        return raceRepository.findById(raceId)
                .orElseThrow(() -> new RaceStateException("Race not found: " + raceId, HttpStatus.NOT_FOUND));
    }

    public Race requireActiveRace(UUID raceId) {
        Race race = requireRace(raceId);
        if (race.status() != RaceStatus.ACTIVE) {
            throw new RaceStateException("Race is not active: " + raceId, HttpStatus.BAD_REQUEST);
        }
        return race;
    }

    public void requireParticipant(UUID raceId, UUID userId) {
        if (participantRepository.existsByRaceIdAndUserId(raceId, userId)) {
            throw new ParticipantException("User " + userId + " is not a participant in this race", HttpStatus.FORBIDDEN);
        }
    }
}
