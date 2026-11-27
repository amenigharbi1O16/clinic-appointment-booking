package tn.clinic.service.exception;

/** Signals a protected service operation was called without a logged-in actor. */
public class AuthenticationRequiredException extends BusinessException {
    /** Creates the expected unauthenticated-operation failure. */
    public AuthenticationRequiredException() { super("Please sign in to continue."); }
}
