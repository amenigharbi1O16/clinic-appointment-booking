package tn.clinic.rest.dto;

import tn.clinic.domain.AppointmentRequest;
import tn.clinic.security.InputValidation;
import tn.clinic.service.exception.ApiValidationException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Untrusted JSON request DTO bound by JSON-B for {@code POST /api/appointments} in
 * {@code AppointmentResource}.
 *
 * <p><b>DTO Contract &amp; Validation:</b> Collects all field-level format, length, and
 * Gmail-only rules using {@link InputValidation} and converts valid inputs into an immutable
 * {@link AppointmentRequest} domain record. Any violations raise {@link ApiValidationException},
 * which {@code ApiExceptionMapper} translates to HTTP 400 with per-field {@code fieldErrors}.</p>
 */
public class AppointmentRequestDto {

    private Long doctorId;
    private String date;
    private String start;
    private String patientName;
    private String patientPhone;
    private String patientEmail;

    /** Public no-argument constructor required by JSON-B deserialization. */
    public AppointmentRequestDto() {
    }

    /**
     * Validates all untrusted JSON booking fields and constructs the domain {@link AppointmentRequest}.
     * Accumulates every field violation before throwing so clients receive all errors in one response.
     *
     * @return validated and trimmed {@link AppointmentRequest} ready for {@code AppointmentService}
     * @throws ApiValidationException when any field fails format, presence, or length checks
     */
    public AppointmentRequest toDomain() {
        // Collect per-field validation messages in deterministic insertion order.
        Map<String, String> errors = new LinkedHashMap<>();
        // Validate that doctorId is present and positive.
        if (doctorId == null || doctorId <= 0) {
            // Record invalid doctorId fieldError.
            errors.put("doctorId", "Choose a valid doctor.");
        }

        // Parse booking date strictly matching ISO YYYY-MM-DD.
        LocalDate parsedDate = null;
        try {
            // Enforce exact 4-2-2 digit pattern before LocalDate parsing.
            if (date == null || !date.matches("\\d{4}-\\d{2}-\\d{2}")) {
                throw new DateTimeParseException("Expected YYYY-MM-DD", date == null ? "" : date, 0);
            }
            parsedDate = LocalDate.parse(date);
        } catch (DateTimeParseException exception) {
            // Record invalid or non-calendar date fieldError.
            errors.put("date", "Use the ISO date format YYYY-MM-DD.");
        }

        // Parse booking start time strictly matching 24-hour HH:mm.
        LocalTime parsedStart = null;
        try {
            // Enforce exact HH:mm format before LocalTime parsing.
            if (start == null || !start.matches("\\d{2}:\\d{2}")) {
                throw new DateTimeParseException("Expected HH:mm", start == null ? "" : start, 0);
            }
            parsedStart = LocalTime.parse(start);
        } catch (DateTimeParseException exception) {
            // Record malformed start time fieldError.
            errors.put("start", "Use the local time format HH:mm.");
        }

        // Validate patient name presence and max 120-character trimmed length.
        if (patientName == null || patientName.isBlank()) {
            // Record missing patientName fieldError.
            errors.put("patientName", "Patient name is required.");
        } else if (patientName.trim().length() > 120) {
            // Record oversized patientName fieldError.
            errors.put("patientName", "Patient name must be at most 120 characters.");
        }
        // Validate patient phone presence and length against InputValidation.MAX_PHONE_LENGTH.
        if (patientPhone == null || patientPhone.isBlank()) {
            // Record missing patientPhone fieldError.
            errors.put("patientPhone", "Patient phone number is required.");
        } else if (patientPhone.trim().length() > InputValidation.MAX_PHONE_LENGTH) {
            // Record oversized patientPhone fieldError.
            errors.put("patientPhone", "Phone number must be at most 40 characters.");
        }
        // Normalize email via InputValidation and enforce the strict Gmail-only rule.
        String normalizedEmail = InputValidation.normalizeEmail(patientEmail);
        // Check normalized email presence and Gmail format.
        if (normalizedEmail.isEmpty()) {
            // Record missing patientEmail fieldError.
            errors.put("patientEmail", "Patient email is required.");
        } else if (!InputValidation.isValidGmail(normalizedEmail)) {
            // Record non-Gmail or oversized patientEmail fieldError.
            errors.put("patientEmail", InputValidation.GMAIL_MESSAGE);
        }
        // Throw ApiValidationException so ApiExceptionMapper returns 400 with fieldErrors.
        if (!errors.isEmpty()) {
            throw new ApiValidationException(errors);
        }

        // Combine validated date/time and trimmed inputs into the domain command.
        return new AppointmentRequest(doctorId, LocalDateTime.of(parsedDate, parsedStart),
                patientName.trim(), patientPhone.trim(), normalizedEmail);
    }

    /** Returns the requested doctor ID from the JSON payload. */
    public Long getDoctorId() { return doctorId; }
    /** Sets the requested doctor ID from JSON-B binding. */
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }
    /** Returns the requested clinic-local date string ({@code YYYY-MM-DD}). */
    public String getDate() { return date; }
    /** Sets the requested clinic-local date string from JSON-B binding. */
    public void setDate(String date) { this.date = date; }
    /** Returns the requested local start time string ({@code HH:mm}). */
    public String getStart() { return start; }
    /** Sets the requested local start time string from JSON-B binding. */
    public void setStart(String start) { this.start = start; }
    /** Returns the patient's full name submitted in JSON. */
    public String getPatientName() { return patientName; }
    /** Sets the patient's full name from JSON-B binding. */
    public void setPatientName(String patientName) { this.patientName = patientName; }
    /** Returns the patient's phone number submitted in JSON. */
    public String getPatientPhone() { return patientPhone; }
    /** Sets the patient's phone number from JSON-B binding. */
    public void setPatientPhone(String patientPhone) { this.patientPhone = patientPhone; }
    /** Returns the patient's email address submitted in JSON. */
    public String getPatientEmail() { return patientEmail; }
    /** Sets the patient's email address from JSON-B binding. */
    public void setPatientEmail(String patientEmail) { this.patientEmail = patientEmail; }
}
