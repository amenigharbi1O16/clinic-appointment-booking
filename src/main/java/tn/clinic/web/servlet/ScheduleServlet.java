package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.model.Role;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.AvailabilityService;
import tn.clinic.service.ClinicConfig;
import tn.clinic.service.DoctorService;
import tn.clinic.service.SlotService;
import tn.clinic.web.util.ClinicDates;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Displays a doctor's live daily schedule, full visit timeline, availability windows, and
 * remaining open consultation slots for a chosen date.
 *
 * Route mappings:
 *   GET /doctor/schedule
 *   GET /reception/schedule
 *
 * Role & security rules:
 *   - Shared DOCTOR / RECEPTION routes guarded by {@link tn.clinic.web.filter.SecurityFilter}.
 *   - DOCTOR views only their own schedule (IDOR-checked by {@link AppointmentService} and
 *     {@link DoctorService#findOwnProfile}); RECEPTION chooses any doctor via {@code doctorId}.
 *
 * Collaborators:
 *   - Services & domain: {@link AppointmentService}, {@link AvailabilityService},
 *     {@link DoctorService}, {@link SlotService}, {@link ClinicConfig}, {@link Role}
 *   - Utilities: {@link ClinicDates}, {@link CsrfTokens}, {@link WebErrors}
 *   - Target JSP: {@code /WEB-INF/views/doctor/schedule.jsp}
 */
@WebServlet(urlPatterns = {"/doctor/schedule", "/reception/schedule"})
public class ScheduleServlet extends HttpServlet {
    @Inject private AppointmentService appointmentService;
    @Inject private AvailabilityService availabilityService;
    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Resolves the target date and doctor (enforcing self-ownership for {@code DOCTOR} and doctor
     * selection for {@code RECEPTION}), loads schedule/timeline/availability/open-slot data, and
     * forwards to {@code /WEB-INF/views/doctor/schedule.jsp}.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // Read authenticated actor, clinic today date, requested schedule date, and optional doctorId.
        Actor actor = (Actor) request.getAttribute("actor");
        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate date = ClinicDates.parseDateOrDefault(request.getParameter("date"), today);
        Long doctorId = ClinicDates.parseOptionalId(request.getParameter("doctorId"));

        // Populate the public doctor dropdown when accessed from the Reception portal.
        if (actor.role() == Role.RECEPTION) {
            request.setAttribute("doctors", doctorService.findPublicDoctors());
        }
        try {
            // Render empty collections until Reception chooses a doctor from the selector.
            if (actor.role() == Role.RECEPTION && doctorId == null) {
                request.setAttribute("entries", List.of());
                request.setAttribute("periods", List.of());
                request.setAttribute("openSlots", List.of());
                request.setAttribute("timeline", List.of());
            } else {
                // Load active BOOKED entries and full daily timeline (service enforces role/ownership).
                request.setAttribute("entries", appointmentService.scheduleFor(actor, doctorId, date));
                request.setAttribute("timeline", appointmentService.dailyTimeline(actor, doctorId, date));
                try {
                    // Gracefully degrade availability periods to empty if the doctor profile is inactive.
                    request.setAttribute("periods", availabilityService.periodsFor(actor, doctorId, date));
                } catch (RuntimeException ignored) {
                    request.setAttribute("periods", List.of());
                }
                // Resolve the effective doctor ID for open-slot lookup based on caller role.
                Long effectiveDoctorId = actor.role() == Role.DOCTOR
                        ? doctorService.findOwnProfile(actor, doctorId).doctorId()
                        : doctorId;
                try {
                    // Query remaining open slots for the effective doctor and selected date.
                    request.setAttribute("openSlots", slotService.findOpenSlots(effectiveDoctorId, date));
                } catch (RuntimeException ignored) {
                    request.setAttribute("openSlots", List.of());
                }
            }
        } catch (RuntimeException failure) {
            // Map authorization or lookup errors to an HTTP status and initialize safe empty lists.
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            request.setAttribute("entries", List.of());
            request.setAttribute("periods", List.of());
            request.setAttribute("openSlots", List.of());
            request.setAttribute("timeline", List.of());
        }
        // Bind date navigation links, day tabs, doctor filter, and CSRF token, then forward to JSP.
        request.setAttribute("date", date);
        request.setAttribute("todayDate", today);
        request.setAttribute("prevDate", date.minusDays(1));
        request.setAttribute("nextDate", date.plusDays(1));
        request.setAttribute("dayTabs", ClinicDates.upcomingDays(today, date, 7));
        request.setAttribute("doctorId", doctorId);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor/schedule.jsp").forward(request, response);
    }
}
