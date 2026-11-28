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
 * Displays the authenticated doctor's own private profile view.
 *
 * <p><b>MISSION:</b> Render doctor profile metadata inside the isolated internal Doctor Portal
 * navigation.<br>
 * <b>Flow:</b> Passes optional {@code doctorId} to {@link DoctorService#findOwnProfile} for IDOR
 * enforcement -> forwards to {@code doctor/profile.jsp}.</p>
 */
@WebServlet("/doctor/profile")
public class DoctorOwnProfileServlet extends HttpServlet {

    @Inject private DoctorService doctorService;

    /** Loads the authenticated doctor's profile and rejects any foreign doctorId parameter. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        Long requestedDoctorId = parseOptionalId(request.getParameter("doctorId"));
        try {
            request.setAttribute("profile", doctorService.findOwnProfile(actor, requestedDoctorId));
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
        }
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor/profile.jsp").forward(request, response);
    }

    /** Parses an optional query parameter solely so service ownership validation can reject tampering. */
    private Long parseOptionalId(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : Long.valueOf(raw.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
