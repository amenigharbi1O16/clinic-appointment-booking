package tn.clinic.service.exception;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Raised under the doctor pessimistic lock when another active {@code BOOKED} {@code Appointment}
 * already overlaps the requested booking or reschedule interval.
 *
 * <p><b>Collaborators:</b> Thrown by {@code AppointmentService} ({@code book} and
 * {@code rescheduleForReception}); mapped to HTTP 409 Conflict ({@code SC_CONFLICT} /
 * {@code "CONFLICT"}) by {@code WebErrors} and {@code ApiExceptionMapper}.</p>
 */
public class OverlapException extends BusinessException {
    /** Creates a concurrent double-booking conflict exception with a user-safe prompt. */
    public OverlapException() { super("This appointment time was just taken. Please choose another slot."); }
}
