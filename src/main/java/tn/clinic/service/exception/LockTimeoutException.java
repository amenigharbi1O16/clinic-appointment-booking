package tn.clinic.service.exception;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Raised when acquiring a {@code PESSIMISTIC_WRITE} lock on a {@code Doctor} row exceeds the
 * configured database lock wait timeout, shielding callers from low-level JPA/SQL exceptions.
 *
 * <p><b>Collaborators:</b> Thrown by {@code AppointmentService} and {@code AvailabilityService}
 * when catching JPA lock exceptions; mapped to HTTP 409 Conflict ({@code SC_CONFLICT} /
 * {@code "CONFLICT"}) by {@code WebErrors} and {@code ApiExceptionMapper}.</p>
 */
public class LockTimeoutException extends BusinessException {
    /** Creates a retryable lock-contention conflict without exposing persistence details. */
    public LockTimeoutException() { super("The booking is busy right now. Please retry shortly."); }
}
