package tn.clinic.service.exception;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Raised when an authenticated {@code Actor} lacks the required {@code Role} or profile
 * ownership (for example doctor cross-profile access, non-reception booking, or self-deactivation).
 *
 * <p><b>Collaborators:</b> Thrown by {@code AuthorizationService}, {@code AppointmentService},
 * {@code AvailabilityService}, and {@code UserService}; mapped to HTTP 403 Forbidden
 * ({@code SC_FORBIDDEN} / {@code "FORBIDDEN"}) by {@code WebErrors} and {@code ApiExceptionMapper}.</p>
 */
public class ForbiddenOperationException extends BusinessException {
    /** Creates an authorization failure with a generic permission-denied message. */
    public ForbiddenOperationException() { super("You are not allowed to perform this action."); }
}
