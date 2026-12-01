package tn.clinic.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/** Verifies Gmail-only normalization/validation, mandatory phone validation, and password complexity rules. */
class InputValidationTest {

    @Test
    void acceptsAndNormalizesValidGmailAddresses() {
        assertTrue(InputValidation.isValidGmail("amira.bensalem@gmail.com"));
        assertTrue(InputValidation.isValidGmail("  John_Doe-99@GMAIL.COM  "));
        assertEquals("john_doe-99@gmail.com", InputValidation.normalizeEmail("  John_Doe-99@GMAIL.COM  "));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "   ",
            "patient@yahoo.com",
            "patient@outlook.com",
            "doctor@clinic.test",
            "patient@googlemail.com",
            "patient@mail.gmail.com",
            "missingatsign.gmail.com",
            "two@@gmail.com",
            "has space@gmail.com",
            "@gmail.com",
            "bad+tag@gmail.com"
    })
    void rejectsNonGmailOrMalformedEmails(String candidate) {
        assertFalse(InputValidation.isValidGmail(candidate), "Expected rejection for: " + candidate);
    }

    @Test
    void rejectsNullAndOversizedGmailAddress() {
        assertFalse(InputValidation.isValidGmail(null));
        String tooLongLocal = "a".repeat(246) + "@gmail.com"; // 256 chars (> 254)
        assertFalse(InputValidation.isValidGmail(tooLongLocal));
        String maxValidLocal = "a".repeat(244) + "@gmail.com"; // 254 chars
        assertTrue(InputValidation.isValidGmail(maxValidLocal));
    }

    @Test
    void acceptsMinimum8AndMaximum72CharacterPasswords() {
        assertTrue(InputValidation.isValidPassword("Abcdef1!"));
        assertTrue(InputValidation.isValidPassword("A1!" + "x".repeat(69))); // 72 chars
    }

    @Test
    void rejectsPasswordsOutsideBoundsOrMissingRequiredCharacterClasses() {
        assertFalse(InputValidation.isValidPassword(null));
        assertFalse(InputValidation.isValidPassword(""));
        assertFalse(InputValidation.isValidPassword("Abcde1!")); // 7 chars (< 8)
        assertFalse(InputValidation.isValidPassword("A1!" + "x".repeat(70))); // 73 chars (> 72)
        assertFalse(InputValidation.isValidPassword("abcdef1!")); // missing uppercase
        assertFalse(InputValidation.isValidPassword("Abcdefg!")); // missing digit
        assertFalse(InputValidation.isValidPassword("Abcdef12")); // missing special char
    }

    @ParameterizedTest
    @ValueSource(strings = {"@", "#", "!", "$", "%", "&", "*", "_", "-", "+", "?", "/", "^", "~"})
    void acceptsAnyNonAlphanumericSpecialCharacterInPasswords(String symbol) {
        assertTrue(InputValidation.isValidPassword("Pass123" + symbol),
                "Expected special character '" + symbol + "' to be accepted");
    }

    @Test
    void enforcesNonBlankBoundedPhoneNumbers() {
        assertTrue(InputValidation.isValidPhone("+216 20 123 456"));
        assertTrue(InputValidation.isValidPhone("  20123456  "));
        assertFalse(InputValidation.isValidPhone(null));
        assertFalse(InputValidation.isValidPhone(""));
        assertFalse(InputValidation.isValidPhone("   "));
        assertFalse(InputValidation.isValidPhone("1".repeat(41)));
    }
}
