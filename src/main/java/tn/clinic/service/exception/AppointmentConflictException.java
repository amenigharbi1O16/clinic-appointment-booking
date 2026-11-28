package tn.clinic.service.exception;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Raised when a requested state transition conflicts with the current
 * persisted lifecycle state of an Appointment (for example attempting
 * to reschedule or cancel an already-rescheduled booking).
 * Maps to HTTP 409 CONFLICT in WebErrors and ApiExceptionMapper.
 */
public class AppointmentConflictException extends BusinessException {

    public AppointmentConflictException(String message) {
        super(message);
    }
}
