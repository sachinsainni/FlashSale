package com.appdeft.common;

import java.time.Instant;
import java.util.Map;

public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        Map<String, String> validationErrors
) {
    public static ApiError of(int status, String error, String message) {
        return new ApiError(Instant.now(), status, error, message, Map.of());
    }

    public static ApiError validation(Map<String, String> errors) {
        return new ApiError(Instant.now(), 400, "Validation failed", "Request payload is invalid", errors);
    }
}
