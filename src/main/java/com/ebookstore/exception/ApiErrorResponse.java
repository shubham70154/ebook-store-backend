package com.ebookstore.exception;

import java.time.LocalDateTime;
import java.util.Map;

public record ApiErrorResponse(
        LocalDateTime timestamp,
        int status,
        String message,
        Map<String, String> errors
) {
    public ApiErrorResponse(int status, String message) {
        this(LocalDateTime.now(), status, message, Map.of());
    }

    public ApiErrorResponse(int status, String message, Map<String, String> errors) {
        this(LocalDateTime.now(), status, message, errors);
    }
}
