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

/**
 * Serves the public appointment lookup-and-cancel flow and Reception follow-up cancellation action.
 *
 * <p><b>MISSION:</b> Show real-time appointment status (including conflict follow-up and
 * rescheduled status) and perform database-backed cancellation.<br>
 * <b>Flow:</b> GET calls {@link AppointmentService#lookupForCancellation(String)} and renders
 * {@code cancel.jsp} -> POST routes Reception calls to {@code cancelForReception} or public calls
 * to {@code cancel} (rejecting {@code RESCHEDULED} or cutoff-violating bookings with HTTP 409) ->
 * PRG redirect to dashboard or {@code /cancel/done}.</p>
 */
@WebServlet(urlPatterns = {"/cancel", "/reception/cancel"})
public class CancelServlet extends HttpServlet {

    @Inject private AppointmentService appointmentService;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String code = request.getParameter("code");
        boolean reception = request.getServletPath().startsWith("/reception/");
        if (code != null && !code.isBlank()) {
            try {
                request.setAttribute("preview", appointmentService.lookupForCancellation(code));
            } catch (RuntimeException failure) {
                response.setStatus(WebErrors.status(failure));
                request.setAttribute("error", WebErrors.message(failure));
            }
        }
        request.setAttribute("code", code == null ? "" : code.trim());
        request.setAttribute("receptionAction", reception);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/cancel.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String code = request.getParameter("code");
        boolean reception = request.getServletPath().startsWith("/reception/");
        try {
            if (reception) {
                Object candidate = request.getAttribute("actor");
                appointmentService.cancelForReception(candidate instanceof Actor actor ? actor : null, code);
                Flash.put(request, "cancelMessage", "Appointment cancelled successfully by Reception.");
                String returnTo = request.getParameter("returnTo");
                String destination = "appointments".equals(returnTo)
                        ? "/reception/appointments"
                        : "/reception/home";
                response.sendRedirect(request.getContextPath() + destination);
            } else {
                appointmentService.cancel(code);
                Flash.put(request, "cancelMessage", "Appointment cancelled successfully.");
                response.sendRedirect(request.getContextPath() + "/cancel/done");
            }
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            if (code != null && !code.isBlank()) {
                try {
                    request.setAttribute("preview", appointmentService.lookupForCancellation(code));
                } catch (RuntimeException ignored) { /* Primary failure message takes precedence. */ }
            }
            request.setAttribute("code", code == null ? "" : code.trim());
            request.setAttribute("receptionAction", reception);
            request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
            request.getRequestDispatcher("/WEB-INF/views/cancel.jsp").forward(request, response);
        }
    }
}
