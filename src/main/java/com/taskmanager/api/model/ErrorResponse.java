package com.taskmanager.api.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        int status,
        String message,
        Map<String, String> errors,
        LocalDateTime timestamp,
        String traceId
) {
    public ErrorResponse(int status, String message, Map<String, String> errors) {
        this(status, message, errors, LocalDateTime.now(), null);
    }

    public ErrorResponse(int status, String message, Map<String, String> errors, LocalDateTime timestamp) {
        this(status, message, errors, timestamp, null);
    }
}
