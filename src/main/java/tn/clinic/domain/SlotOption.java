package tn.clinic.domain;

import java.time.LocalDateTime;

/** One slot inside a doctor's declared availability period, marked open or disabled (booked/past). */
public record SlotOption(
        Long doctorId,
        String doctorName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        int consultationMinutes,
        boolean available,
        String statusLabel) {
    public Long getDoctorId() { return doctorId; }
    public String getDoctorName() { return doctorName; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public int getConsultationMinutes() { return consultationMinutes; }
    public boolean isAvailable() { return available; }
    public String getStatusLabel() { return statusLabel; }
}
