package tn.clinic.web.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import tn.clinic.model.User;
import tn.clinic.security.Actor;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Centralizes authenticated staff HTTP session lifecycle ({@link #establish} and {@link #invalidate})
 * shared identically by the Web login form ({@code /login}, {@code /logout}) and the REST auth
 * endpoints ({@code POST /api/auth/login}, {@code POST /api/auth/logout}).
 *
 * Security behavior:
 *   - Rotates the JSESSIONID ({@link HttpServletRequest#changeSessionId()}) and anti-CSRF secret
 *     ({@link CsrfTokens#rotateToken}) upon login to prevent session fixation and anonymous token reuse.
 *   - Stores only minimal identity/display fields ({@link Actor}, {@code userId}, {@code email},
 *     {@code fullName}, {@code role}) and deliberately omits the {@link User} password hash.
 *
 * Collaborators:
 *   - Auth handlers: {@link tn.clinic.web.servlet.LoginServlet},
 *     {@link tn.clinic.web.servlet.LogoutServlet}, {@link tn.clinic.rest.AuthResource}
 *   - Security filters & tokens: {@link tn.clinic.web.filter.SecurityFilter},
 *     {@link tn.clinic.web.filter.RestSecurityFilter}, {@link CsrfTokens}, {@link Actor}, {@link User}
 */
public final class StaffSessions {

    /** Prevents callers from creating an instance of this stateless helper. */
    private StaffSessions() {
    }

    /**
     * Establishes an authenticated staff session by rotating the session ID and anti-CSRF token,
     * then storing only non-sensitive staff attributes required by Web and REST authorization.
     *
     * @param request incoming HTTP request (typically post-BCrypt authentication)
     * @param user    authenticated active staff {@link User}
     * @return newly rotated anti-CSRF token bound to the upgraded session
     */
    public static String establish(HttpServletRequest request, User user) {
        // Ensure a session exists and rotate JSESSIONID to defend against session fixation.
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        // Rotate CSRF secret so an anonymous pre-login token cannot be replayed after sign-in.
        String csrfToken = CsrfTokens.rotateToken(session);
        // Persist immutable Actor plus safe display attributes; never store password hashes in session.
        Actor actor = new Actor(user.getId(), user.getEmail(), user.getRole());
        session.setAttribute("actor", actor);
        session.setAttribute("userId", user.getId());
        session.setAttribute("email", user.getEmail());
        session.setAttribute("fullName", user.getFullName());
        session.setAttribute("role", user.getRole().name());
        return csrfToken;
    }

    /**
     * Invalidates any active staff HTTP session so {@link Actor}, {@code BookingDraft}, and
     * anti-CSRF secrets are completely discarded.
     *
     * @param request current HTTP request
     */
    public static void invalidate(HttpServletRequest request) {
        // Look up existing session without creating a new one; invalidate only if active.
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
