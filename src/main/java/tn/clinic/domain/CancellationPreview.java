package tn.clinic.domain;

import tn.clinic.model.AppointmentStatus;

import java.time.LocalDateTime;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Public-safe appointment status and cancellation preview looked up by
 * bearer code. Masks the patient name, omits phone and email fields,
 * reports online 1-hour cutoff eligibility, and exposes any replacement
 * visit summary if Reception already rescheduled the appointment.
 *
 * Collaborators:
 * - Produced by: AppointmentService.lookupForCancellation
 * - Consumed by: CancelServlet (cancel.jsp)
 */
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
    /** Returns the looked-up appointment bearer code. */
    public String getCode() { return code; }
    /** Returns the assigned doctor's display name. */
    public String getDoctorName() { return doctorName; }
    /** Returns the doctor's medical specialty label. */
    public String getSpecialty() { return specialty; }
    /** Returns the appointment's inclusive local start timestamp. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns the appointment's exclusive local end timestamp. */
    public LocalDateTime getEndTime() { return endTime; }
    /** Returns the privacy-masked patient name. */
    public String getMaskedPatientName() { return maskedPatientName; }
    /** Returns the current persisted appointment status. */
    public AppointmentStatus getStatus() { return status; }
    /** Reports whether self-service online cancellation is currently permitted. */
    public boolean isCancellable() { return cancellable; }
    /** Returns the human-readable cutoff or status explanation message. */
    public String getCutoffMessage() { return cutoffMessage; }
    /** Returns the replacement appointment summary when rescheduled, or null otherwise. */
    public String getRescheduledSummary() { return rescheduledSummary; }
}
