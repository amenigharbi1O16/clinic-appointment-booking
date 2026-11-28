package tn.clinic.domain;

import tn.clinic.model.AppointmentStatus;

import java.time.LocalDateTime;

/** Safe public preview for cancellation/status lookup; hides phone, email, and full surname. */
public record CancellationPreview(
        String code,
        String doctorName,
        String specialty,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String maskedPatientName,
        AppointmentStatus status,
        boolean cancellable,
        String cutoffMessage,
        String rescheduledSummary) {
    public String getCode() { return code; }
    public String getDoctorName() { return doctorName; }
    public String getSpecialty() { return specialty; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public String getMaskedPatientName() { return maskedPatientName; }
    public AppointmentStatus getStatus() { return status; }
    public boolean isCancellable() { return cancellable; }
    public String getCutoffMessage() { return cutoffMessage; }
    public String getRescheduledSummary() { return rescheduledSummary; }
}
