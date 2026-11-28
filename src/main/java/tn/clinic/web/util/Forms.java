package tn.clinic.web.util;

import jakarta.servlet.http.HttpServletRequest;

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
