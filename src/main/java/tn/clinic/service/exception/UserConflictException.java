package tn.clinic.service.exception;

/** Signals that an account operation conflicts with current clinic data or invariants. */
public class UserConflictException extends BusinessException {
    /** Creates a safe account-management conflict message. */
    public UserConflictException(String message) { super(message); }
}
