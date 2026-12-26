package com.nt.common.response;

import java.time.LocalDateTime;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    private String status;   // Always "SUCCESS" or "FAILURE"
    private boolean success; // Always true or false
    private String message;
    private T data;
    private Map<String, String> errors;
    private LocalDateTime timestamp;

    public ApiResponse(String status, boolean success, String message, T data, Map<String, String> errors) {
        this.status = status;
        this.success = success;
        this.message = message;
        this.data = data;
        this.errors = errors;
        this.timestamp = LocalDateTime.now();
    }

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>("SUCCESS", true, message, data, null);
    }

    public static <T> ApiResponse<T> success(String message) {
        return new ApiResponse<>("SUCCESS", true, message, null, null);
    }

    public static <T> ApiResponse<T> failure(String message) {
        return new ApiResponse<>("FAILURE", false, message, null, null);
    }

    public static <T> ApiResponse<T> validationFailure(String message, Map<String, String> fieldErrors) {
        return new ApiResponse<>("FAILURE", false, message, null, fieldErrors);
    }

    public String getStatus() {
        return status;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    public T getData() {
        return data;
    }

    public Map<String, String> getErrors() {
        return errors;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
