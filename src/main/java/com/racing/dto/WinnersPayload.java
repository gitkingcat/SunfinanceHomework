package com.racing.dto;

import java.util.List;
import java.util.UUID;

public record WinnersPayload(UUID raceId, List<Winner> winners) {}
