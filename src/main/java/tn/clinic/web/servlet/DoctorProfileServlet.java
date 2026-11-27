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

/** Shows the public profile summary for one active doctor. */
@WebServlet("/doctor-profile")
public class DoctorProfileServlet extends HttpServlet {
    @Inject
    private DoctorService doctorService;

    /** Resolves an active public doctor and responds with a clean 404 for malformed or missing IDs. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Long doctorId;
        try {
            doctorId = Long.parseLong(request.getParameter("id"));
            if (doctorId <= 0) throw new NumberFormatException("ID must be positive");
        } catch (NumberFormatException | NullPointerException exception) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        var doctor = doctorService.findPublicDoctor(doctorId);
        if (doctor == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        request.setAttribute("doctor", doctor);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor-profile.jsp").forward(request, response);
    }
}
