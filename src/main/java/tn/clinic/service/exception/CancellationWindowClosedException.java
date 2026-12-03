package tn.clinic.service.exception;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Raised when a patient attempts online self-cancellation within 1 hour of the appointment's
 * start time (or after it has started).
 *
 * <p><b>Collaborators:</b> Thrown by {@code AppointmentService#cancel}; translated to HTTP 409
 * Conflict ({@code SC_CONFLICT} / {@code "CONFLICT"}) by {@code WebErrors} and
 * {@code ApiExceptionMapper}.</p>
 */
public class CancellationWindowClosedException extends BusinessException {
    /** Creates a safe policy-cutoff conflict exception for late online cancellations. */
    public CancellationWindowClosedException() { super("This appointment can no longer be cancelled online."); }
}
