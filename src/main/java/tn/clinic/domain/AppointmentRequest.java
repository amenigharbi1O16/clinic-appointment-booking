package tn.clinic.domain;

import java.time.LocalDateTime;

/** Values submitted by a patient or receptionist to request one appointment. */
public record AppointmentRequest(
        Long doctorId,
        LocalDateTime startTime,
        String patientName,
        String patientPhone,
        String patientEmail) {
}
