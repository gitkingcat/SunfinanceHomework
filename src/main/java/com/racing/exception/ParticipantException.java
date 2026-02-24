package com.racing.exception;

import org.springframework.http.HttpStatus;

public class ParticipantException extends RuntimeException {
    private final HttpStatus status;

    public ParticipantException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
