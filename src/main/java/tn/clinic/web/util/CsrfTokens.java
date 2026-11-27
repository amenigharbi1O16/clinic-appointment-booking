package tn.clinic.web.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/** Creates and verifies per-session anti-CSRF tokens for every state-changing POST. */
public final class CsrfTokens {

    public static final String SESSION_ATTRIBUTE = "csrfToken";
    public static final String FORM_PARAMETER = "_csrf";
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Utility class; callers use the static token operations. */
    private CsrfTokens() {
    }

    /** Returns the current session token, creating a session and random token when needed. */
    public static String ensureToken(HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        Object existing = session.getAttribute(SESSION_ATTRIBUTE);
        if (existing instanceof String token) {
            return token;
        }
        return rotateToken(session);
    }

    /** Replaces the token after authentication so an anonymous form token is not reused after login. */
    public static String rotateToken(HttpSession session) {
        byte[] randomBytes = new byte[32];
        RANDOM.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        session.setAttribute(SESSION_ATTRIBUTE, token);
        return token;
    }

    /** Compares the submitted form value with the session secret using a constant-time comparison. */
    public static boolean isValid(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return false;
        }
        Object expected = session.getAttribute(SESSION_ATTRIBUTE);
        // Browser forms submit the named field; JSON clients submit the same session token in a header.
        String submitted = request.getHeader("X-CSRF-Token");
        if (submitted == null) {
            submitted = request.getParameter(FORM_PARAMETER);
        }
        if (!(expected instanceof String expectedToken) || submitted == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expectedToken.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                submitted.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
