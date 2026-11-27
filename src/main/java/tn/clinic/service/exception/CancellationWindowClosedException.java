package tn.clinic.service.exception;

/** Signals that the appointment is too close to its start or has already started. */
public class CancellationWindowClosedException extends BusinessException {
    /** Creates the expected cancellation-policy failure. */
    public CancellationWindowClosedException() { super("This appointment can no longer be cancelled online."); }
}
