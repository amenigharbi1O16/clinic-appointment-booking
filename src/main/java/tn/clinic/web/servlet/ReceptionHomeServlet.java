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
 * Serves the Reception operational dashboard backed strictly by live database metrics.
 *
 * <p><b>MISSION:</b> Surface clinic totals, appointments in {@code RECEPTION_ACTION_REQUIRED},
 * active staff count, and today's {@code BOOKED} schedule.<br>
 * <b>Flow:</b> Loads {@code receptionDashboard}, {@code listStaff}, {@code receptionFollowUps},
 * and today's {@code BOOKED} rows -> forwards to {@code reception/home.jsp}.</p>
 */
@WebServlet("/reception/home")
public class ReceptionHomeServlet extends HttpServlet {
    @Inject private AppointmentService appointmentService;
    @Inject private UserService userService;
    @Inject private ClinicConfig clinicConfig;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        var today = clinicConfig.now().toLocalDate();
        request.setAttribute("stats", appointmentService.receptionDashboard(actor));
        request.setAttribute("registeredStaffCount", userService.listStaff(actor).size());
        request.setAttribute("followUps", appointmentService.receptionFollowUps(actor));
        request.setAttribute("todayAppointments", appointmentService.receptionAppointments(
                actor, null, today, AppointmentStatus.BOOKED, false, null));
        request.setAttribute("todayDate", today);
        request.setAttribute("message", Flash.consume(request, "cancelMessage"));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/reception/home.jsp").forward(request, response);
    }
}
