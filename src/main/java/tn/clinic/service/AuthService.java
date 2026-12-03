package tn.clinic.service;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import tn.clinic.model.User;
import tn.clinic.repository.UserRepository;
import tn.clinic.security.PasswordHasher;

import java.util.Locale;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Stateless staff authentication service verifying email/password credentials against persisted
 * BCrypt password hashes and account active state. Isolates {@link UserRepository} and
 * {@link PasswordHasher} from web and REST login entry points.
 *
 * Lifecycle:
 *   {@code @Stateless} EJB executing with container-managed JTA {@code REQUIRED} transaction
 *   semantics by default (read-only lookup).
 *
 * Collaborators:
 *   - Repositories: {@link UserRepository}
 *   - Security: {@link PasswordHasher}
 *   - Models: {@link User}
 *   - Callers (Web / REST): {@link tn.clinic.web.servlet.LoginServlet},
 *     {@link tn.clinic.rest.AuthResource}
 */
@Stateless
public class AuthService {

    /** Repository used to look up staff accounts by normalized sign-in email. */
    @Inject
    private UserRepository userRepository;

    /** BCrypt password verification component. */
    @Inject
    private PasswordHasher passwordHasher;

    /**
     * Authenticates a staff user by email and plaintext password, rejecting unknown emails,
     * deactivated accounts, and mismatched BCrypt hashes without leaking which check failed.
     *
     * @param email raw email address submitted at sign-in
     * @param password plaintext password submitted at sign-in
     * @return authenticated active {@link User}, or {@code null} if authentication fails
     */
    public User authenticate(
            String email,
            String password) {
        // Reject null credential inputs immediately before string normalization
        if (email == null || password == null) {
            return null;
        }

        // Normalize email consistently with staff account creation rules
        email = email.trim().toLowerCase(Locale.ROOT);

        // Reject blank credentials without hitting the database
        if (email.isBlank() || password.isBlank()) {
            return null;
        }

        // Look up staff account by normalized unique email
        User user =
                userRepository.findByEmail(email);

        // Deny sign-in when no staff account matches the submitted email
        if (user == null) {
            return null;
        }

        // Deny sign-in when Reception has deactivated the staff account
        if (!user.isActive()) {
            return null;
        }

        // Verify plaintext password against stored BCrypt hash
        if (!passwordHasher.matches(
                password,
                user.getPasswordHash())) {

            return null;
        }

        // Return authenticated active staff entity for session rotation
        return user;
    }
}
