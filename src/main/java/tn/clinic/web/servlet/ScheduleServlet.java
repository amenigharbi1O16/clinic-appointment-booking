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
 * Displays a doctor's active daily timeline, booked visits, availability periods, and open slots.
 *
 * <p><b>MISSION:</b> Show an always up-to-date schedule excluding cancelled, superseded, and
 * conflicted appointments from active {@code BOOKED} rows.<br>
 * <b>Flow:</b> Resolves actor ownership -> loads {@code scheduleFor} ({@code BOOKED} only),
 * {@code dailyTimeline}, {@code periodsFor}, and {@code findOpenSlots} -> forwards to
 * {@code staff/schedule.jsp}.</p>
 */
@WebServlet(urlPatterns = {"/doctor/schedule", "/reception/schedule"})
public class ScheduleServlet extends HttpServlet {
    @Inject private AppointmentService appointmentService;
    @Inject private AvailabilityService availabilityService;
    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate date = ClinicDates.parseDateOrDefault(request.getParameter("date"), today);
        Long doctorId = ClinicDates.parseOptionalId(request.getParameter("doctorId"));

        if (actor.role() == Role.RECEPTION) {
            request.setAttribute("doctors", doctorService.findPublicDoctors());
        }
        try {
            if (actor.role() == Role.RECEPTION && doctorId == null) {
                request.setAttribute("entries", List.of());
                request.setAttribute("periods", List.of());
                request.setAttribute("openSlots", List.of());
                request.setAttribute("timeline", List.of());
            } else {
                request.setAttribute("entries", appointmentService.scheduleFor(actor, doctorId, date));
                request.setAttribute("timeline", appointmentService.dailyTimeline(actor, doctorId, date));
                try {
                    request.setAttribute("periods", availabilityService.periodsFor(actor, doctorId, date));
                } catch (RuntimeException ignored) {
                    request.setAttribute("periods", List.of());
                }
                Long effectiveDoctorId = actor.role() == Role.DOCTOR
                        ? doctorService.findOwnProfile(actor, doctorId).doctorId()
                        : doctorId;
                try {
                    request.setAttribute("openSlots", slotService.findOpenSlots(effectiveDoctorId, date));
                } catch (RuntimeException ignored) {
                    request.setAttribute("openSlots", List.of());
                }
            }
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            request.setAttribute("entries", List.of());
            request.setAttribute("periods", List.of());
            request.setAttribute("openSlots", List.of());
            request.setAttribute("timeline", List.of());
        }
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
