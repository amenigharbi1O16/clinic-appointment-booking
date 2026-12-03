package tn.clinic.domain;

import java.time.LocalDateTime;
import java.io.Serializable;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Patient-safe, session-serializable booking receipt returned once an
 * appointment is committed (either new booking or reception reschedule),
 * carrying the high-entropy cancellation code and confirmed schedule summary.
 *
 * Collaborators:
 * - Produced by: AppointmentService.book, AppointmentService.rescheduleForReception
 *                (via RescheduleResult)
 * - Consumed by: AppointmentResponseDto.from (AppointmentResource.create),
 *                BookingServlet -> BookingDoneServlet (book-done.jsp),
 *                ReceptionBookingServlet (reception/book.jsp),
 *                ReceptionRescheduleServlet
 */
public record BookingConfirmation(
        String code,
        String doctorName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String patientName) implements Serializable {
    /** Returns the unique high-entropy booking and cancellation code. */
    public String getCode() { return code; }
    /** Returns the doctor's display name captured at booking time. */
    public String getDoctorName() { return doctorName; }
    /** Returns the confirmed appointment local start time. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns the confirmed appointment local end time. */
    public LocalDateTime getEndTime() { return endTime; }
    /** Returns the patient's display name shown on the confirmation receipt. */
    public String getPatientName() { return patientName; }
}
