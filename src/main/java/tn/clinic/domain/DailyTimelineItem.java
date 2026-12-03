package tn.clinic.domain;

import tn.clinic.model.AppointmentStatus;

import java.time.LocalDateTime;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Chronological staff schedule timeline block representing one booked
 * consultation ("BOOKED"), one remaining open bookable slot ("AVAILABLE"),
 * or an unscheduled gap between availability periods ("BREAK") on a day.
 *
 * Collaborators:
 * - Produced by: AppointmentService.dailyTimeline
 * - Consumed by: DoctorDashboardServlet (doctor/dashboard.jsp),
 *                ScheduleServlet (doctor/schedule.jsp)
 */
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
    /** Returns the timeline block type ("BOOKED", "AVAILABLE", or "BREAK"). */
    public String getKind() { return kind; }
    /** Returns the doctor profile identifier. */
    public Long getDoctorId() { return doctorId; }
    /** Returns the appointment identifier for BOOKED blocks, or null otherwise. */
    public Long getAppointmentId() { return appointmentId; }
    /** Returns the block's inclusive local start timestamp. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns the block's exclusive local end timestamp. */
    public LocalDateTime getEndTime() { return endTime; }
    /** Returns the block duration in minutes. */
    public long getDurationMinutes() { return durationMinutes; }
    /** Returns the patient name for BOOKED blocks, or null otherwise. */
    public String getPatientName() { return patientName; }
    /** Returns the patient phone for BOOKED blocks, or null otherwise. */
    public String getPatientPhone() { return patientPhone; }
    /** Returns the patient email for BOOKED blocks, or null otherwise. */
    public String getPatientEmail() { return patientEmail; }
    /** Returns the appointment status for BOOKED blocks, or null otherwise. */
    public AppointmentStatus getStatus() { return status; }
    /** Reports whether a BOOKED block requires Reception conflict follow-up. */
    public boolean isReceptionActionRequired() { return receptionActionRequired; }
    /** Returns the display label describing the block. */
    public String getLabel() { return label; }
}
