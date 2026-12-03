package tn.clinic.service;

import jakarta.enterprise.context.SessionScoped;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Holds temporary, per-browser-session multi-step booking state (selected doctor, date, slot
 * start time, and patient form entries) across validation redirects before an appointment is
 * persisted. It is not a JPA entity and is cleared immediately after successful booking or when
 * starting a new slot selection.
 *
 * Lifecycle:
 *   {@code @SessionScoped} ({@link Serializable}) CDI bean scoped to the HTTP session; does not
 *   participate in JTA transactions or database persistence.
 *
 * Collaborators:
 *   - Servlets: {@link tn.clinic.web.servlet.BookingServlet},
 *     {@link tn.clinic.web.servlet.ReceptionBookingServlet} (forwarded as {@code draft} to JSPs)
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

    /**
     * Starts a fresh booking draft for the chosen doctor, date, and slot start time,
     * clearing any previously entered patient contact details.
     *
     * @param doctorId selected doctor primary key
     * @param date selected consultation date
     * @param startTime selected slot start timestamp
     */
    public void selectSlot(Long doctorId, LocalDate date, LocalDateTime startTime) {
        // Store selected slot coordinates for the multi-step booking flow
        this.doctorId = doctorId;
        this.date = date;
        this.startTime = startTime;
        // Reset stale patient inputs when switching to a newly selected slot
        this.patientName = null;
        this.patientPhone = null;
        this.patientEmail = null;
    }

    /**
     * Preserves submitted patient contact fields across POST-redirect validation errors so the
     * user does not have to re-type valid entries.
     *
     * @param patientName patient full name input
     * @param patientPhone patient phone input
     * @param patientEmail patient email input
     */
    public void setPatientDetails(String patientName, String patientPhone, String patientEmail) {
        // Retain current patient form inputs in session draft
        this.patientName = patientName;
        this.patientPhone = patientPhone;
        this.patientEmail = patientEmail;
    }

    /**
     * Clears all draft slot and patient fields after booking completion or when resetting the flow
     * so personal data is never reused on subsequent bookings.
     */
    public void clear() {
        // Null out slot selection coordinates
        doctorId = null;
        date = null;
        startTime = null;
        // Null out patient PII fields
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
