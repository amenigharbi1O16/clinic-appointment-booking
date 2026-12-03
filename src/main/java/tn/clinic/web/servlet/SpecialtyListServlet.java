package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.service.DoctorService;
import tn.clinic.web.util.CsrfTokens;

import java.io.IOException;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Lists medical specialties backed by at least one active public doctor so anonymous patients
 * can browse departments and jump into filtered doctor or slot discovery.
 *
 * Route mapping:
 *   - {@code GET /specialties}
 *
 * Collaborators:
 *   - Services: {@link DoctorService}
 *   - Utilities: {@link CsrfTokens}
 *   - Rendered view: {@code /WEB-INF/views/specialties.jsp}
 */
@WebServlet("/specialties")
public class SpecialtyListServlet extends HttpServlet {
    @Inject
    private DoctorService doctorService;

    /**
     * Loads live active-doctor counts per specialty and forwards to
     * {@code /WEB-INF/views/specialties.jsp}.
     *
     * @param request  incoming HTTP GET request
     * @param response outgoing HTTP response
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Fetch live specialty cards with active doctor counts and ensure CSRF token for shared header/forms.
        request.setAttribute("specialtyCards", doctorService.findPublicSpecialtyCards());
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        // Forward to the public specialties catalog JSP view.
        request.getRequestDispatcher("/WEB-INF/views/specialties.jsp").forward(request, response);
    }
}
