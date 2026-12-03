package tn.clinic.rest.dto;

import tn.clinic.domain.AvailableSlot;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Public JSON projection of an open bookable slot returned by
 * {@code GET /api/doctors/{id}/slots} in {@code DoctorResource}.
 *
 * <p><b>DTO Contract:</b> Converts {@link AvailableSlot} intervals calculated by {@code SlotService}
 * via {@link #from(AvailableSlot)} into JSON-B properties ({@code doctorId}, {@code doctorName},
 * {@code start}, {@code end}, {@code consultationDurationMinutes}, {@code available}) without
 * leaking booked patient data or JPA entities.</p>
 */
public class SlotDto {
    private Long doctorId;
    private String doctorName;
    private String start;
    private String end;
    private int consultationDurationMinutes;
    private boolean available;

    /** Public no-argument constructor required by JSON-B. */
    public SlotDto() {
    }

    /**
     * Constructs a public open-slot JSON projection with explicit interval properties.
     *
     * @param doctorId                    doctor profile identifier
     * @param doctorName                  doctor display name
     * @param start                       ISO local start timestamp string
     * @param end                         ISO local end timestamp string
     * @param consultationDurationMinutes slot duration in minutes
     * @param available                   whether the slot is open for booking
     */
    public SlotDto(Long doctorId, String doctorName, String start, String end,
                   int consultationDurationMinutes, boolean available) {
        this.doctorId = doctorId;
        this.doctorName = doctorName;
        this.start = start;
        this.end = end;
        this.consultationDurationMinutes = consultationDurationMinutes;
        this.available = available;
    }

    /**
     * Converts a calculated {@link AvailableSlot} from {@code SlotService} into a public {@link SlotDto}.
     *
     * @param slot open appointment interval returned by {@code SlotService.findOpenSlots}
     * @return populated {@link SlotDto} marked {@code available = true}
     */
    public static SlotDto from(AvailableSlot slot) {
        // Project open slot boundaries as ISO strings with available fixed to true.
        return new SlotDto(slot.doctorId(), slot.doctorName(), slot.startTime().toString(),
                slot.endTime().toString(), slot.consultationMinutes(), true);
    }

    /** Returns the doctor's public identifier. */
    public Long getDoctorId() { return doctorId; }
    /** Sets the doctor's public identifier. */
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }
    /** Returns the doctor's display name. */
    public String getDoctorName() { return doctorName; }
    /** Sets the doctor's display name. */
    public void setDoctorName(String doctorName) { this.doctorName = doctorName; }
    /** Returns the slot inclusive ISO start timestamp string. */
    public String getStart() { return start; }
    /** Sets the slot start timestamp string. */
    public void setStart(String start) { this.start = start; }
    /** Returns the slot exclusive ISO end timestamp string. */
    public String getEnd() { return end; }
    /** Sets the slot end timestamp string. */
    public void setEnd(String end) { this.end = end; }
    /** Returns the slot duration in minutes. */
    public int getConsultationDurationMinutes() { return consultationDurationMinutes; }
    /** Sets the slot duration in minutes. */
    public void setConsultationDurationMinutes(int consultationDurationMinutes) {
        this.consultationDurationMinutes = consultationDurationMinutes;
    }
    /** Returns whether this slot interval is available for booking. */
    public boolean isAvailable() { return available; }
    /** Sets whether this slot interval is available for booking. */
    public void setAvailable(boolean available) { this.available = available; }
}
