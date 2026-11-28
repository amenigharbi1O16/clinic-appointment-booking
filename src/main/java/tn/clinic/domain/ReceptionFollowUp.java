package tn.clinic.domain;

import java.time.LocalDateTime;

/** Reception-only follow-up row for appointments in RECEPTION_ACTION_REQUIRED awaiting cancel or reschedule. */
public record ReceptionFollowUp(
        Long appointmentId,
        String code,
        Long doctorId,
        String doctorName,
        String specialty,
        String patientName,
        String patientPhone,
        String patientEmail,
        LocalDateTime startTime,
        LocalDateTime endTime,
        boolean doctorActive) {
    public Long getAppointmentId() { return appointmentId; }
    public String getCode() { return code; }
    public Long getDoctorId() { return doctorId; }
    public String getDoctorName() { return doctorName; }
    public String getSpecialty() { return specialty; }
    public String getPatientName() { return patientName; }
    public String getPatientPhone() { return patientPhone; }
    public String getPatientEmail() { return patientEmail; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public boolean isDoctorActive() { return doctorActive; }
}
