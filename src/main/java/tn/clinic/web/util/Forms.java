package tn.clinic.web.util;

import jakarta.servlet.http.HttpServletRequest;
import tn.clinic.security.InputValidation;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Map;

/** Shared, small form parsers that turn malformed parameters into field-level messages. */
public final class Forms {

    /** Utility class; callers use the static form-reading methods. */
    private Forms() {
    }

    /** Reads a required trimmed text field and records a safe message when it is blank. */
    public static String required(HttpServletRequest request, String name, String label,
                                  Map<String, String> errors) {
        return required(request, name, label, errors, name);
    }

    /** Reads a required trimmed text field, storing any validation error under customErrorKey. */
    public static String required(HttpServletRequest request, String name, String label,
                                  Map<String, String> errors, String customErrorKey) {
        String value = request.getParameter(name);
        if (value == null || value.isBlank()) {
            errors.put(customErrorKey, label + " is required.");
            return "";
        }
        return value.trim();
    }

    /** Parses a positive database identifier and records a field error instead of throwing. */
    public static Long positiveLong(HttpServletRequest request, String name, String label,
                                    Map<String, String> errors) {
        return positiveLong(request, name, label, errors, name);
    }

    /** Parses a positive identifier, storing any validation error under customErrorKey. */
    public static Long positiveLong(HttpServletRequest request, String name, String label,
                                    Map<String, String> errors, String customErrorKey) {
        String value = request.getParameter(name);
        try {
            long parsed = Long.parseLong(value == null ? "" : value.trim());
            if (parsed <= 0) {
                throw new NumberFormatException("not positive");
            }
            return parsed;
        } catch (NumberFormatException exception) {
            errors.put(customErrorKey, "Choose a valid " + label + ".");
            return null;
        }
    }

    /** Parses a nonnegative or positive integer with a controlled field message. */
    public static Integer integer(HttpServletRequest request, String name, String label,
                                  Map<String, String> errors) {
        return integer(request, name, label, errors, name);
    }

    /** Parses an integer, storing any validation error under customErrorKey. */
    public static Integer integer(HttpServletRequest request, String name, String label,
                                  Map<String, String> errors, String customErrorKey) {
        String value = request.getParameter(name);
        try {
            return Integer.valueOf(value == null ? "" : value.trim());
        } catch (NumberFormatException exception) {
            errors.put(customErrorKey, "Enter a valid " + label + ".");
            return null;
        }
    }

    /** Reads a mandatory phone number and validates its maximum length. */
    public static String requiredPhone(HttpServletRequest request, String name, String label,
                                       Map<String, String> errors) {
        String value = required(request, name, label, errors);
        if (value.length() > InputValidation.MAX_PHONE_LENGTH) {
            errors.put(name, label + " must be at most " + InputValidation.MAX_PHONE_LENGTH + " characters.");
        }
        return value;
    }

    /** Reads, normalizes, and validates a mandatory {@code fullname@gmail.com} email field. */
    public static String requiredGmail(HttpServletRequest request, String name, String label,
                                       Map<String, String> errors) {
        return requiredGmail(request, name, label, errors, name);
    }

    /** Reads, normalizes, and validates a mandatory Gmail field under a custom error key. */
    public static String requiredGmail(HttpServletRequest request, String name, String label,
                                       Map<String, String> errors, String customErrorKey) {
        String raw = required(request, name, label, errors, customErrorKey);
        String normalized = InputValidation.normalizeEmail(raw);
        if (!normalized.isEmpty() && !InputValidation.isValidGmail(normalized)) {
            errors.put(customErrorKey, InputValidation.GMAIL_MESSAGE);
        }
        return normalized;
    }

    /** Validates a newly submitted staff password against complexity rules without altering spaces. */
    public static String requiredPassword(HttpServletRequest request, String name,
                                          Map<String, String> errors, String customErrorKey) {
        String password = request.getParameter(name);
        if (password == null || password.isEmpty()) {
            errors.put(customErrorKey, "Password is required.");
            return "";
        }
        if (!InputValidation.isValidPassword(password)) {
            errors.put(customErrorKey, InputValidation.PASSWORD_MESSAGE);
        }
        return password;
    }

    /** Parses an ISO local date such as 2026-05-12 and records a field error on failure. */
    public static LocalDate localDate(HttpServletRequest request, String name, String label,
                                      Map<String, String> errors) {
        String value = request.getParameter(name);
        try {
            return LocalDate.parse(value == null ? "" : value.trim());
        } catch (DateTimeParseException exception) {
            errors.put(name, "Choose a valid " + label + ".");
            return null;
        }
    }

    /** Parses ISO local date-time text and records a field error on failure. */
    public static LocalDateTime localDateTime(HttpServletRequest request, String name, String label,
                                              Map<String, String> errors) {
        String value = request.getParameter(name);
        try {
            return LocalDateTime.parse(value == null ? "" : value.trim());
        } catch (DateTimeParseException exception) {
            errors.put(name, "Choose a valid " + label + ".");
            return null;
        }
    }
}
