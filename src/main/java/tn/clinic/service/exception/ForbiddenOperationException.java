package tn.clinic.service.exception;

/** Signals an authenticated actor lacks the required role or ownership. */
public class ForbiddenOperationException extends BusinessException {
    /** Creates the expected authorization failure. */
    public ForbiddenOperationException() { super("You are not allowed to perform this action."); }
}
