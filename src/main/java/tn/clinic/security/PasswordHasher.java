package tn.clinic.security;

import jakarta.enterprise.context.ApplicationScoped;
import org.mindrot.jbcrypt.BCrypt;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * {@code @ApplicationScoped} CDI bean centralizing BCrypt password hashing and credential
 * verification so plain-text passwords are never stored in the database or handled directly by
 * business services.
 *
 * <p><b>Key Responsibilities:</b>
 * <ul>
 *   <li>Hashes new staff passwords with a freshly generated per-password salt ({@code COST = 12}).</li>
 *   <li>Verifies submitted login passwords against persisted {@code User.passwordHash} strings.</li>
 * </ul>
 *
 * <p><b>Collaborators:</b> Injected into {@code AuthService} (staff sign-in verification),
 * {@code UserService} (staff account creation), and {@code DataSeeder} (development account
 * seeding); resulting hashes are persisted on {@code User} via {@code UserRepository}.</p>
 */
@ApplicationScoped
public class PasswordHasher {

    /**
     * BCrypt logarithmic cost factor (2^12 iterations), balancing brute-force resistance with
     * acceptable login latency for clinic staff authentication.
     */
    private static final int COST = 12;

    /**
     * Hashes a non-blank plain-text password into a salted BCrypt digest (e.g. {@code $2a$12$...}).
     *
     * @param plainPassword plain-text password submitted during account creation or seeding
     * @return salted BCrypt hash string safe for database persistence
     * @throws IllegalArgumentException if {@code plainPassword} is {@code null} or blank
     */
    public String hash(String plainPassword) {

        // Reject null or whitespace-only passwords before invoking BCrypt salt generation.
        if (plainPassword == null || plainPassword.isBlank()) {
            // Raise an explicit argument error so blank secrets are never hashed.
            throw new IllegalArgumentException(
                    "Password must not be empty"
            );
        }

        // Generate a per-password salt at COST 12 and compute the BCrypt hash.
        return BCrypt.hashpw(
                plainPassword,
                BCrypt.gensalt(COST)
        );
    }

    /**
     * Verifies a plain-text login password against a stored BCrypt hash.
     *
     * @param plainPassword candidate password submitted on login
     * @param passwordHash  persisted BCrypt hash retrieved from {@code User.getPasswordHash()}
     * @return {@code true} if the candidate password matches the stored BCrypt digest
     */
    public boolean matches(
            String plainPassword,
            String passwordHash) {

        // Return false immediately when either password or stored hash is missing.
        if (plainPassword == null || passwordHash == null) {
            return false;
        }

        // Delegate constant-time salted hash comparison to jBCrypt.
        return BCrypt.checkpw(
                plainPassword,
                passwordHash
        );
    }
}
