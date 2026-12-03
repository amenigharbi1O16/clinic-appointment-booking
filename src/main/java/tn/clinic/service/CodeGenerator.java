package tn.clinic.service;

import jakarta.enterprise.context.ApplicationScoped;

import java.security.SecureRandom;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Generates high-entropy 20-character bearer cancellation codes for public and Reception-created
 * appointments using {@link SecureRandom} and an unambiguous uppercase alphanumeric alphabet
 * (excluding look-alike glyphs {@code 0/O}, {@code 1/I}). Prevents sequential ID enumeration on
 * public cancellation endpoints.
 *
 * Lifecycle:
 *   {@code @ApplicationScoped} stateless CDI utility bean (no database or JTA participation).
 *
 * Collaborators:
 *   - Services: {@link AppointmentService} (verifies DB uniqueness via {@code AppointmentRepository})
 */
@ApplicationScoped
public class CodeGenerator {

    private static final char[] ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final int CODE_LENGTH = 20;
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Generates a random 20-character bearer secret suitable for anonymous self-cancellation links.
     *
     * @return random 20-character code from the unambiguous alphanumeric alphabet
     */
    public String nextCode() {
        // Allocate fixed-length character buffer for the bearer cancellation secret
        char[] value = new char[CODE_LENGTH];
        // Populate each position independently via cryptographically strong SecureRandom
        for (int index = 0; index < value.length; index++) {
            value[index] = ALPHABET[secureRandom.nextInt(ALPHABET.length)];
        }
        // Materialize final cancellation code string
        return new String(value);
    }
}
