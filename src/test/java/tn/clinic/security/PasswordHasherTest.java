package tn.clinic.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    private final PasswordHasher passwordHasher = new PasswordHasher();

    @Test
    void hashesWithIndependentSaltsAndVerifiesWithoutStoringPlaintext() {
        String firstHash = passwordHasher.hash("correct horse battery staple");
        String secondHash = passwordHasher.hash("correct horse battery staple");

        assertNotEquals("correct horse battery staple", firstHash);
        assertNotEquals(firstHash, secondHash,
                "A random salt should produce distinct hashes for the same password");
        assertTrue(passwordHasher.matches("correct horse battery staple", firstHash));
        assertFalse(passwordHasher.matches("incorrect password", firstHash));
        assertFalse(passwordHasher.matches(null, firstHash));
        assertFalse(passwordHasher.matches("correct horse battery staple", null));
    }

    @Test
    void refusesNullOrBlankPasswordsWhenCreatingHash() {
        assertThrows(IllegalArgumentException.class, () -> passwordHasher.hash(null));
        assertThrows(IllegalArgumentException.class, () -> passwordHasher.hash("  "));
    }
}
