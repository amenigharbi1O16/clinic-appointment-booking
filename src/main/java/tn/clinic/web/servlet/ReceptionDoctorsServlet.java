package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.domain.ReceptionDoctorOverview;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.AvailabilityService;
import tn.clinic.service.ClinicConfig;
import tn.clinic.service.DoctorService;
import tn.clinic.service.SlotService;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Displays the Reception Portal doctor directory enriched with real database metrics.
 *
 * <p><b>MISSION:</b> Present every doctor (active and deactivated) with live availability windows,
 * today's open slot count, and today's {@code BOOKED} appointments.<br>
 * <b>Flow:</b> Loads {@code findAllDoctorsForReception}, queries {@link AvailabilityService},
 * {@link SlotService}, and {@link AppointmentService} per doctor -> forwards to
 * {@code reception/doctors.jsp}.</p>
 */
@WebServlet("/reception/doctors")
public class ReceptionDoctorsServlet extends HttpServlet {

    @Inject private DoctorService doctorService;
    @Inject private AvailabilityService availabilityService;
    @Inject private AppointmentService appointmentService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        LocalDate today = clinicConfig.now().toLocalDate();
        try {
            var profiles = doctorService.findAllDoctorsForReception(actor);
            List<ReceptionDoctorOverview> overviews = new ArrayList<>();
            for (var profile : profiles) {
                int availabilityCount = 0;
                int openSlotsCount = 0;
                if (profile.active()) {
                    try {
                        availabilityCount = availabilityService.periodsFor(actor, profile.doctorId(), today).size();
                        openSlotsCount = slotService.findOpenSlots(profile.doctorId(), today).size();
                    } catch (RuntimeException ignored) { /* Safely stay 0 if profile toggled concurrently. */ }
                }
                long appointmentsCount = appointmentService.scheduleFor(actor, profile.doctorId(), today).size();
                overviews.add(new ReceptionDoctorOverview(
                        profile, availabilityCount, appointmentsCount, openSlotsCount));
            }
            request.setAttribute("doctors", profiles);
            request.setAttribute("doctorOverviews", overviews);
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            request.setAttribute("doctors", List.of());
            request.setAttribute("doctorOverviews", List.of());
        }
        request.setAttribute("todayDate", today);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/reception/doctors.jsp").forward(request, response);
    }
}
