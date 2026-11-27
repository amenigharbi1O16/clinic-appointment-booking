package tn.clinic.service.exception;

/** Signals that a requested appointment is not fully contained in one doctor availability period. */
public class OutsideAvailabilityException extends BusinessException {
    /** Creates a safe conflict message for an interval outside declared availability. */
    public OutsideAvailabilityException() { super("The selected time is outside this doctor's availability."); }
}
