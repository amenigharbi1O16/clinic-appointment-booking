package tn.clinic.domain;

import java.time.LocalDateTime;
import java.io.Serializable;

/** Safe confirmation data returned to the web layer after an appointment is committed. */
public record BookingConfirmation(
        String code,
        String doctorName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String patientName) implements Serializable {
    /** Exposes the one-time confirmation code to the booking result JSP. */
    public String getCode() { return code; }
    /** Returns the doctor name captured before the booking transaction ended. */
    public String getDoctorName() { return doctorName; }
    /** Returns the booked local start time. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns the booked local end time. */
    public LocalDateTime getEndTime() { return endTime; }
    /** Returns the patient name shown on the receipt. */
    public String getPatientName() { return patientName; }
}
