package tn.clinic.web.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import tn.clinic.model.User;
import tn.clinic.security.Actor;

/** Shares the same staff-session setup between the Web login form and the REST login endpoint. */
public final class StaffSessions {

    /** Prevents callers from creating an instance of this stateless helper. */
    private StaffSessions() {
    }

    /**
     * Rotates the session identifier and CSRF token, then stores only the staff fields needed by
     * authorized Web/REST requests. The User password hash is deliberately never put in session.
     */
    public static String establish(HttpServletRequest request, User user) {
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        String csrfToken = CsrfTokens.rotateToken(session);
        Actor actor = new Actor(user.getId(), user.getEmail(), user.getRole());
        session.setAttribute("actor", actor);
        session.setAttribute("userId", user.getId());
        session.setAttribute("email", user.getEmail());
        session.setAttribute("fullName", user.getFullName());
        session.setAttribute("role", user.getRole().name());
        return csrfToken;
    }

    /** Invalidates an existing staff session so identity, draft and anti-CSRF state are discarded. */
    public static void invalidate(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
