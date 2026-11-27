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
import tn.clinic.web.util.WebErrors;

import java.io.IOException;

/** Serves the public patient cancellation flow and reception follow-up cancellation action. */
@WebServlet(urlPatterns = {"/cancel", "/reception/cancel"})
public class CancelServlet extends HttpServlet {

    @Inject private AppointmentService appointmentService;

    /** Displays a code form for a patient or a small confirmation form for reception. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setAttribute("code", request.getParameter("code"));
        request.setAttribute("receptionAction", request.getServletPath().startsWith("/reception/"));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/cancel.jsp").forward(request, response);
    }

    /** Applies the right service rule, then redirects so a browser refresh cannot repeat a POST. */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String code = request.getParameter("code");
        boolean reception = request.getServletPath().startsWith("/reception/");
        try {
            if (reception) {
                Object candidate = request.getAttribute("actor");
                appointmentService.cancelForReception(candidate instanceof Actor actor ? actor : null, code);
                Flash.put(request, "cancelMessage", "Reception cancelled the flagged appointment.");
                response.sendRedirect(request.getContextPath() + "/reception/home");
            } else {
                appointmentService.cancel(code);
                Flash.put(request, "cancelMessage", "The appointment was cancelled.");
                response.sendRedirect(request.getContextPath() + "/cancel/done");
            }
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            request.setAttribute("code", code);
            request.setAttribute("receptionAction", reception);
            request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
            request.getRequestDispatcher("/WEB-INF/views/cancel.jsp").forward(request, response);
        }
    }
}
