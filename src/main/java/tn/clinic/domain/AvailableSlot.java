package tn.clinic.domain;

import java.time.LocalDateTime;

/** A calculated, currently available interval shown before a booking is submitted. */
public record AvailableSlot(
        Long doctorId,
        String doctorName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        int consultationMinutes) {
    /** Exposes slot values as ordinary JSP bean properties. */
    public Long getDoctorId() { return doctorId; }
    /** Returns the display name cached when the slot list was built. */
    public String getDoctorName() { return doctorName; }
    /** Returns this candidate's inclusive start boundary. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns this candidate's exclusive end boundary. */
    public LocalDateTime getEndTime() { return endTime; }
    /** Returns the doctor's configured duration. */
    public int getConsultationMinutes() { return consultationMinutes; }
}
