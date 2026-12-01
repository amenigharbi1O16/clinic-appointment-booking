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
 * One-time repeat-safe bootstrap utility to create an initial active RECEPTION account.
 * Uses BCrypt cost 12 matching tn.clinic.security.PasswordHasher, refuses duplicate emails
 * without altering existing passwords, and never prints secrets or hashes.
 */
public final class CreateInitialReception {
    private static final int BCRYPT_COST = 12;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._-]+@gmail\\.com$");
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9]).{8,72}$");
    private static final String DEFAULT_PG_URL = "jdbc:postgresql://127.0.0.1:5432/clinic_booking";
    private static final String DEFAULT_PG_USER = "clinic_app";

    private CreateInitialReception() {
    }

    public static void main(String[] args) throws Exception {
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Run this utility from an interactive PowerShell console.");
        }

        String jdbcUrl = envOrDefault("CLINIC_PG_URL", DEFAULT_PG_URL);
        String dbUser = envOrDefault("CLINIC_PG_USER", DEFAULT_PG_USER);
        String envDbPassword = System.getenv("CLINIC_DB_PASSWORD");
        if (envDbPassword == null || envDbPassword.isEmpty()) {
            envDbPassword = System.getenv("CLINIC_PG_PASSWORD");
        }

        String email = console.readLine("RECEPTION email: ").trim().toLowerCase(Locale.ROOT);
        String fullName = console.readLine("RECEPTION full name: ").trim();
        if (!EMAIL_PATTERN.matcher(email).matches() || email.length() > 254) {
            throw new IllegalArgumentException("Enter a valid Gmail address (fullname@gmail.com) of at most 254 characters.");
        }
        if (fullName.isBlank() || fullName.length() > 120) {
            throw new IllegalArgumentException("Enter a full name of at most 120 characters.");
        }

        char[] databasePasswordChars = (envDbPassword != null && !envDbPassword.isEmpty())
                ? null
                : console.readPassword("%s database password: ", dbUser);
        char[] passwordChars = console.readPassword(
                "New RECEPTION password (8-72 chars, >=1 uppercase, >=1 digit, >=1 special char): ");
        char[] confirmationChars = console.readPassword("Confirm RECEPTION password: ");
        try {
            String plainPassword = new String(passwordChars);
            if (!PASSWORD_PATTERN.matcher(plainPassword).matches()) {
                throw new IllegalArgumentException(
                        "Password must be 8 to 72 characters and include at least one uppercase letter, one number, and one special character.");
            }
            if (!Arrays.equals(passwordChars, confirmationChars)) {
                throw new IllegalArgumentException("The password confirmation does not match.");
            }

            String databasePassword = databasePasswordChars != null
                    ? new String(databasePasswordChars)
                    : envDbPassword;
            String passwordHash = BCrypt.hashpw(plainPassword, BCrypt.gensalt(BCRYPT_COST));
            Class.forName("org.postgresql.Driver");

            try (Connection connection = DriverManager.getConnection(jdbcUrl, dbUser, databasePassword)) {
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
            if (databasePasswordChars != null) {
                Arrays.fill(databasePasswordChars, '\0');
            }
            Arrays.fill(passwordChars, '\0');
            Arrays.fill(confirmationChars, '\0');
        }
    }

    private static String envOrDefault(String name, String fallback) {
        String value = System.getenv(name);
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }
}
