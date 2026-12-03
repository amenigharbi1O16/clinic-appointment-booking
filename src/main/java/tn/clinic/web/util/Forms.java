package tn.clinic.web.util;

import jakarta.servlet.http.HttpServletRequest;
import tn.clinic.security.InputValidation;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Map;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Shared servlet form-parameter parsers and field-level validators that convert missing or
 * malformed request parameters into user-safe {@code Map<String, String>} error messages rather
 * than unhandled exceptions.
 *
 * Key responsibilities:
 *   - Read required text fields, positive {@link Long} identifiers, integers, ISO dates/times.
 *   - Enforce centralized {@link InputValidation} rules for phone lengths, normalized Gmail
 *     addresses ({@code fullname@gmail.com}), and staff password complexity.
 *
 * Collaborators:
 *   - Validation rules: {@link InputValidation}
 *   - Public & staff Servlets: {@code DoctorListServlet}, {@code SlotListServlet},
 *     {@code BookingServlet}, {@code AvailabilityServlet}, {@code ReceptionBookingServlet},
 *     {@code ReceptionDoctorsServlet}, {@code ReceptionRescheduleServlet}, {@code UserAdminServlet}
 */
public final class Forms {

    /** Utility class; callers use the static form-reading methods. */
    private Forms() {
    }

    /**
     * Reads a required trimmed text parameter and records a validation error under {@code name}
     * when blank.
     *
     * @param request incoming HTTP request
     * @param name    form/query parameter name (also used as error key)
     * @param label   human-readable field label for the error message
     * @param errors  mutable field-error map populated on invalid input
     * @return trimmed field value, or {@code ""} when missing/blank
     */
    public static String required(HttpServletRequest request, String name, String label,
                                  Map<String, String> errors) {
        return required(request, name, label, errors, name);
    }

    /**
     * Reads a required trimmed text parameter, storing any validation error under
     * {@code customErrorKey}.
     *
     * @param request        incoming HTTP request
     * @param name           form/query parameter name
     * @param label          human-readable field label for the error message
     * @param errors         mutable field-error map populated on invalid input
     * @param customErrorKey map key under which a validation failure is stored
     * @return trimmed field value, or {@code ""} when missing/blank
     */
    public static String required(HttpServletRequest request, String name, String label,
                                  Map<String, String> errors, String customErrorKey) {
        String value = request.getParameter(name);
        // Record controlled required-field error when null or whitespace-only.
        if (value == null || value.isBlank()) {
            errors.put(customErrorKey, label + " is required.");
            return "";
        }
        return value.trim();
    }

    /**
     * Parses a positive database identifier parameter and records a field error under {@code name}
     * on failure.
     *
     * @param request incoming HTTP request
     * @param name    form/query parameter name (also used as error key)
     * @param label   human-readable entity label
     * @param errors  mutable field-error map populated on failure
     * @return positive {@link Long}, or {@code null} when missing, non-numeric, or {@code <= 0}
     */
    public static Long positiveLong(HttpServletRequest request, String name, String label,
                                    Map<String, String> errors) {
        return positiveLong(request, name, label, errors, name);
    }

    /**
     * Parses a positive identifier parameter, storing any validation error under
     * {@code customErrorKey}.
     *
     * @param request        incoming HTTP request
     * @param name           form/query parameter name
     * @param label          human-readable entity label
     * @param errors         mutable field-error map populated on failure
     * @param customErrorKey map key under which a validation failure is stored
     * @return positive {@link Long}, or {@code null} on failure
     */
    public static Long positiveLong(HttpServletRequest request, String name, String label,
                                    Map<String, String> errors, String customErrorKey) {
        String value = request.getParameter(name);
        try {
            long parsed = Long.parseLong(value == null ? "" : value.trim());
            // Reject zero or negative database identifiers.
            if (parsed <= 0) {
                throw new NumberFormatException("not positive");
            }
            return parsed;
        } catch (NumberFormatException exception) {
            // Convert non-numeric or non-positive values into a safe field validation message.
            errors.put(customErrorKey, "Choose a valid " + label + ".");
            return null;
        }
    }

    /**
     * Parses a signed integer parameter and records a field error under {@code name} on failure.
     *
     * @param request incoming HTTP request
     * @param name    form/query parameter name
     * @param label   human-readable field label
     * @param errors  mutable field-error map populated on failure
     * @return parsed {@link Integer}, or {@code null} when malformed
     */
    public static Integer integer(HttpServletRequest request, String name, String label,
                                  Map<String, String> errors) {
        return integer(request, name, label, errors, name);
    }

    /**
     * Parses an integer parameter, storing any validation error under {@code customErrorKey}.
     *
     * @param request        incoming HTTP request
     * @param name           form/query parameter name
     * @param label          human-readable field label
     * @param errors         mutable field-error map populated on failure
     * @param customErrorKey map key under which a validation failure is stored
     * @return parsed {@link Integer}, or {@code null} when malformed
     */
    public static Integer integer(HttpServletRequest request, String name, String label,
                                  Map<String, String> errors, String customErrorKey) {
        String value = request.getParameter(name);
        try {
            return Integer.valueOf(value == null ? "" : value.trim());
        } catch (NumberFormatException exception) {
            // Record controlled field error rather than propagating NumberFormatException.
            errors.put(customErrorKey, "Enter a valid " + label + ".");
            return null;
        }
    }

