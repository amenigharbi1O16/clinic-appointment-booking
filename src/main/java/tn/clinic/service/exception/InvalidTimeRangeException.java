package tn.clinic.service.exception;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Raised when a requested date, time range, midnight-crossing interval, or request parameter
 * fails temporal or semantic validation (for example past start times or malformed schedule dates).
 *
 * <p><b>Collaborators:</b> Thrown by {@code AppointmentService}, {@code AvailabilityService}, and
 * {@code DoctorResource}; translated to HTTP 400 Bad Request ({@code SC_BAD_REQUEST} via
 * {@code BusinessException} in {@code WebErrors} and {@code "BAD_REQUEST"} in
 * {@code ApiExceptionMapper}).</p>
 */
public class InvalidTimeRangeException extends BusinessException {
    /**
     * Creates a bad-request business exception for an invalid interval or date input.
     *
     * @param message safe validation explanation shown to the caller
     */
    public InvalidTimeRangeException(String message) { super(message); }
}
