package tn.clinic.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.clinic.model.Role;
import tn.clinic.model.User;
import tn.clinic.repository.UserRepository;
import tn.clinic.security.PasswordHasher;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
/**
 * ============================================================
 * MISSION
 * ============================================================
 * Lightweight stubbed unit tests verifying shared {@link AuthService} credential
 * validation: fast rejection of blank inputs, active-flag short-circuiting prior
 * to BCrypt verification, email trimming, and hash matching.
 *
 * Verifies:
 *   - {@link tn.clinic.service.AuthService}
 *   - Collaborates via test stubs for {@link UserRepository} and {@link PasswordHasher}
 * ============================================================
 */
class AuthServiceTest {

    private final StubUserRepository userRepository = new StubUserRepository();
    private final StubPasswordHasher passwordHasher = new StubPasswordHasher();
    private AuthService authService;

    /** Injects deterministic UserRepository and PasswordHasher stubs into AuthService. */
    @BeforeEach
    void injectCollaborators() throws ReflectiveOperationException {
        authService = new AuthService();
        setField(authService, "userRepository", userRepository);
        setField(authService, "passwordHasher", passwordHasher);
    }

    /** Ensures null or blank email/password returns null immediately without DB or BCrypt work. */
    @Test
    void rejectsNullAndBlankCredentialsBeforeLookingUpAnAccount() {
        assertNull(authService.authenticate(null, "secret"));
        assertNull(authService.authenticate("doctor@example.test", null));
        assertNull(authService.authenticate("  ", "secret"));
        assertNull(authService.authenticate("doctor@example.test", "  "));

        org.junit.jupiter.api.Assertions.assertNull(userRepository.lastEmail);
        org.junit.jupiter.api.Assertions.assertNull(passwordHasher.lastPassword);
    }

    /** Ensures unknown, deactivated, and mismatched-password accounts all return null uniformly. */
    @Test
    void rejectsUnknownInactiveAndWrongPasswordAccounts() {
        // Case 1: missing email returns null.
        userRepository.result = null;
        assertNull(authService.authenticate("missing@example.test", "secret"));

        // Case 2: inactive user is rejected before invoking expensive BCrypt comparison.
        User inactive = user("inactive@example.test", false);
        userRepository.result = inactive;
        assertNull(authService.authenticate("inactive@example.test", "secret"));
        org.junit.jupiter.api.Assertions.assertNull(passwordHasher.lastPassword,
                "Inactive accounts must be rejected before checking the password");

        // Case 3: active user with wrong password fails verification.
        User active = user("active@example.test", true);
        userRepository.result = active;
        passwordHasher.result = false;
        assertNull(authService.authenticate("active@example.test", "wrong"));
    }

    /** Verifies email trimming and successful User return when account is active and password matches. */
    @Test
    void trimsEmailAndReturnsUserOnlyAfterPasswordMatches() {
        User active = user("doctor@example.test", true);
        userRepository.result = active;
        passwordHasher.result = true;

        assertSame(active, authService.authenticate("  doctor@example.test  ", "secret"));

        org.junit.jupiter.api.Assertions.assertEquals("doctor@example.test", userRepository.lastEmail);
        org.junit.jupiter.api.Assertions.assertEquals("secret", passwordHasher.lastPassword);
        org.junit.jupiter.api.Assertions.assertEquals("stored-hash", passwordHasher.lastHash);
    }

    /** Fixture builder creating a User entity with active status and stored hash. */
    private User user(String email, boolean active) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("stored-hash");
        user.setFullName("Test User");
        user.setRole(Role.DOCTOR);
        user.setActive(active);
        return user;
    }

    /** Reflective field injector for wiring test stubs without a CDI container. */
    private void setField(Object target, String name, Object value)
            throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    /** In-memory UserRepository stub capturing last queried email. */
    private static class StubUserRepository extends UserRepository {
        private User result;
        private String lastEmail;

        /** Records normalized email lookup and returns configured fixture user. */
        @Override
        public User findByEmail(String email) {
            lastEmail = email;
            return result;
        }
    }

    /** In-memory PasswordHasher stub capturing arguments and returning configured match result. */
    private static class StubPasswordHasher extends PasswordHasher {
        private boolean result;
        private String lastPassword;
        private String lastHash;

        /** Records candidate password and stored hash and returns configured boolean. */
        @Override
        public boolean matches(String plainPassword, String passwordHash) {
            lastPassword = plainPassword;
            lastHash = passwordHash;
            return result;
        }
    }
}
