package tn.clinic.web.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Generates, rotates, and validates per-session anti-CSRF secrets for every state-changing HTML
 * form submission and REST API write across the clinic web application.
 *
 * Key responsibilities:
 *   - Lazily provision a 256-bit URL-safe Base64 token stored under {@link #SESSION_ATTRIBUTE}.
 *   - Rotate the token upon staff login via {@link StaffSessions#establish} to prevent session fixation
 *     from reusing an anonymous pre-login token.
 *   - Compare submitted {@code X-CSRF-Token} headers or {@code _csrf} parameters in constant time
 *     using {@link MessageDigest#isEqual}.
 *
 * Collaborators:
 *   - Filter & REST: {@link tn.clinic.web.filter.CsrfFilter}, {@link tn.clinic.rest.CsrfResource}
 *   - Session & Servlets: {@link StaffSessions}, and all GET/POST Servlets binding {@code csrfToken}
 */
public final class CsrfTokens {

    /** Session attribute key holding the active anti-CSRF secret. */
    public static final String SESSION_ATTRIBUTE = "csrfToken";
    /** Hidden HTML form parameter carrying the anti-CSRF secret on POST forms. */
    public static final String FORM_PARAMETER = "_csrf";
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Utility class; callers use the static token operations. */
    private CsrfTokens() {
    }

    /**
     * Returns the current session CSRF token, creating an HTTP session and fresh random secret
     * when none is stored yet.
     *
     * @param request current HTTP servlet request
     * @return non-null URL-safe anti-CSRF token bound to the caller's session
     */
    public static String ensureToken(HttpServletRequest request) {
        // Ensure a session exists so both GET forms and /api/csrf receive a persistent secret.
        HttpSession session = request.getSession(true);
        Object existing = session.getAttribute(SESSION_ATTRIBUTE);
        // Reuse existing token across requests within the same session until rotated on login.
        if (existing instanceof String token) {
            return token;
        }
        return rotateToken(session);
    }

    /**
     * Generates and stores a fresh 32-byte random CSRF secret on the supplied session so an
     * anonymous pre-login token cannot survive authentication.
     *
     * @param session HTTP session receiving the newly rotated secret
     * @return newly generated URL-safe Base64 token
     */
    public static String rotateToken(HttpSession session) {
        // Draw 256 bits from SecureRandom and encode without padding for safe HTML/header transport.
        byte[] randomBytes = new byte[32];
        RANDOM.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        session.setAttribute(SESSION_ATTRIBUTE, token);
        return token;
    }

    /**
     * Validates a state-changing request by comparing the submitted {@code X-CSRF-Token} header
     * or {@code _csrf} form parameter against the session secret in constant time.
     *
     * @param request incoming unsafe HTTP request ({@code POST}, {@code PUT}, {@code PATCH}, {@code DELETE})
     * @return {@code true} only when a session exists and the submitted token matches the stored secret
     */
    public static boolean isValid(HttpServletRequest request) {
        // Read existing session without creating a new one; missing session immediately fails validation.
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
        // Fail closed when either expected session secret or submitted token is missing.
        if (!(expected instanceof String expectedToken) || submitted == null) {
            return false;
        }
        // Use constant-time byte comparison to prevent timing side-channel leaks.
        return MessageDigest.isEqual(
                expectedToken.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                submitted.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
