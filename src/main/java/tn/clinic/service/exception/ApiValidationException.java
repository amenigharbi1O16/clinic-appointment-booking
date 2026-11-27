package tn.clinic.service.exception;

import java.util.LinkedHashMap;
import java.util.Map;

/** Carries field-level boundary validation errors to the shared REST error mapper. */
public class ApiValidationException extends RuntimeException {
    private final Map<String, String> fieldErrors;

    /** Creates an input-validation failure while retaining the field-specific explanations. */
    public ApiValidationException(Map<String, String> fieldErrors) {
        super("The request contains invalid fields.");
        this.fieldErrors = Map.copyOf(new LinkedHashMap<>(fieldErrors));
    }

    /** Returns an immutable copy of the submitted-field errors. */
    public Map<String, String> fieldErrors() {
        return fieldErrors;
    }
}
