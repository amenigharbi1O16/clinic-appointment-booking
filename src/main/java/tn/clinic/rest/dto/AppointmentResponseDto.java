package tn.clinic.rest.dto;

import tn.clinic.domain.BookingConfirmation;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Patient-safe JSON booking receipt returned by {@code POST /api/appointments} in
 * {@code AppointmentResource}.
 *
 * <p><b>DTO Contract:</b> Projects {@link BookingConfirmation} via {@link #from(BookingConfirmation)}
 * using JavaBean accessors for JSON-B serialization ({@code code}, {@code doctorName},
 * {@code date}, {@code start}, {@code end}, {@code status}) without exposing JPA entities or
 * internal database IDs.</p>
 */
public class AppointmentResponseDto {
    private String code;
    private String doctorName;
    private String date;
    private String start;
    private String end;
    private String status;

    /** Public no-argument constructor required by JSON-B serialization/deserialization. */
    public AppointmentResponseDto() {
    }

    /**
     * Constructs a complete booking receipt DTO with all JSON response fields populated.
     *
     * @param code       high-entropy confirmation code
     * @param doctorName booked doctor's public display name
     * @param date       ISO local date string
     * @param start      ISO local start time string
     * @param end        ISO local end time string
     * @param status     booking status label
     */
    public AppointmentResponseDto(String code, String doctorName, String date,
                                  String start, String end, String status) {
        this.code = code;
        this.doctorName = doctorName;
        this.date = date;
        this.start = start;
        this.end = end;
        this.status = status;
    }

    /**
     * Maps a committed {@link BookingConfirmation} into a patient-safe JSON receipt with status {@code BOOKED}.
     *
     * @param confirmation booking confirmation returned by {@code AppointmentService.book}
     * @return populated {@link AppointmentResponseDto}
     */
    public static AppointmentResponseDto from(BookingConfirmation confirmation) {
        // Project confirmation fields into ISO date/time strings with fixed BOOKED status.
        return new AppointmentResponseDto(
                confirmation.code(), confirmation.doctorName(),
                confirmation.startTime().toLocalDate().toString(),
                confirmation.startTime().toLocalTime().toString(),
                confirmation.endTime().toLocalTime().toString(), "BOOKED");
    }

    /** Returns the high-entropy confirmation code used to reference or cancel the booking. */
    public String getCode() { return code; }
    /** Sets the booking confirmation code. */
    public void setCode(String code) { this.code = code; }
    /** Returns the booked doctor's public display name. */
    public String getDoctorName() { return doctorName; }
    /** Sets the booked doctor's display name. */
    public void setDoctorName(String doctorName) { this.doctorName = doctorName; }
    /** Returns the ISO appointment date string. */
    public String getDate() { return date; }
    /** Sets the appointment date string. */
    public void setDate(String date) { this.date = date; }
    /** Returns the ISO appointment start time string. */
    public String getStart() { return start; }
    /** Sets the appointment start time string. */
    public void setStart(String start) { this.start = start; }
    /** Returns the ISO appointment end time string. */
    public String getEnd() { return end; }
    /** Sets the appointment end time string. */
    public void setEnd(String end) { this.end = end; }
    /** Returns the resulting appointment status string (for example {@code BOOKED}). */
    public String getStatus() { return status; }
    /** Sets the appointment status string. */
    public void setStatus(String status) { this.status = status; }
}
