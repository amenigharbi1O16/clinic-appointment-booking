package tn.clinic.rest.dto;

import tn.clinic.domain.ScheduleEntry;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Staff-only JSON schedule row returned by {@code GET /api/doctors/{id}/schedule} in
 * {@code DoctorResource}.
 *
 * <p><b>DTO Contract:</b> Projects authorized {@link ScheduleEntry} records returned by
 * {@code AppointmentService.scheduleFor} into JSON-B properties including patient contact fields,
 * appointment status, and {@code receptionActionRequired}. Access is gated by {@code RestSecurityFilter}
 * and {@code AppointmentService} role/ownership checks.</p>
 */
public class ScheduleItemDto {
    private Long appointmentId;
    private Long doctorId;
    private String doctorName;
    private String start;
    private String end;
    private String patientName;
    private String patientPhone;
    private String patientEmail;
    private String status;
    private boolean receptionActionRequired;

    /** Public no-argument constructor required by JSON-B. */
    public ScheduleItemDto() {
    }

    /**
     * Converts an authorized {@link ScheduleEntry} into a staff-facing {@link ScheduleItemDto}.
     *
     * @param entry detached schedule entry from {@code AppointmentService.scheduleFor}
     * @return populated {@link ScheduleItemDto}
     */
    public static ScheduleItemDto from(ScheduleEntry entry) {
        // Copy scalar appointment, patient, status, and follow-up flag fields into the JSON projection.
        ScheduleItemDto dto = new ScheduleItemDto();
        dto.appointmentId = entry.appointmentId();
        dto.doctorId = entry.doctorId();
        dto.doctorName = entry.doctorName();
        dto.start = entry.startTime().toString();
        dto.end = entry.endTime().toString();
        dto.patientName = entry.patientName();
        dto.patientPhone = entry.patientPhone();
        dto.patientEmail = entry.patientEmail();
        dto.status = entry.status().name();
        dto.receptionActionRequired = entry.receptionActionRequired();
        return dto;
    }

    /** Returns the appointment primary key identifier. */
    public Long getAppointmentId() { return appointmentId; }
    /** Sets the appointment primary key identifier. */
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    /** Returns the owning doctor profile identifier. */
    public Long getDoctorId() { return doctorId; }
    /** Sets the owning doctor profile identifier. */
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }
    /** Returns the doctor's display name. */
    public String getDoctorName() { return doctorName; }
    /** Sets the doctor's display name. */
    public void setDoctorName(String doctorName) { this.doctorName = doctorName; }
    /** Returns the ISO local start timestamp string. */
    public String getStart() { return start; }
    /** Sets the ISO local start timestamp string. */
    public void setStart(String start) { this.start = start; }
    /** Returns the ISO local end timestamp string. */
    public String getEnd() { return end; }
    /** Sets the ISO local end timestamp string. */
    public void setEnd(String end) { this.end = end; }
    /** Returns the patient's full name. */
    public String getPatientName() { return patientName; }
    /** Sets the patient's full name. */
    public void setPatientName(String patientName) { this.patientName = patientName; }
    /** Returns the patient's phone number. */
    public String getPatientPhone() { return patientPhone; }
    /** Sets the patient's phone number. */
    public void setPatientPhone(String patientPhone) { this.patientPhone = patientPhone; }
    /** Returns the patient's email address. */
    public String getPatientEmail() { return patientEmail; }
    /** Sets the patient's email address. */
    public void setPatientEmail(String patientEmail) { this.patientEmail = patientEmail; }
    /** Returns the appointment status enum name. */
    public String getStatus() { return status; }
    /** Sets the appointment status string. */
    public void setStatus(String status) { this.status = status; }
    /** Returns {@code true} when Reception action is required for this appointment. */
    public boolean isReceptionActionRequired() { return receptionActionRequired; }
    /** Sets whether Reception action is required for this appointment. */
    public void setReceptionActionRequired(boolean receptionActionRequired) {
        this.receptionActionRequired = receptionActionRequired;
    }
}
