package tn.clinic.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Pure unit tests verifying BCrypt salted password hashing, constant verification
 * against plaintext/null inputs, and rejection of null/blank raw passwords.
 *
 * Verifies:
 *   - {@link tn.clinic.security.PasswordHasher}
 * ============================================================
 */
class PasswordHasherTest {

    private final PasswordHasher passwordHasher = new PasswordHasher();

    /** Verifies per-call random salting and safe plaintext/null matching behavior. */
    @Test
    void hashesWithIndependentSaltsAndVerifiesWithoutStoringPlaintext() {
        // Hash the same plaintext twice to confirm distinct BCrypt salts.
        String firstHash = passwordHasher.hash("correct horse battery staple");
        String secondHash = passwordHasher.hash("correct horse battery staple");

        // Confirm plaintext is never returned, hashes differ, and match checks handle nulls safely.
        assertNotEquals("correct horse battery staple", firstHash);
        assertNotEquals(firstHash, secondHash,
                "A random salt should produce distinct hashes for the same password");
        assertTrue(passwordHasher.matches("correct horse battery staple", firstHash));
        assertFalse(passwordHasher.matches("incorrect password", firstHash));
        assertFalse(passwordHasher.matches(null, firstHash));
        assertFalse(passwordHasher.matches("correct horse battery staple", null));
    }

    /** Ensures null or whitespace-only passwords fail fast with IllegalArgumentException. */
    @Test
    void refusesNullOrBlankPasswordsWhenCreatingHash() {
        assertThrows(IllegalArgumentException.class, () -> passwordHasher.hash(null));
        assertThrows(IllegalArgumentException.class, () -> passwordHasher.hash("  "));
    }
}
