package tn.clinic.service.exception;

/** Signals an empty, inverted, or otherwise invalid requested interval. */
public class InvalidTimeRangeException extends BusinessException {
    /** Creates the expected validation failure for an invalid time interval. */
    public InvalidTimeRangeException(String message) { super(message); }
}
