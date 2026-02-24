package com.racing.exception;

import org.springframework.http.HttpStatus;

public class RaceStateException extends RuntimeException {
    private final HttpStatus status;

    public RaceStateException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
