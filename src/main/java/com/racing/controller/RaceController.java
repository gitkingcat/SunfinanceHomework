package com.racing.controller;

import com.racing.dto.CreateRaceRequest;
import com.racing.dto.CreateRaceResponse;
import com.racing.dto.DriveResponse;
import com.racing.dto.RaceResponse;
import com.racing.service.ActionService;
import com.racing.service.DriveService;
import com.racing.service.RaceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/races")
public class RaceController {

    private final RaceService raceService;
    private final DriveService driveService;
    private final ActionService actionService;

    public RaceController(
            RaceService raceService,
            DriveService driveService,
            ActionService actionService) {
        this.raceService = raceService;
        this.driveService = driveService;
        this.actionService = actionService;
    }

    @PostMapping
    public ResponseEntity<CreateRaceResponse> createRace(
            @Valid @RequestBody CreateRaceRequest request) {
        UUID raceId = raceService.createRace(request.durationInSeconds());
        return ResponseEntity.status(201).body(new CreateRaceResponse(raceId));
    }

    @PostMapping("/{id}/join")
    public ResponseEntity<Void> joinRace(
            @PathVariable UUID id,
            @RequestHeader("X-User-ID") UUID userId) {
        raceService.joinRace(id, userId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/start")
    public ResponseEntity<Void> startRace(@PathVariable UUID id) {
        raceService.startRace(id);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/drive")
    public ResponseEntity<DriveResponse> drive(
            @PathVariable UUID id,
            @RequestHeader("X-User-ID") UUID userId) {
        return ResponseEntity.ok(driveService.drive(id, userId));
    }

    @PostMapping("/{id}/abilities/oil-slick")
    public ResponseEntity<Void> oilSlick(
            @PathVariable UUID id,
            @RequestHeader("X-User-ID") UUID userId) {
        actionService.useOilSlick(id, userId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/abilities/engine-hack")
    public ResponseEntity<Void> engineHack(
            @PathVariable UUID id,
            @RequestHeader("X-User-ID") UUID userId) {
        actionService.useEngineHack(id, userId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<RaceResponse> getRace(@PathVariable UUID id) {
        return ResponseEntity.ok(raceService.getRace(id));
    }
}
