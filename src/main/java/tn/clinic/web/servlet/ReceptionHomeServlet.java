package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Flash;

import java.io.IOException;

/** Shows appointments that need a reception decision after availability or doctor changes. */
@WebServlet("/reception/home")
public class ReceptionHomeServlet extends HttpServlet {
    @Inject private AppointmentService appointmentService;

    /** Loads the protected follow-up list and consumes any one-time action message. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        request.setAttribute("followUps", appointmentService.receptionFollowUps(actor));
        request.setAttribute("message", Flash.consume(request, "cancelMessage"));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/reception/home.jsp").forward(request, response);
    }
}
