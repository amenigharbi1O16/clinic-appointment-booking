package tn.clinic.domain;

import tn.clinic.model.AppointmentStatus;

import java.time.LocalDateTime;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Staff-only appointment projection detached from lazy JPA entities for
 * doctor schedules, filtered appointment tables, and dashboard next-visit cards.
 * Exposes patient contact details and conflict flags while omitting the
 * patient cancellation bearer code.
 *
 * Collaborators:
 * - Produced by: AppointmentService (scheduleFor, doctorAppointments,
 *                receptionAppointments, doctorDashboard via DoctorDashboardStats)
 * - Consumed by: ScheduleItemDto.from (DoctorResource.getSchedule),
 *                DoctorDashboardServlet (doctor/dashboard.jsp),
 *                DoctorAppointmentsServlet (doctor/appointments.jsp),
 *                ScheduleServlet (doctor/schedule.jsp),
 *                ReceptionHomeServlet (reception/home.jsp),
 *                ReceptionAppointmentsServlet (reception/appointments.jsp),
 *                ReceptionDoctorsServlet
 */
public record ScheduleEntry(
        Long appointmentId,
        Long doctorId,
        String doctorName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String patientName,
        String patientPhone,
        String patientEmail,
        AppointmentStatus status,
        boolean receptionActionRequired) {
    /** Returns the persisted appointment identifier. */
    public Long getAppointmentId() { return appointmentId; }
    /** Returns the owning doctor profile identifier. */
    public Long getDoctorId() { return doctorId; }
    /** Returns the assigned doctor's display name. */
    public String getDoctorName() { return doctorName; }
    /** Returns the appointment's inclusive local start timestamp. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns the appointment's exclusive local end timestamp. */
    public LocalDateTime getEndTime() { return endTime; }
    /** Returns the patient's display name. */
    public String getPatientName() { return patientName; }
    /** Returns the patient's phone number when supplied. */
    public String getPatientPhone() { return patientPhone; }
    /** Returns the patient's email address when supplied. */
    public String getPatientEmail() { return patientEmail; }
    /** Returns the persisted appointment status. */
    public AppointmentStatus getStatus() { return status; }
    /** Reports whether Reception must review or resolve this appointment. */
    public boolean isReceptionActionRequired() { return receptionActionRequired; }
}
