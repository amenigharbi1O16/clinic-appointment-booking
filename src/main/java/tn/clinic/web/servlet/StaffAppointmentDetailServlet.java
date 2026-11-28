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
import tn.clinic.web.util.Forms;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.util.HashMap;

/**
 * Displays one appointment's detail page for its owning doctor or reception staff.
 *
 * <p><b>MISSION:</b> Show complete visit details, conflict status, and any rescheduled replacement
 * link along with Reception cancel/reschedule controls.<br>
 * <b>Flow:</b> Validates positive {@code id} -> loads {@link AppointmentService#getAppointmentDetail}
 * (enforcing ownership/role) -> forwards to {@code staff/appointment-detail.jsp}.</p>
 */
@WebServlet(urlPatterns = {"/doctor/appointment", "/reception/appointment"})
public class StaffAppointmentDetailServlet extends HttpServlet {

    @Inject private AppointmentService appointmentService;

    /** Loads the appointment detail after service-level role and ownership validation. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        var errors = new HashMap<String, String>();
        Long appointmentId = Forms.positiveLong(request, "id", "appointment", errors);
        if (appointmentId == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try {
            request.setAttribute("detail", appointmentService.getAppointmentDetail(actor, appointmentId));
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
        }
        request.setAttribute("message", Flash.consume(request, "cancelMessage"));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/staff/appointment-detail.jsp").forward(request, response);
    }
}
