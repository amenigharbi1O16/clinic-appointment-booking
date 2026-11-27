package tn.clinic.rest.dto;

import tn.clinic.domain.ScheduleEntry;

/** Staff-only JSON projection of a schedule row; JavaBean accessors expose this DTO to JSON-B. */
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

    public ScheduleItemDto() {
    }

    /** Copies one authorized service schedule row into the JSON response shape. */
    public static ScheduleItemDto from(ScheduleEntry entry) {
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

    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }
    public String getDoctorName() { return doctorName; }
    public void setDoctorName(String doctorName) { this.doctorName = doctorName; }
    public String getStart() { return start; }
    public void setStart(String start) { this.start = start; }
    public String getEnd() { return end; }
    public void setEnd(String end) { this.end = end; }
    public String getPatientName() { return patientName; }
    public void setPatientName(String patientName) { this.patientName = patientName; }
    public String getPatientPhone() { return patientPhone; }
    public void setPatientPhone(String patientPhone) { this.patientPhone = patientPhone; }
    public String getPatientEmail() { return patientEmail; }
    public void setPatientEmail(String patientEmail) { this.patientEmail = patientEmail; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isReceptionActionRequired() { return receptionActionRequired; }
    public void setReceptionActionRequired(boolean receptionActionRequired) {
        this.receptionActionRequired = receptionActionRequired;
    }
}
