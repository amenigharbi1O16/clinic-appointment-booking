package tn.clinic.domain;

import java.io.Serializable;

/**
 * Outcome returned when Reception reschedules an existing appointment:
 * identifies the superseded record, the new BOOKED record, and the receipt data.
 */
public record RescheduleResult(
        Long originalAppointmentId,
        Long newAppointmentId,
        BookingConfirmation confirmation) implements Serializable {
    public Long getOriginalAppointmentId() { return originalAppointmentId; }
    public Long getNewAppointmentId() { return newAppointmentId; }
    public BookingConfirmation getConfirmation() { return confirmation; }
}
