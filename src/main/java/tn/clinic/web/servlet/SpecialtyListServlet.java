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

/** Lists specialties that currently have at least one active public doctor. */
@WebServlet("/specialties")
public class SpecialtyListServlet extends HttpServlet {
    @Inject
    private DoctorService doctorService;

    /** Loads the public specialty summaries and forwards them to the view. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("specialties", doctorService.findPublicSpecialties());
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/specialties.jsp").forward(request, response);
    }
}
