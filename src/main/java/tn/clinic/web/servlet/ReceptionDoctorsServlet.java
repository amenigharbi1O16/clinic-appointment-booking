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
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Displays the Reception Portal doctor directory enriched with real database metrics for today.
 *
 * Route mapping:
 *   GET /reception/doctors
 *
 * Role & security rules:
 *   - RECEPTION only (enforced by {@link tn.clinic.web.filter.SecurityFilter} on
 *     {@code /reception/*} and verified by {@link DoctorService#findAllDoctorsForReception},
 *     {@link AvailabilityService}, and {@link AppointmentService}).
 *
 * Collaborators:
 *   - Services & domain: {@link DoctorService}, {@link AvailabilityService},
 *     {@link AppointmentService}, {@link SlotService}, {@link ClinicConfig},
 *     {@link ReceptionDoctorOverview}
 *   - Utilities: {@link CsrfTokens}, {@link WebErrors}
 *   - Target JSP: {@code /WEB-INF/views/reception/doctors.jsp}
 */
@WebServlet("/reception/doctors")
public class ReceptionDoctorsServlet extends HttpServlet {

    @Inject private DoctorService doctorService;
    @Inject private AvailabilityService availabilityService;
    @Inject private AppointmentService appointmentService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Loads all active and deactivated doctors, computes today's availability period, open slot,
     * and {@code BOOKED} appointment counts per doctor, and forwards to
     * {@code /WEB-INF/views/reception/doctors.jsp}.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Resolve the Reception actor and current clinic date.
        Actor actor = (Actor) request.getAttribute("actor");
        LocalDate today = clinicConfig.now().toLocalDate();
        try {
            // Fetch all doctor profiles (both active and inactive) visible to Reception staff.
            var profiles = doctorService.findAllDoctorsForReception(actor);
            List<ReceptionDoctorOverview> overviews = new ArrayList<>();
            // Aggregate live daily availability, open slot, and booked visit metrics per doctor.
            for (var profile : profiles) {
                int availabilityCount = 0;
                int openSlotsCount = 0;
                // Only active doctors have bookable availability windows and open consultation slots.
                if (profile.active()) {
                    try {
                        availabilityCount = availabilityService.periodsFor(actor, profile.doctorId(), today).size();
                        openSlotsCount = slotService.findOpenSlots(profile.doctorId(), today).size();
                    } catch (RuntimeException ignored) { /* Safely stay 0 if profile toggled concurrently. */ }
                }
                // Count today's active BOOKED appointments regardless of whether the doctor was later deactivated.
                long appointmentsCount = appointmentService.scheduleFor(actor, profile.doctorId(), today).size();
                overviews.add(new ReceptionDoctorOverview(
                        profile, availabilityCount, appointmentsCount, openSlotsCount));
            }
            request.setAttribute("doctors", profiles);
            request.setAttribute("doctorOverviews", overviews);
        } catch (RuntimeException failure) {
            // Map authorization or query errors to an HTTP status and provide safe empty lists.
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            request.setAttribute("doctors", List.of());
            request.setAttribute("doctorOverviews", List.of());
        }
        // Bind today's date and CSRF token before forwarding to the Reception doctor directory JSP.
        request.setAttribute("todayDate", today);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/reception/doctors.jsp").forward(request, response);
    }
}
