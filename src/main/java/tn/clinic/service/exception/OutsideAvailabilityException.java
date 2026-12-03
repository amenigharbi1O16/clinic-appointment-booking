package tn.clinic.service.exception;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Raised when a requested booking or reception reschedule interval is not completely aligned
 * inside an active {@code AvailabilitySlot} for the target {@code Doctor}.
 *
 * <p><b>Collaborators:</b> Thrown by {@code AppointmentService} ({@code book} and
 * {@code rescheduleForReception}); mapped to HTTP 409 Conflict ({@code SC_CONFLICT} /
 * {@code "CONFLICT"}) by {@code WebErrors} and {@code ApiExceptionMapper}.</p>
 */
public class OutsideAvailabilityException extends BusinessException {
    /** Creates a safe conflict exception for slots outside declared doctor availability. */
    public OutsideAvailabilityException() { super("The selected time is outside this doctor's availability."); }
}
