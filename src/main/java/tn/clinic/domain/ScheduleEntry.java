package tn.clinic.domain;

import tn.clinic.model.AppointmentStatus;

import java.time.LocalDateTime;

/** Staff-only appointment data detached from lazy JPA relationships for a JSP. */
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
    /** Exposes schedule values as ordinary JSP bean properties. */
    public Long getAppointmentId() { return appointmentId; }
    /** Returns the owning doctor profile ID. */
    public Long getDoctorId() { return doctorId; }
    /** Returns the doctor's display name. */
    public String getDoctorName() { return doctorName; }
    /** Returns the appointment start. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns the appointment end. */
    public LocalDateTime getEndTime() { return endTime; }
    /** Returns the patient's display name. */
    public String getPatientName() { return patientName; }
    /** Returns the patient's phone when supplied. */
    public String getPatientPhone() { return patientPhone; }
    /** Returns the patient's email when supplied. */
    public String getPatientEmail() { return patientEmail; }
    /** Returns the persisted appointment status. */
    public AppointmentStatus getStatus() { return status; }
    /** Reports whether reception must review the appointment. */
    public boolean isReceptionActionRequired() { return receptionActionRequired; }
}
