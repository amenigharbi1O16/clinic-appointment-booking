package tn.clinic.service.exception;

import jakarta.ejb.ApplicationException;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Abstract {@code @ApplicationException(rollback = true)} base class for expected domain and
 * authorization failures whose messages are safe to surface directly to users and API clients.
 *
 * <p><b>Collaborators:</b> Extended by all service exception subtypes in
 * {@code tn.clinic.service.exception}; unwrapped across EJB/transaction wrappers by
 * {@code WebErrors} and {@code ApiExceptionMapper} (defaulting unspecialized subtypes to HTTP 400).</p>
 */
@ApplicationException(rollback = true)
public abstract class BusinessException extends RuntimeException {

    /**
     * Creates a transaction-rolling-back business failure with a user-safe explanation.
     *
     * @param message safe message suitable for UI flash errors and JSON error envelopes
     */
    protected BusinessException(String message) {
        // Pass the user-displayable message to RuntimeException without wrapping raw stack details.
        super(message);
    }
}
