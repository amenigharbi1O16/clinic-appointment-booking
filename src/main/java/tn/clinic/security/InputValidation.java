package tn.clinic.security;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Centralized backend input validation and normalization rules shared across
 * services, Servlets, and REST DTOs.
 */
public final class InputValidation {

    /** Strict Gmail-only address rule matching {@code fullname@gmail.com}. */
    public static final String GMAIL_REGEX = "^[A-Za-z0-9._-]+@gmail\\.com$";
    public static final Pattern GMAIL_PATTERN = Pattern.compile(GMAIL_REGEX);

    /** Minimum 8 chars, maximum 72 chars, at least one uppercase letter, one digit, and one non-alphanumeric character. */
    public static final String PASSWORD_REGEX = "^(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9]).{8,72}$";
    public static final Pattern PASSWORD_PATTERN = Pattern.compile(PASSWORD_REGEX);

    public static final int MAX_EMAIL_LENGTH = 254;
    public static final int MAX_PHONE_LENGTH = 40;
    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final int MAX_PASSWORD_LENGTH = 72;

    public static final String GMAIL_MESSAGE = "Enter a valid Gmail address (fullname@gmail.com).";
    public static final String PASSWORD_MESSAGE =
            "Password must be 8 to 72 characters and include at least one uppercase letter, one number, and one special character.";

    private InputValidation() {
    }

    /** Trims and lowercases an email string, returning an empty string when null. */
    public static String normalizeEmail(String rawEmail) {
        return rawEmail == null ? "" : rawEmail.trim().toLowerCase(Locale.ROOT);
    }

    /** Returns true when the trimmed email is at most 254 chars and matches {@code fullname@gmail.com}. */
    public static boolean isValidGmail(String rawEmail) {
        String normalized = normalizeEmail(rawEmail);
        return !normalized.isEmpty()
                && normalized.length() <= MAX_EMAIL_LENGTH
                && GMAIL_PATTERN.matcher(normalized).matches();
    }

    /** Returns true when the password is non-null, 8 to 72 characters long, and meets complexity rules. */
    public static boolean isValidPassword(String password) {
        return password != null && PASSWORD_PATTERN.matcher(password).matches();
    }

    /** Returns true when a trimmed phone string is non-empty and within the field limit. */
    public static boolean isValidPhone(String rawPhone) {
        if (rawPhone == null) {
            return false;
        }
        String trimmed = rawPhone.trim();
        return !trimmed.isEmpty() && trimmed.length() <= MAX_PHONE_LENGTH;
    }
}
