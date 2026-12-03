package tn.clinic.domain;

import java.time.LocalDateTime;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Represents a dynamically computed, currently bookable future consultation
 * interval derived from a doctor's declared availability minus past times
 * and overlapping active bookings.
 *
 * Collaborators:
 * - Produced by: SlotService.findOpenSlots
 * - Consumed by: SlotDto.from (DoctorResource.getSlots), SlotListServlet (slots.jsp),
 *                BookingServlet, ReceptionBookingServlet (reception/book.jsp),
 *                ReceptionRescheduleServlet (reception/reschedule.jsp),
 *                ScheduleServlet (doctor/schedule.jsp), DoctorDashboardServlet,
 *                ReceptionDoctorsServlet
 */
public record AvailableSlot(
        Long doctorId,
        String doctorName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        int consultationMinutes) {
    /** Returns the doctor profile identifier owning this slot. */
    public Long getDoctorId() { return doctorId; }
    /** Returns the doctor's public display name. */
    public String getDoctorName() { return doctorName; }
    /** Returns this slot's inclusive local start boundary. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns this slot's exclusive local end boundary. */
    public LocalDateTime getEndTime() { return endTime; }
    /** Returns the doctor's configured consultation duration in minutes. */
    public int getConsultationMinutes() { return consultationMinutes; }
}
