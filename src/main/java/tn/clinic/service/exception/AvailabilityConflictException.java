package tn.clinic.service.exception;

/** Signals that an availability edit conflicts with another declared period. */
public class AvailabilityConflictException extends BusinessException {
    /** Creates a safe message for overlapping availability periods. */
    public AvailabilityConflictException() { super("This availability period overlaps another period."); }
}
