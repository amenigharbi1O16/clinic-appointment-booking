package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.security.Actor;
import tn.clinic.service.DoctorService;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Displays the authenticated doctor's own private profile view inside the Doctor Portal.
 *
 * Route mapping:
 *   GET /doctor/profile
 *
 * Role & security rules:
 *   - DOCTOR only (enforced by {@link tn.clinic.web.filter.SecurityFilter} on {@code /doctor/*}).
 *   - Forwards any optional {@code doctorId} query parameter straight to
 *     {@link DoctorService#findOwnProfile} so IDOR attempts targeting another doctor return HTTP 403.
 *
 * Collaborators:
 *   - Services: {@link DoctorService}
 *   - Utilities: {@link CsrfTokens}, {@link WebErrors}
 *   - Target JSP: {@code /WEB-INF/views/doctor/profile.jsp}
 */
@WebServlet("/doctor/profile")
public class DoctorOwnProfileServlet extends HttpServlet {

    @Inject private DoctorService doctorService;

    /**
     * Loads the authenticated doctor's profile, passing any optional {@code doctorId} parameter
     * through to {@link DoctorService#findOwnProfile} for ownership enforcement.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Read the SecurityFilter-verified actor and any optional doctorId query parameter for IDOR validation.
        Actor actor = (Actor) request.getAttribute("actor");
        Long requestedDoctorId = parseOptionalId(request.getParameter("doctorId"));
        try {
            // Query own doctor profile; service throws authorization failure if requestedDoctorId belongs to another doctor.
            request.setAttribute("profile", doctorService.findOwnProfile(actor, requestedDoctorId));
        } catch (RuntimeException failure) {
            // Record the mapped HTTP status (e.g., 403/404) and user-facing error banner for the view.
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
        }
        // Ensure a session CSRF token is bound and forward to the private doctor profile JSP.
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor/profile.jsp").forward(request, response);
    }

    /**
     * Parses an optional numeric identifier query parameter, returning {@code null} when absent
     * or malformed so service-level ownership validation handles IDOR checks cleanly.
     */
    private Long parseOptionalId(String raw) {
        try {
            // Ignore null/blank inputs and parse trimmed positive/numeric IDs.
            return raw == null || raw.isBlank() ? null : Long.valueOf(raw.trim());
        } catch (NumberFormatException exception) {
            // Fall back to null on non-numeric tampering rather than throwing a 500 error.
            return null;
        }
    }
}
