package tn.clinic.service.exception;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Raised when a cancellation or reschedule violates the persisted {@code AppointmentStatus} or
 * start-time rules (for example modifying an already-rescheduled or started appointment).
 *
 * <p><b>Collaborators:</b> Thrown by {@code AppointmentService}; translated to HTTP 409 Conflict
 * ({@code SC_CONFLICT} / {@code "CONFLICT"}) by {@code WebErrors} and {@code ApiExceptionMapper}.</p>
 */
public class AppointmentConflictException extends BusinessException {

    /**
     * Creates an appointment-lifecycle conflict exception with a user-safe message.
     *
     * @param message safe conflict description shown in web flash errors or REST JSON responses
     */
    public AppointmentConflictException(String message) {
        // Delegate user-safe conflict message storage to BusinessException.
        super(message);
    }
}
