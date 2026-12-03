package tn.clinic.domain;

import java.time.LocalDateTime;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Immutable booking input value object carrying the target doctor,
 * chosen slot start time, and patient contact details needed to
 * reserve a single appointment.
 *
 * Collaborators:
 * - Produced by: BookingServlet, ReceptionBookingServlet,
 *                AppointmentRequestDto.toDomain (via AppointmentResource)
 * - Consumed by: AppointmentService.book
 */
public record AppointmentRequest(
        Long doctorId,
        LocalDateTime startTime,
        String patientName,
        String patientPhone,
        String patientEmail) {
}
