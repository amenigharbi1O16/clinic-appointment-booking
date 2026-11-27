package tn.clinic.rest.dto;

import java.util.LinkedHashMap;
import java.util.Map;

/** Stable JSON error envelope; JavaBean accessors expose its safe fields and no exception trace. */
public class ErrorResponseDto {
    private int status;
    private String error;
    private String message;
    private Map<String, String> fieldErrors = new LinkedHashMap<>();

    public ErrorResponseDto() {
    }

    public ErrorResponseDto(int status, String error, String message, Map<String, String> fieldErrors) {
        this.status = status;
        this.error = error;
        this.message = message;
        this.fieldErrors = fieldErrors == null ? new LinkedHashMap<>() : new LinkedHashMap<>(fieldErrors);
    }

    public int getStatus() { return status; }
    public void setStatus(int status) { this.status = status; }
    public String getError() { return error; }
    public void setError(String error) { this.error = error; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public Map<String, String> getFieldErrors() { return fieldErrors; }
    public void setFieldErrors(Map<String, String> fieldErrors) {
        this.fieldErrors = fieldErrors == null ? new LinkedHashMap<>() : new LinkedHashMap<>(fieldErrors);
    }
}
