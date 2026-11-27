package tn.clinic.service.exception;

/** Signals that another active appointment already occupies part of the interval. */
public class OverlapException extends BusinessException {
    /** Creates the conflict returned when a slot was taken before submission. */
    public OverlapException() { super("This appointment time was just taken. Please choose another slot."); }
}
