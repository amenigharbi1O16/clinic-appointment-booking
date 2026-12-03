package tn.clinic.security;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Centralized backend input-validation and normalization utility enforcing clinic email,
 * password complexity, and phone length rules uniformly across all entry points.
 *
 * <p><b>Key Responsibilities:</b>
 * <ul>
 *   <li>Normalizes email inputs via trimming and root-locale lowercasing.</li>
 *   <li>Enforces the strict {@code fullname@gmail.com} address format and RFC length cap.</li>
 *   <li>Validates BCrypt-bounded password complexity (8–72 chars, uppercase, digit, symbol).</li>
 *   <li>Verifies non-blank phone values fit within the database column limit.</li>
 * </ul>
 *
 * <p><b>Collaborators:</b> Invoked by {@code AppointmentService} (booking input checks &amp; email
 * normalization), {@code UserService} (staff account creation), {@code Forms} (web form parsing),
 * and {@code AppointmentRequestDto} (JSON REST boundary validation).</p>
 */
public final class InputValidation {

    /** Strict Gmail-only address regex matching {@code fullname@gmail.com}. */
    public static final String GMAIL_REGEX = "^[A-Za-z0-9._-]+@gmail\\.com$";

    /** Precompiled pattern for {@link #GMAIL_REGEX} email validation. */
    public static final Pattern GMAIL_PATTERN = Pattern.compile(GMAIL_REGEX);

    /** Minimum 8 chars, maximum 72 chars, at least one uppercase letter, one digit, and one non-alphanumeric character. */
    public static final String PASSWORD_REGEX = "^(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9]).{8,72}$";

    /** Precompiled pattern for {@link #PASSWORD_REGEX} staff password validation. */
    public static final Pattern PASSWORD_PATTERN = Pattern.compile(PASSWORD_REGEX);

    /** Maximum permitted email length aligned with standard RFC/database limits. */
    public static final int MAX_EMAIL_LENGTH = 254;

    /** Maximum permitted trimmed phone number length matching the persistence column. */
    public static final int MAX_PHONE_LENGTH = 40;

    /** Minimum required password length for newly created staff accounts. */
    public static final int MIN_PASSWORD_LENGTH = 8;

    /** Maximum password length aligned with BCrypt's 72-byte input boundary. */
    public static final int MAX_PASSWORD_LENGTH = 72;

    /** User-facing validation message returned when an email fails Gmail format checks. */
    public static final String GMAIL_MESSAGE = "Enter a valid Gmail address (fullname@gmail.com).";

    /** User-facing validation message returned when a password fails complexity checks. */
    public static final String PASSWORD_MESSAGE =
            "Password must be 8 to 72 characters and include at least one uppercase letter, one number, and one special character.";

    /** Private constructor preventing instantiation of this stateless utility class. */
    private InputValidation() {
    }

    /**
     * Trims surrounding whitespace and lowercases an email using root locale, returning {@code ""}
     * when {@code null}.
     *
     * @param rawEmail raw email input submitted by a patient or staff user
     * @return normalized lowercase email string, or empty string if {@code rawEmail} is null
     */
    public static String normalizeEmail(String rawEmail) {
        // Guard against null input before trimming and normalizing case with Locale.ROOT.
        return rawEmail == null ? "" : rawEmail.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Checks whether an email address is non-empty after normalization, within
     * {@link #MAX_EMAIL_LENGTH}, and matches {@code fullname@gmail.com}.
     *
     * @param rawEmail raw email input to validate
     * @return {@code true} when normalized email satisfies length and Gmail regex rules
     */
    public static boolean isValidGmail(String rawEmail) {
        // Normalize whitespace and casing prior to length and regex verification.
        String normalized = normalizeEmail(rawEmail);
        // Verify non-empty string, maximum 254-character cap, and strict Gmail pattern match.
        return !normalized.isEmpty()
                && normalized.length() <= MAX_EMAIL_LENGTH
                && GMAIL_PATTERN.matcher(normalized).matches();
    }

    /**
     * Checks whether a submitted staff password is non-null and meets the 8–72 character
     * complexity rules enforced by {@link #PASSWORD_PATTERN}.
     *
     * @param password plain-text password candidate
     * @return {@code true} when non-null and matching uppercase, digit, symbol, and length regex
     */
    public static boolean isValidPassword(String password) {
        // Reject null inputs and validate complexity against the precompiled BCrypt-safe regex.
        return password != null && PASSWORD_PATTERN.matcher(password).matches();
    }

    /**
     * Checks whether a phone string contains non-whitespace characters and stays within
     * {@link #MAX_PHONE_LENGTH}.
     *
     * @param rawPhone raw phone input submitted on a booking request
     * @return {@code true} when non-null, non-blank after trimming, and at most 40 characters
     */
    public static boolean isValidPhone(String rawPhone) {
        // Reject missing phone values immediately.
        if (rawPhone == null) {
            return false;
        }
        // Trim surrounding whitespace before checking presence and column length cap.
        String trimmed = rawPhone.trim();
        // Require at least one non-space character within the 40-character limit.
        return !trimmed.isEmpty() && trimmed.length() <= MAX_PHONE_LENGTH;
    }
}
