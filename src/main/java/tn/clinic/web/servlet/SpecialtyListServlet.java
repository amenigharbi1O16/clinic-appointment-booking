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
 * Lists medical specialties that have at least one active public doctor.
 *
 * <p><b>MISSION:</b> Help anonymous patients discover specialties and active doctor counts backed
 * directly by database queries.<br>
 * <b>Flow:</b> GET calls {@link DoctorService#findPublicSpecialtyCards()} -> forwards to
 * {@code /WEB-INF/views/specialties.jsp}.</p>
 */
@WebServlet("/specialties")
public class SpecialtyListServlet extends HttpServlet {
    @Inject
    private DoctorService doctorService;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("specialtyCards", doctorService.findPublicSpecialtyCards());
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/specialties.jsp").forward(request, response);
    }
}
