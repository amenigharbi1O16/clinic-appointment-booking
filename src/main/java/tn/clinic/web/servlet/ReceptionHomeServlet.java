package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.ClinicConfig;
import tn.clinic.service.UserService;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Flash;

import java.io.IOException;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Serves the Reception operational dashboard backed strictly by live database metrics.
 *
 * Route mapping:
 *   GET /reception/home
 *
 * Role & security rules:
 *   - RECEPTION only (enforced by {@link tn.clinic.web.filter.SecurityFilter} on
 *     {@code /reception/*} and independently checked by {@link AppointmentService} and
 *     {@link UserService}).
 *
 * Collaborators:
 *   - Services & domain: {@link AppointmentService}, {@link UserService}, {@link ClinicConfig},
 *     {@link AppointmentStatus}
 *   - Sibling workflows: {@link CancelServlet} ({@code /reception/cancel}) via {@code cancelMessage} flash
 *   - Utilities: {@link CsrfTokens}, {@link Flash}
 *   - Target JSP: {@code /WEB-INF/views/reception/home.jsp}
 */
@WebServlet("/reception/home")
public class ReceptionHomeServlet extends HttpServlet {
    @Inject private AppointmentService appointmentService;
    @Inject private UserService userService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Queries live Reception dashboard KPIs, total staff count, conflicted follow-up queue,
     * and today's {@code BOOKED} appointments, then forwards to {@code /WEB-INF/views/reception/home.jsp}.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // Resolve the Reception actor and current clinic date.
        Actor actor = (Actor) request.getAttribute("actor");
        var today = clinicConfig.now().toLocalDate();
        // Load clinic-wide KPIs, registered staff count, RECEPTION_ACTION_REQUIRED conflicts, and today's BOOKED rows.
        request.setAttribute("stats", appointmentService.receptionDashboard(actor));
        request.setAttribute("registeredStaffCount", userService.listStaff(actor).size());
        request.setAttribute("followUps", appointmentService.receptionFollowUps(actor));
        request.setAttribute("todayAppointments", appointmentService.receptionAppointments(
                actor, null, today, AppointmentStatus.BOOKED, false, null));
        // Bind today's date, consume any PRG cancel flash banner, ensure CSRF token, and forward to JSP.
        request.setAttribute("todayDate", today);
        request.setAttribute("message", Flash.consume(request, "cancelMessage"));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/reception/home.jsp").forward(request, response);
    }
}
