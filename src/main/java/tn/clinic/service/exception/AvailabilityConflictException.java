package tn.clinic.service.exception;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Raised when adding or updating a doctor {@code AvailabilitySlot} overlaps another declared
 * working period for the same doctor.
 *
 * <p><b>Collaborators:</b> Thrown by {@code AvailabilityService}; translated to HTTP 409 Conflict
 * ({@code SC_CONFLICT} / {@code "CONFLICT"}) by {@code WebErrors} and {@code ApiExceptionMapper}.</p>
 */
public class AvailabilityConflictException extends BusinessException {
    /** Creates an availability overlap conflict exception with a user-safe message. */
    public AvailabilityConflictException() { super("This availability period overlaps another period."); }
}
