package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.ClinicConfig;
import tn.clinic.service.DoctorService;
import tn.clinic.service.SlotService;
import tn.clinic.web.util.ClinicDates;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Serves the authenticated Doctor Portal dashboard using live service statistics.
 *
 * <p><b>MISSION:</b> Give each signed-in doctor an overview of today's bookings, upcoming visits,
 * active availability conflicts needing Reception action, and open slots.<br>
 * <b>Flow:</b> Verifies own doctor profile -> queries {@code doctorDashboard}, today's
 * {@code scheduleFor}, {@code dailyTimeline}, and {@code findOpenSlots} -> forwards to
 * {@code doctor/dashboard.jsp}.</p>
 */
@WebServlet("/doctor/dashboard")
public class DoctorDashboardServlet extends HttpServlet {

    @Inject private AppointmentService appointmentService;
    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        LocalDateTime now = clinicConfig.now();
        LocalDate today = now.toLocalDate();
        try {
            var profile = doctorService.findOwnProfile(actor, null);
            request.setAttribute("profile", profile);
            request.setAttribute("stats", appointmentService.doctorDashboard(actor));
            request.setAttribute("todayEntries", appointmentService.scheduleFor(actor, null, today));
            request.setAttribute("timeline", appointmentService.dailyTimeline(actor, null, today));
            request.setAttribute("openSlotsTodayCount",
                    profile.active() ? slotService.findOpenSlots(profile.doctorId(), today).size() : 0);
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            request.setAttribute("todayEntries", List.of());
            request.setAttribute("timeline", List.of());
            request.setAttribute("openSlotsTodayCount", 0);
        }
        request.setAttribute("greeting", ClinicDates.greetingPrefix(now));
        request.setAttribute("todayDate", today);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor/dashboard.jsp").forward(request, response);
    }
}
