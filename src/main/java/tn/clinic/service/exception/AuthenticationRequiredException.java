package tn.clinic.service.exception;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Raised when a protected staff operation or login/logout action lacks valid authentication.
 *
 * <p><b>Collaborators:</b> Thrown by {@code AuthorizationService} and {@code AuthResource};
 * translated to HTTP 401 Unauthorized ({@code SC_UNAUTHORIZED} / {@code "UNAUTHORIZED"}) by
 * {@code WebErrors} and {@code ApiExceptionMapper}.</p>
 */
public class AuthenticationRequiredException extends BusinessException {
    /** Creates an unauthenticated-access failure with a safe prompt to sign in. */
    public AuthenticationRequiredException() { super("Please sign in to continue."); }
}
