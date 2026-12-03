package tn.clinic.web.servlet;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.web.util.StaffSessions;

import java.io.IOException;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Terminates authenticated staff HTTP sessions safely on CSRF-protected {@code POST /logout}
 * requests, discarding the {@code actor} identity, session {@code BookingDraft}, and CSRF token.
 *
 * Route & filter ordering:
 *   - {@code POST /logout} passes {@code EncodingFilter -> SecurityFilter -> CsrfFilter -> LogoutServlet}
 *     (GET logout is intentionally absent to prevent CSRF-based forced sign-outs).
 *
 * Collaborators:
 *   - Filters: {@link tn.clinic.web.filter.SecurityFilter}, {@link tn.clinic.web.filter.CsrfFilter}
 *   - Utilities: {@link StaffSessions}
 *   - Redirect target: {@code /login} ({@link LoginServlet})
 */
@WebServlet("/logout")
public class LogoutServlet extends HttpServlet {

    /**
     * Invalidates the caller's HTTP session so actor identity, booking draft, and anti-CSRF secret
     * are discarded, then redirects to {@code /login}.
     *
     * @param request  incoming HTTP POST request (authenticated and CSRF-verified)
     * @param response outgoing HTTP response
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        // Invalidate existing staff session completely before sending the login redirect.
        StaffSessions.invalidate(request);
        // PRG redirect back to the staff login view.
        response.sendRedirect(request.getContextPath() + "/login");
    }
}
