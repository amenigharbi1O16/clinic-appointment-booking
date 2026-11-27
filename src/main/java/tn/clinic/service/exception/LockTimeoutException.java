package tn.clinic.service.exception;

/** Signals that a database lock could not be acquired within the configured wait. */
public class LockTimeoutException extends BusinessException {
    /** Creates a retryable booking conflict without exposing a database stack trace. */
    public LockTimeoutException() { super("The booking is busy right now. Please retry shortly."); }
}
