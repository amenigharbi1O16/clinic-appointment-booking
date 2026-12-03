package tn.clinic.service.exception;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Boundary validation failure carrying immutable per-field error descriptions for REST JSON
 * payloads (distinct from {@link BusinessException} service-layer failures).
 *
 * <p><b>Collaborators:</b> Thrown by {@code AppointmentRequestDto#toDomain()} and
 * {@code AuthResource}; unwrapped and mapped to HTTP 400 ({@code "VALIDATION_ERROR"}) with
 * {@code fieldErrors} by {@code ApiExceptionMapper}.</p>
 */
public class ApiValidationException extends RuntimeException {
    /** Immutable insertion-ordered map of field names to user-safe validation messages. */
    private final Map<String, String> fieldErrors;

    /**
     * Creates an API input-validation failure retaining field-level error explanations.
     *
     * @param fieldErrors map of invalid request field names to safe error messages
     */
    public ApiValidationException(Map<String, String> fieldErrors) {
        // Set a generic summary message while preserving detailed per-field errors.
        super("The request contains invalid fields.");
        // Copy defensively into an unmodifiable map while keeping original field insertion order.
        this.fieldErrors = Map.copyOf(new LinkedHashMap<>(fieldErrors));
    }

    /**
     * Returns an immutable map of submitted field errors for JSON error serialization.
     *
     * @return unmodifiable map of field names to validation messages
     */
    public Map<String, String> fieldErrors() {
        return fieldErrors;
    }
}
