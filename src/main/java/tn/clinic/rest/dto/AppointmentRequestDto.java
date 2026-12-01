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
 * Validates untrusted JSON fields and converts them to the existing service request type.
 * JavaBean accessors let JSON-B bind the request body's properties.
 */
public class AppointmentRequestDto {

    private Long doctorId;
    private String date;
    private String start;
    private String patientName;
    private String patientPhone;
    private String patientEmail;

    public AppointmentRequestDto() {
    }

    /** Validates untrusted JSON values and converts them to the service's domain request. */
    public AppointmentRequest toDomain() {
        Map<String, String> errors = new LinkedHashMap<>();
        if (doctorId == null || doctorId <= 0) {
            errors.put("doctorId", "Choose a valid doctor.");
        }

        LocalDate parsedDate = null;
        try {
            if (date == null || !date.matches("\\d{4}-\\d{2}-\\d{2}")) {
                throw new DateTimeParseException("Expected YYYY-MM-DD", date == null ? "" : date, 0);
            }
            parsedDate = LocalDate.parse(date);
        } catch (DateTimeParseException exception) {
            errors.put("date", "Use the ISO date format YYYY-MM-DD.");
        }

        LocalTime parsedStart = null;
        try {
            if (start == null || !start.matches("\\d{2}:\\d{2}")) {
                throw new DateTimeParseException("Expected HH:mm", start == null ? "" : start, 0);
            }
            parsedStart = LocalTime.parse(start);
        } catch (DateTimeParseException exception) {
            errors.put("start", "Use the local time format HH:mm.");
        }

        if (patientName == null || patientName.isBlank()) {
            errors.put("patientName", "Patient name is required.");
        } else if (patientName.trim().length() > 120) {
            errors.put("patientName", "Patient name must be at most 120 characters.");
        }
        if (patientPhone == null || patientPhone.isBlank()) {
            errors.put("patientPhone", "Patient phone number is required.");
        } else if (patientPhone.trim().length() > InputValidation.MAX_PHONE_LENGTH) {
            errors.put("patientPhone", "Phone number must be at most 40 characters.");
        }
        String normalizedEmail = InputValidation.normalizeEmail(patientEmail);
        if (normalizedEmail.isEmpty()) {
            errors.put("patientEmail", "Patient email is required.");
        } else if (!InputValidation.isValidGmail(normalizedEmail)) {
            errors.put("patientEmail", InputValidation.GMAIL_MESSAGE);
        }
        if (!errors.isEmpty()) {
            throw new ApiValidationException(errors);
        }

        return new AppointmentRequest(doctorId, LocalDateTime.of(parsedDate, parsedStart),
                patientName.trim(), patientPhone.trim(), normalizedEmail);
    }

    public Long getDoctorId() { return doctorId; }
    public void setDoctorId(Long doctorId) { this.doctorId = doctorId; }
    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }
    public String getStart() { return start; }
    public void setStart(String start) { this.start = start; }
    public String getPatientName() { return patientName; }
    public void setPatientName(String patientName) { this.patientName = patientName; }
    public String getPatientPhone() { return patientPhone; }
    public void setPatientPhone(String patientPhone) { this.patientPhone = patientPhone; }
    public String getPatientEmail() { return patientEmail; }
    public void setPatientEmail(String patientEmail) { this.patientEmail = patientEmail; }
}
