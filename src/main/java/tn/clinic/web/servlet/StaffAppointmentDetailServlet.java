package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.domain.AppointmentDetail;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.ClinicConfig;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Flash;
import tn.clinic.web.util.Forms;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.util.HashMap;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Displays one appointment's complete detail page for its owning doctor or Reception staff.
 *
 * Route mappings:
 *   GET /doctor/appointment?id={appointmentId}
 *   GET /reception/appointment?id={appointmentId}
 *
 * Role & security rules:
 *   - Shared DOCTOR / RECEPTION routes guarded by {@link tn.clinic.web.filter.SecurityFilter}.
 *   - {@link AppointmentService#getAppointmentDetail} enforces ownership so DOCTOR may only
 *     view appointments assigned to their own profile while RECEPTION may view any visit.
 *
 * Collaborators:
 *   - Services & domain: {@link AppointmentService}, {@link ClinicConfig}, {@link AppointmentDetail}
 *   - Sibling actions: {@link ReceptionRescheduleServlet} ({@code /reception/reschedule}),
 *     {@link CancelServlet} ({@code /reception/cancel}) via {@code cancelMessage} flash
 *   - Utilities: {@link CsrfTokens}, {@link Flash}, {@link Forms}, {@link WebErrors}
 *   - Target JSP: {@code /WEB-INF/views/staff/appointment-detail.jsp}
 */
@WebServlet(urlPatterns = {"/doctor/appointment", "/reception/appointment"})
public class StaffAppointmentDetailServlet extends HttpServlet {

    @Inject private AppointmentService appointmentService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Validates the {@code id} query parameter, loads {@link AppointmentDetail} under role and
     * ownership checks, evaluates the passed-appointment guard, and forwards to
     * {@code /WEB-INF/views/staff/appointment-detail.jsp}.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Resolve the authenticated actor and parse the required positive appointment ID.
        Actor actor = (Actor) request.getAttribute("actor");
        var errors = new HashMap<String, String>();
        Long appointmentId = Forms.positiveLong(request, "id", "appointment", errors);
        // Reject missing or non-positive appointment IDs immediately with HTTP 404.
        if (appointmentId == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try {
            // Load full appointment details while enforcing doctor ownership or Reception role.
            AppointmentDetail detail = appointmentService.getAppointmentDetail(actor, appointmentId);
            request.setAttribute("detail", detail);
            // Passed-appointment guard: disable mutation controls once the slot start time is no longer in the future.
            request.setAttribute("passed", detail != null && !detail.startTime().isAfter(clinicConfig.now()));
        } catch (RuntimeException failure) {
            // Map authorization or missing-record exceptions to HTTP 403/404 and an error message.
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
        }
        // Consume any PRG reschedule/cancel flash confirmation, ensure CSRF token, and forward to JSP.
        request.setAttribute("message", Flash.consume(request, "cancelMessage"));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/staff/appointment-detail.jsp").forward(request, response);
    }
}
