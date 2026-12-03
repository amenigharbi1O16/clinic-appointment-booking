package tn.clinic.domain;

import tn.clinic.model.AppointmentStatus;

import java.time.LocalDateTime;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Detailed, staff-only projection of a single persisted appointment,
 * detached from lazy JPA relationships. Includes full patient contact
 * details, booking audit metadata, conflict follow-up state, replacement
 * appointment links, and the patient cancellation code (populated only
 * for Reception and masked as null for Doctors).
 *
 * Collaborators:
 * - Produced by: AppointmentService.getAppointmentDetail
 * - Consumed by: StaffAppointmentDetailServlet (staff/appointment-detail.jsp),
 *                ReceptionRescheduleServlet (reception/reschedule.jsp)
 */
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
    /** Returns the persisted appointment identifier. */
    public Long getAppointmentId() { return appointmentId; }
    /** Returns the assigned doctor profile identifier. */
    public Long getDoctorId() { return doctorId; }
    /** Returns the assigned doctor's full display name. */
    public String getDoctorName() { return doctorName; }
    /** Returns the doctor's clinical specialty name. */
    public String getSpecialty() { return specialty; }
    /** Returns the appointment's inclusive local start timestamp. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns the appointment's exclusive local end timestamp. */
    public LocalDateTime getEndTime() { return endTime; }
    /** Returns the patient's full display name. */
    public String getPatientName() { return patientName; }
    /** Returns the patient's phone number. */
    public String getPatientPhone() { return patientPhone; }
    /** Returns the patient's normalized email address. */
    public String getPatientEmail() { return patientEmail; }
    /** Returns the current appointment lifecycle status. */
    public AppointmentStatus getStatus() { return status; }
    /** Returns the timestamp when the booking was created. */
    public LocalDateTime getCreatedAt() { return createdAt; }
    /** Reports whether Reception must cancel or reschedule this appointment. */
    public boolean isReceptionActionRequired() { return receptionActionRequired; }
    /** Returns the receptionist's display name when staff-booked, or null for self-booking. */
    public String getBookedByName() { return bookedByName; }
    /** Returns the cancellation bearer code for Reception, or null for Doctors. */
    public String getCode() { return code; }
    /** Returns the replacement appointment identifier if rescheduled, otherwise null. */
    public Long getRescheduledToId() { return rescheduledToId; }
    /** Returns a human-readable summary of the replacement visit when rescheduled. */
    public String getRescheduledToSummary() { return rescheduledToSummary; }
}
