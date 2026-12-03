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
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Serves the authenticated Doctor Portal dashboard backed by live database statistics.
 *
 * Route mapping:
 *   GET /doctor/dashboard
 *
 * Role & security rules:
 *   - DOCTOR only (enforced by {@link tn.clinic.web.filter.SecurityFilter} on {@code /doctor/*}).
 *   - Service calls validate self-ownership via {@link DoctorService#findOwnProfile} and
 *     {@link AppointmentService} actor checks so doctors only see their own metrics.
 *
 * Collaborators:
 *   - Services: {@link AppointmentService}, {@link DoctorService}, {@link SlotService}, {@link ClinicConfig}
 *   - Utilities: {@link ClinicDates}, {@link CsrfTokens}, {@link WebErrors}
 *   - Target JSP: {@code /WEB-INF/views/doctor/dashboard.jsp}
 */
@WebServlet("/doctor/dashboard")
public class DoctorDashboardServlet extends HttpServlet {

    @Inject private AppointmentService appointmentService;
    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Loads the signed-in doctor's profile, KPI summary, today's schedule entries, timeline,
     * and open-slot count, then forwards to {@code /WEB-INF/views/doctor/dashboard.jsp}.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Resolve the authenticated staff actor injected by SecurityFilter and current clinic clock.
        Actor actor = (Actor) request.getAttribute("actor");
        LocalDateTime now = clinicConfig.now();
        LocalDate today = now.toLocalDate();
        try {
            // Verify own doctor profile and fetch live dashboard KPIs and today's visit lists.
            var profile = doctorService.findOwnProfile(actor, null);
            request.setAttribute("profile", profile);
            request.setAttribute("stats", appointmentService.doctorDashboard(actor));
            request.setAttribute("todayEntries", appointmentService.scheduleFor(actor, null, today));
            request.setAttribute("timeline", appointmentService.dailyTimeline(actor, null, today));
            // Only query open slots when the doctor account is active; deactivated profiles have zero bookable slots.
            request.setAttribute("openSlotsTodayCount",
                    profile.active() ? slotService.findOpenSlots(profile.doctorId(), today).size() : 0);
        } catch (RuntimeException failure) {
            // Map authorization or domain errors to an HTTP status and provide safe empty collections for JSP rendering.
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            request.setAttribute("todayEntries", List.of());
            request.setAttribute("timeline", List.of());
            request.setAttribute("openSlotsTodayCount", 0);
        }
        // Bind time-of-day greeting, current clinic date, and session CSRF token before forwarding to the dashboard view.
        request.setAttribute("greeting", ClinicDates.greetingPrefix(now));
        request.setAttribute("todayDate", today);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor/dashboard.jsp").forward(request, response);
    }
}
