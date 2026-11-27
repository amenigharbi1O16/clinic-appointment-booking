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
class AuthServiceTest {

    private final StubUserRepository userRepository = new StubUserRepository();
    private final StubPasswordHasher passwordHasher = new StubPasswordHasher();
    private AuthService authService;

    @BeforeEach
    void injectCollaborators() throws ReflectiveOperationException {
        authService = new AuthService();
        setField(authService, "userRepository", userRepository);
        setField(authService, "passwordHasher", passwordHasher);
    }

    @Test
    void rejectsNullAndBlankCredentialsBeforeLookingUpAnAccount() {
        assertNull(authService.authenticate(null, "secret"));
        assertNull(authService.authenticate("doctor@example.test", null));
        assertNull(authService.authenticate("  ", "secret"));
        assertNull(authService.authenticate("doctor@example.test", "  "));

        org.junit.jupiter.api.Assertions.assertNull(userRepository.lastEmail);
        org.junit.jupiter.api.Assertions.assertNull(passwordHasher.lastPassword);
    }

    @Test
    void rejectsUnknownInactiveAndWrongPasswordAccounts() {
        userRepository.result = null;
        assertNull(authService.authenticate("missing@example.test", "secret"));

        User inactive = user("inactive@example.test", false);
        userRepository.result = inactive;
        assertNull(authService.authenticate("inactive@example.test", "secret"));
        org.junit.jupiter.api.Assertions.assertNull(passwordHasher.lastPassword,
                "Inactive accounts must be rejected before checking the password");

        User active = user("active@example.test", true);
        userRepository.result = active;
        passwordHasher.result = false;
        assertNull(authService.authenticate("active@example.test", "wrong"));
    }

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

    private User user(String email, boolean active) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("stored-hash");
        user.setFullName("Test User");
        user.setRole(Role.DOCTOR);
        user.setActive(active);
        return user;
    }

    private void setField(Object target, String name, Object value)
            throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static class StubUserRepository extends UserRepository {
        private User result;
        private String lastEmail;

        @Override
        public User findByEmail(String email) {
            lastEmail = email;
            return result;
        }
    }

    private static class StubPasswordHasher extends PasswordHasher {
        private boolean result;
        private String lastPassword;
        private String lastHash;

        @Override
        public boolean matches(String plainPassword, String passwordHash) {
            lastPassword = plainPassword;
            lastHash = passwordHash;
            return result;
        }
    }
}
