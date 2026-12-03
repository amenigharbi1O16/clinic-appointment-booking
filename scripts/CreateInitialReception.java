import org.mindrot.jbcrypt.BCrypt;

import java.io.Console;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Standalone one-time, repeat-safe CLI bootstrap utility to create an initial
 * active RECEPTION account directly in PostgreSQL without running DataSeeder.
 *
 * Flow:
 *   1. Read JDBC connection settings from env (CLINIC_PG_URL, CLINIC_PG_USER, CLINIC_DB_PASSWORD)
 *   2. Prompt interactively via System.console() for Gmail, full name, and validated password
 *   3. Hash password with BCrypt cost 12 and insert active RECEPTION row if email does not exist
 *   4. Zero out all password char[] buffers in finally
 *
 * Collaborates with:
 *   - tn.clinic.security.PasswordHasher / InputValidation (mirrors BCrypt cost 12 & credential rules)
 *   - users table in src/main/resources/db/schema-postgres.sql
 *   - scripts/verify-postgres-schema.sql (verifies active RECEPTION count)
 * ============================================================
 */
public final class CreateInitialReception {
    private static final int BCRYPT_COST = 12;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._-]+@gmail\\.com$");
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9]).{8,72}$");
    private static final String DEFAULT_PG_URL = "jdbc:postgresql://127.0.0.1:5432/clinic_booking";
    private static final String DEFAULT_PG_USER = "clinic_app";

    /** Utility class; not meant to be instantiated. */
    private CreateInitialReception() {
    }

    /**
     * Entry point prompting for initial RECEPTION details and persisting the account idempotently.
     *
     * @param args CLI arguments (unused)
     * @throws Exception when console is unavailable, input fails validation, or JDBC fails
     */
    public static void main(String[] args) throws Exception {
        // Require a real interactive console so passwords can be read without echoing.
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Run this utility from an interactive PowerShell console.");
        }

        // Resolve optional JDBC overrides and pre-set DB password from environment variables.
        String jdbcUrl = envOrDefault("CLINIC_PG_URL", DEFAULT_PG_URL);
        String dbUser = envOrDefault("CLINIC_PG_USER", DEFAULT_PG_USER);
        String envDbPassword = System.getenv("CLINIC_DB_PASSWORD");
        if (envDbPassword == null || envDbPassword.isEmpty()) {
            envDbPassword = System.getenv("CLINIC_PG_PASSWORD");
        }

        // Collect and validate Gmail address and display name before requesting passwords.
        String email = console.readLine("RECEPTION email: ").trim().toLowerCase(Locale.ROOT);
        String fullName = console.readLine("RECEPTION full name: ").trim();
        if (!EMAIL_PATTERN.matcher(email).matches() || email.length() > 254) {
            throw new IllegalArgumentException("Enter a valid Gmail address (fullname@gmail.com) of at most 254 characters.");
        }
        if (fullName.isBlank() || fullName.length() > 120) {
            throw new IllegalArgumentException("Enter a full name of at most 120 characters.");
        }

        // Read DB password (if not in env) plus new account password and confirmation without echo.
        char[] databasePasswordChars = (envDbPassword != null && !envDbPassword.isEmpty())
                ? null
                : console.readPassword("%s database password: ", dbUser);
        char[] passwordChars = console.readPassword(
                "New RECEPTION password (8-72 chars, >=1 uppercase, >=1 digit, >=1 special char): ");
        char[] confirmationChars = console.readPassword("Confirm RECEPTION password: ");
        try {
            // Enforce password complexity and confirmation match before hashing or connecting.
            String plainPassword = new String(passwordChars);
            if (!PASSWORD_PATTERN.matcher(plainPassword).matches()) {
                throw new IllegalArgumentException(
                        "Password must be 8 to 72 characters and include at least one uppercase letter, one number, and one special character.");
            }
            if (!Arrays.equals(passwordChars, confirmationChars)) {
                throw new IllegalArgumentException("The password confirmation does not match.");
            }

            // Compute BCrypt cost-12 hash and load PostgreSQL JDBC driver.
            String databasePassword = databasePasswordChars != null
                    ? new String(databasePasswordChars)
                    : envDbPassword;
            String passwordHash = BCrypt.hashpw(plainPassword, BCrypt.gensalt(BCRYPT_COST));
            Class.forName("org.postgresql.Driver");

            try (Connection connection = DriverManager.getConnection(jdbcUrl, dbUser, databasePassword)) {
                // Guard against duplicate accounts: leave any existing user row untouched.
                try (PreparedStatement find = connection.prepareStatement(
                        "SELECT id, role, active FROM users WHERE email = ?")) {
                    find.setString(1, email);
                    try (ResultSet result = find.executeQuery()) {
                        if (result.next()) {
                            console.printf(
                                    "Account with that email already exists (id=%d, role=%s, active=%s); no row changed.%n",
                                    result.getLong("id"),
                                    result.getString("role"),
                                    result.getBoolean("active"));
                            return;
                        }
                    }
                }

                // Insert the active RECEPTION account and print only its generated id and BCrypt cost.
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO users (email, password_hash, full_name, role, active) " +
                                "VALUES (?, ?, ?, 'RECEPTION', TRUE) RETURNING id")) {
                    insert.setString(1, email);
                    insert.setString(2, passwordHash);
                    insert.setString(3, fullName);
                    try (ResultSet result = insert.executeQuery()) {
                        result.next();
                        console.printf("Created active RECEPTION account with id %d and BCrypt cost %d.%n",
                                result.getLong(1), BCRYPT_COST);
                    }
                }
            }
        } finally {
            // Zero all sensitive character arrays in memory even when validation or SQL fails.
            if (databasePasswordChars != null) {
                Arrays.fill(databasePasswordChars, '\0');
            }
            Arrays.fill(passwordChars, '\0');
            Arrays.fill(confirmationChars, '\0');
        }
    }

    /** Returns trimmed environment variable value when non-blank, otherwise {@code fallback}. */
    private static String envOrDefault(String name, String fallback) {
        String value = System.getenv(name);
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }
}
