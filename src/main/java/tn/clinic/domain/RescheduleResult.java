package tn.clinic.domain;

import java.io.Serializable;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Atomic outcome returned when Reception reschedules an existing appointment:
 * identifies the superseded RESCHEDULED appointment, the newly persisted BOOKED
 * replacement appointment, and the patient-safe receipt for confirmation display.
 *
 * Collaborators:
 * - Produced by: AppointmentService.rescheduleForReception
 * - Consumed by: ReceptionRescheduleServlet (redirects to /reception/appointment?id={newAppointmentId})
 */
public record RescheduleResult(
        Long originalAppointmentId,
        Long newAppointmentId,
        BookingConfirmation confirmation) implements Serializable {
    /** Returns the identifier of the superseded appointment marked RESCHEDULED. */
    public Long getOriginalAppointmentId() { return originalAppointmentId; }
    /** Returns the identifier of the newly persisted BOOKED appointment. */
    public Long getNewAppointmentId() { return newAppointmentId; }
    /** Returns the booking confirmation receipt for the replacement appointment. */
    public BookingConfirmation getConfirmation() { return confirmation; }
}