    /**
     * Reads a mandatory phone number and validates it against {@link InputValidation#MAX_PHONE_LENGTH}.
     *
     * @param request incoming HTTP request
     * @param name    form parameter name
     * @param label   human-readable field label
     * @param errors  mutable field-error map populated on missing or oversized input
     * @return trimmed phone number string (empty when blank)
     */
    public static String requiredPhone(HttpServletRequest request, String name, String label,
                                       Map<String, String> errors) {
        String value = required(request, name, label, errors);
        // Enforce column/domain maximum phone length when a value is supplied.
        if (value.length() > InputValidation.MAX_PHONE_LENGTH) {
            errors.put(name, label + " must be at most " + InputValidation.MAX_PHONE_LENGTH + " characters.");
        }
        return value;
    }

    /**
     * Reads, normalizes, and validates a mandatory {@code fullname@gmail.com} email field under
     * {@code name}.
     *
     * @param request incoming HTTP request
     * @param name    form parameter name
     * @param label   human-readable field label
     * @param errors  mutable field-error map populated on missing or invalid Gmail
     * @return lowercased trimmed email address
     */
    public static String requiredGmail(HttpServletRequest request, String name, String label,
                                       Map<String, String> errors) {
        return requiredGmail(request, name, label, errors, name);
    }

    /**
     * Reads, normalizes, and validates a mandatory Gmail field, storing any validation error under
     * {@code customErrorKey}.
     *
     * @param request        incoming HTTP request
     * @param name           form parameter name
     * @param label          human-readable field label
     * @param errors         mutable field-error map populated on missing or invalid Gmail
     * @param customErrorKey map key under which validation errors are stored
     * @return lowercased trimmed email address
     */
    public static String requiredGmail(HttpServletRequest request, String name, String label,
                                       Map<String, String> errors, String customErrorKey) {
        String raw = required(request, name, label, errors, customErrorKey);
        String normalized = InputValidation.normalizeEmail(raw);
        // Only run Gmail format validation when non-empty so required() error isn't overwritten.
        if (!normalized.isEmpty() && !InputValidation.isValidGmail(normalized)) {
            errors.put(customErrorKey, InputValidation.GMAIL_MESSAGE);
        }
        return normalized;
    }

    /**
     * Validates a newly submitted staff password against {@link InputValidation#isValidPassword}
     * without trimming or altering spaces.
     *
     * @param request        incoming HTTP request
     * @param name           form parameter name
     * @param errors         mutable field-error map populated on missing or weak password
     * @param customErrorKey map key under which validation errors are stored
     * @return raw password string as submitted
     */
    public static String requiredPassword(HttpServletRequest request, String name,
                                          Map<String, String> errors, String customErrorKey) {
        String password = request.getParameter(name);
        // Reject missing/empty password without trimming meaningful whitespace characters.
        if (password == null || password.isEmpty()) {
            errors.put(customErrorKey, "Password is required.");
            return "";
        }
        // Check length (8-72) and required uppercase, digit, and special character complexity.
        if (!InputValidation.isValidPassword(password)) {
            errors.put(customErrorKey, InputValidation.PASSWORD_MESSAGE);
        }
        return password;
    }

    /**
     * Parses a required ISO-8601 local date (such as {@code 2026-05-12}) and records a field error
     * on failure.
     *
     * @param request incoming HTTP request
     * @param name    form parameter name
     * @param label   human-readable field label
     * @param errors  mutable field-error map populated on parse failure
     * @return parsed {@link LocalDate}, or {@code null} when missing or malformed
     */
    public static LocalDate localDate(HttpServletRequest request, String name, String label,
                                      Map<String, String> errors) {
        String value = request.getParameter(name);
        try {
            return LocalDate.parse(value == null ? "" : value.trim());
        } catch (DateTimeParseException exception) {
            // Convert malformed date text into a controlled field validation error.
            errors.put(name, "Choose a valid " + label + ".");
            return null;
        }
    }

    /**
     * Parses a required ISO-8601 local date-time string and records a field error on failure.
     *
     * @param request incoming HTTP request
     * @param name    form parameter name
     * @param label   human-readable field label
     * @param errors  mutable field-error map populated on parse failure
     * @return parsed {@link LocalDateTime}, or {@code null} when missing or malformed
     */
    public static LocalDateTime localDateTime(HttpServletRequest request, String name, String label,
                                              Map<String, String> errors) {
        String value = request.getParameter(name);
        try {
            return LocalDateTime.parse(value == null ? "" : value.trim());
        } catch (DateTimeParseException exception) {
            // Convert malformed timestamp text into a controlled field validation error.
            errors.put(name, "Choose a valid " + label + ".");
            return null;
        }
    }
}
