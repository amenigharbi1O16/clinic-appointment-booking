package tn.clinic.rest.dto;

import tn.clinic.domain.AvailableSlot;

/** Public, JSON-safe representation of an open interval; JavaBean accessors serve JSON-B. */
public class SlotDto {
    private Long doctorId;
    private String doctorName;
    private String start;
    private String end;
    private int consultationDurationMinutes;
    private boolean available;

    public SlotDto() {
    }

    public SlotDto(Long doctorId, String doctorName, String start, String end,
                   int consultationDurationMinutes, boolean available) {
        this.doctorId = doctorId;
        this.doctorName = doctorName;
        this.start = start;
        this.end = end;
        this.consultationDurationMinutes = consultationDurationMinutes;
        this.available = available;
    }

    /** Copies a calculated open interval into the public JSON slot shape. */
    public static SlotDto from(AvailableSlot slot) {
        return new SlotDto(slot.doctorId(), slot.doctorName(), slot.startTime().toString(),
                slot.endTime().toString(), slot.consultationMinutes(), true);
    }

    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }
    public String getDoctorName() { return doctorName; }
    public void setDoctorName(String doctorName) { this.doctorName = doctorName; }
    public String getStart() { return start; }
    public void setStart(String start) { this.start = start; }
    public String getEnd() { return end; }
    public void setEnd(String end) { this.end = end; }
    public int getConsultationDurationMinutes() { return consultationDurationMinutes; }
    public void setConsultationDurationMinutes(int consultationDurationMinutes) {
        this.consultationDurationMinutes = consultationDurationMinutes;
    }
    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }
}
