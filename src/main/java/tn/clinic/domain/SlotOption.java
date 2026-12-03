package tn.clinic.domain;

import java.time.LocalDateTime;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Represents one consultation-step slot on a doctor's daily slot board,
 * annotated with live availability state ("Available") or non-bookable
 * reason ("Booked" or "Past") for public and Reception slot pickers.
 *
 * Collaborators:
 * - Produced by: SlotService.findSlotBoard (via buildSlotBoard; also filtered by
 *                SlotService.findOpenSlots and counted in findDirectoryDoctors)
 * - Consumed by: SlotListServlet (slots.jsp), DoctorProfileServlet (doctor-profile.jsp),
 *                ReceptionBookingServlet (reception/book.jsp),
 *                ReceptionRescheduleServlet (reception/reschedule.jsp)
 */
public record SlotOption(
        Long doctorId,
        String doctorName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        int consultationMinutes,
        boolean available,
        String statusLabel) {
    /** Returns the owning doctor profile identifier. */
    public Long getDoctorId() { return doctorId; }
    /** Returns the doctor's display name. */
    public String getDoctorName() { return doctorName; }
    /** Returns this slot option's inclusive local start timestamp. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns this slot option's exclusive local end timestamp. */
    public LocalDateTime getEndTime() { return endTime; }
    /** Returns the doctor's consultation duration in minutes. */
    public int getConsultationMinutes() { return consultationMinutes; }
    /** Reports whether this slot is currently open for booking. */
    public boolean isAvailable() { return available; }
    /** Returns the UI status label ("Available", "Booked", or "Past"). */
    public String getStatusLabel() { return statusLabel; }
}
