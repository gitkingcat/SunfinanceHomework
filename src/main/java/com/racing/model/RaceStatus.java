package com.racing.model;

import com.fasterxml.jackson.annotation.JsonValue;

public enum RaceStatus {
    PENDING,
    ACTIVE,
    FINISHED;

    @JsonValue
    public String toJson() {
        return name().toLowerCase();
    }
}
