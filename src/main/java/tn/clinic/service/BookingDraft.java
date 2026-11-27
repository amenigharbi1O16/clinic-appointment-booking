package tn.clinic.service;

import jakarta.enterprise.context.SessionScoped;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Temporary, per-browser-session state for the multi-page booking form.
 * It is not a JPA entity and is cleared after success or when a new booking starts.
 */
@SessionScoped
public class BookingDraft implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long doctorId;
    private LocalDate date;
    private LocalDateTime startTime;
    private String patientName;
    private String patientPhone;
    private String patientEmail;

    /** Starts a new draft with the selected doctor, date, and available start time. */
    public void selectSlot(Long doctorId, LocalDate date, LocalDateTime startTime) {
        this.doctorId = doctorId;
        this.date = date;
        this.startTime = startTime;
        this.patientName = null;
        this.patientPhone = null;
        this.patientEmail = null;
    }

    /** Replaces the patient contact fields after a failed form submission. */
    public void setPatientDetails(String patientName, String patientPhone, String patientEmail) {
        this.patientName = patientName;
        this.patientPhone = patientPhone;
        this.patientEmail = patientEmail;
    }

    /** Clears the session draft so stale personal data is not reused on the next booking. */
    public void clear() {
        doctorId = null;
        date = null;
        startTime = null;
        patientName = null;
        patientPhone = null;
        patientEmail = null;
    }

    /** Returns the selected doctor identifier. */
    public Long getDoctorId() { return doctorId; }
    /** Returns the date selected for this draft. */
    public LocalDate getDate() { return date; }
    /** Returns the selected start time. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns the patient's entered name. */
    public String getPatientName() { return patientName; }
    /** Returns the patient's entered phone number. */
    public String getPatientPhone() { return patientPhone; }
    /** Returns the patient's entered email address. */
    public String getPatientEmail() { return patientEmail; }
}
