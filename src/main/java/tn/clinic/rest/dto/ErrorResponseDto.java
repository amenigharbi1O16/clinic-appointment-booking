package tn.clinic.rest.dto;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Uniform JSON error envelope returned by {@code ApiExceptionMapper} and {@code RestSecurityFilter}
 * across all {@code /api/*} endpoints.
 *
 * <p><b>DTO Contract:</b> Exposes {@code status}, {@code error}, {@code message}, and defensive-copied
 * {@code fieldErrors} via JSON-B accessors while ensuring internal stack traces never serialize to clients.</p>
 */
public class ErrorResponseDto {
    private int status;
    private String error;
    private String message;
    private Map<String, String> fieldErrors = new LinkedHashMap<>();

    /** Public no-argument constructor required by JSON-B. */
    public ErrorResponseDto() {
    }

    /**
     * Builds a safe error envelope with defensive copying of {@code fieldErrors}.
     *
     * @param status      HTTP status code
     * @param error       machine-readable error identifier
     * @param message     safe user-facing description
     * @param fieldErrors map of invalid field names to messages (null is normalized to empty)
     */
    public ErrorResponseDto(int status, String error, String message, Map<String, String> fieldErrors) {
        this.status = status;
        this.error = error;
        this.message = message;
        // Defensively copy fieldErrors or normalize null to an empty LinkedHashMap.
        this.fieldErrors = fieldErrors == null ? new LinkedHashMap<>() : new LinkedHashMap<>(fieldErrors);
    }

    /** Returns the HTTP status code mirrored in the JSON body. */
    public int getStatus() { return status; }
    /** Sets the HTTP status code. */
    public void setStatus(int status) { this.status = status; }
    /** Returns the machine-readable error code (for example {@code VALIDATION_ERROR} or {@code CONFLICT}). */
    public String getError() { return error; }
    /** Sets the machine-readable error code. */
    public void setError(String error) { this.error = error; }
    /** Returns the safe user-facing error summary. */
    public String getMessage() { return message; }
    /** Sets the user-facing error summary. */
    public void setMessage(String message) { this.message = message; }
    /** Returns per-field validation error messages keyed by JSON field name. */
    public Map<String, String> getFieldErrors() { return fieldErrors; }
    /** Sets per-field validation errors, copying into a mutable map or empty map when null. */
    public void setFieldErrors(Map<String, String> fieldErrors) {
        // Defensively copy incoming map or normalize null to empty.
        this.fieldErrors = fieldErrors == null ? new LinkedHashMap<>() : new LinkedHashMap<>(fieldErrors);
    }
}
