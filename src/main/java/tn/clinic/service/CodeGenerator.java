package tn.clinic.service;

import jakarta.enterprise.context.ApplicationScoped;

import java.security.SecureRandom;

/**
 * Generates high-entropy bearer cancellation codes for anonymous public bookings.
 *
 * <p><b>MISSION:</b> Produce unguessable 20-character codes via {@link SecureRandom} rather than
 * sequential identifiers.<br>
 * <b>Flow:</b> Called by {@link AppointmentService} during booking and verified against uniqueness
 * before persisting an {@code Appointment}.</p>
 */
@ApplicationScoped
public class CodeGenerator {

    private static final char[] ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final int CODE_LENGTH = 20;
    private final SecureRandom secureRandom = new SecureRandom();

    /** Returns a 20-character code using SecureRandom, suitable as a bearer cancellation secret. */
    public String nextCode() {
        char[] value = new char[CODE_LENGTH];
        for (int index = 0; index < value.length; index++) {
            value[index] = ALPHABET[secureRandom.nextInt(ALPHABET.length)];
        }
        return new String(value);
    }
}
