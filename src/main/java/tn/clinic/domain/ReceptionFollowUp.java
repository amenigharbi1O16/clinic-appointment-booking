package tn.clinic.domain;

import java.time.LocalDateTime;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Reception-only follow-up queue item representing a future appointment
 * flagged RECEPTION_ACTION_REQUIRED (after availability removal/edit or
 * doctor deactivation) awaiting Reception cancellation or rescheduling.
 *
 * Collaborators:
 * - Produced by: AppointmentService.receptionFollowUps
 * - Consumed by: ReceptionHomeServlet (reception/home.jsp)
 */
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
    /** Returns the affected appointment identifier. */
    public Long getAppointmentId() { return appointmentId; }
    /** Returns the appointment cancellation bearer code for Reception actions. */
    public String getCode() { return code; }
    /** Returns the affected doctor profile identifier. */
    public Long getDoctorId() { return doctorId; }
    /** Returns the affected doctor's display name. */
    public String getDoctorName() { return doctorName; }
    /** Returns the doctor's specialty label. */
    public String getSpecialty() { return specialty; }
    /** Returns the patient's full display name. */
    public String getPatientName() { return patientName; }
    /** Returns the patient's contact phone number. */
    public String getPatientPhone() { return patientPhone; }
    /** Returns the patient's contact email address. */
    public String getPatientEmail() { return patientEmail; }
    /** Returns the appointment's inclusive local start timestamp. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns the appointment's exclusive local end timestamp. */
    public LocalDateTime getEndTime() { return endTime; }
    /** Reports whether the originally assigned doctor account is currently active. */
    public boolean isDoctorActive() { return doctorActive; }
}
