package com.college.doccategorization.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Uniform error response body returned by {@code GlobalExceptionHandler}.
 */
public class ApiErrorResponse {

    private int status;
    private String error;
    private String message;
    private String path;
    private LocalDateTime timestamp;
    private List<String> fieldErrors;

    public static ApiErrorResponse of(int status, String error, String message, String path) {
        ApiErrorResponse r = new ApiErrorResponse();
        r.status    = status;
        r.error     = error;
        r.message   = message;
        r.path      = path;
        r.timestamp = LocalDateTime.now();
        return r;
    }

    // Getters and setters

    public int getStatus() { return status; }
    public void setStatus(int status) { this.status = status; }

    public String getError() { return error; }
    public void setError(String error) { this.error = error; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }

    public List<String> getFieldErrors() { return fieldErrors; }
    public void setFieldErrors(List<String> fieldErrors) { this.fieldErrors = fieldErrors; }
}
