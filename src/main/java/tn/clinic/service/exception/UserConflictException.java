package tn.clinic.service.exception;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Raised when a staff account operation violates clinic uniqueness or safety invariants (for
 * example duplicate sign-in email or disabling the last active {@code RECEPTION} account).
 *
 * <p><b>Collaborators:</b> Thrown by {@code UserService}; translated to HTTP 409 Conflict
 * ({@code SC_CONFLICT} / {@code "CONFLICT"}) by {@code WebErrors} and {@code ApiExceptionMapper}.</p>
 */
public class UserConflictException extends BusinessException {
    /**
     * Creates a staff-account conflict failure with a user-safe explanation.
     *
     * @param message safe conflict reason surfaced in {@code UserAdminServlet} or REST errors
     */
    public UserConflictException(String message) { super(message); }
}
