package tn.clinic.domain;

import tn.clinic.model.AppointmentStatus;

import java.time.LocalDateTime;

/** Chronological staff schedule entry representing a booked visit, open slot, or between-period break. */
public record DailyTimelineItem(
        String kind,
        Long doctorId,
        Long appointmentId,
        LocalDateTime startTime,
        LocalDateTime endTime,
        long durationMinutes,
        String patientName,
        String patientPhone,
        String patientEmail,
        AppointmentStatus status,
        boolean receptionActionRequired,
        String label) {
    public String getKind() { return kind; }
    public Long getDoctorId() { return doctorId; }
    public Long getAppointmentId() { return appointmentId; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public long getDurationMinutes() { return durationMinutes; }
    public String getPatientName() { return patientName; }
    public String getPatientPhone() { return patientPhone; }
    public String getPatientEmail() { return patientEmail; }
    public AppointmentStatus getStatus() { return status; }
    public boolean isReceptionActionRequired() { return receptionActionRequired; }
    public String getLabel() { return label; }
}
