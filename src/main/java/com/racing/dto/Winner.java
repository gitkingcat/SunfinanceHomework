package com.racing.dto;

import java.util.UUID;

public record Winner(UUID userId, int score, int rank) {}
