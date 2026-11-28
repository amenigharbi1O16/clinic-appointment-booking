package tn.clinic.domain;

import tn.clinic.model.AppointmentStatus;

import java.time.LocalDateTime;

/** Detailed staff-only view of one appointment; bearer cancel code is populated only for reception. */
public record AppointmentDetail(
        Long appointmentId,
        Long doctorId,
        String doctorName,
        String specialty,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String patientName,
        String patientPhone,
        String patientEmail,
        AppointmentStatus status,
        LocalDateTime createdAt,
        boolean receptionActionRequired,
        String bookedByName,
        String code,
        Long rescheduledToId,
        String rescheduledToSummary) {
    public Long getAppointmentId() { return appointmentId; }
    public Long getDoctorId() { return doctorId; }
    public String getDoctorName() { return doctorName; }
    public String getSpecialty() { return specialty; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public String getPatientName() { return patientName; }
    public String getPatientPhone() { return patientPhone; }
    public String getPatientEmail() { return patientEmail; }
    public AppointmentStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isReceptionActionRequired() { return receptionActionRequired; }
    public String getBookedByName() { return bookedByName; }
    public String getCode() { return code; }
    public Long getRescheduledToId() { return rescheduledToId; }
    public String getRescheduledToSummary() { return rescheduledToSummary; }
}
