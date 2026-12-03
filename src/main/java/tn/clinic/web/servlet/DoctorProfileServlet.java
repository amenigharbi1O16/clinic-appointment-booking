package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.domain.SlotOption;
import tn.clinic.service.ClinicConfig;
import tn.clinic.service.DoctorService;
import tn.clinic.service.SlotService;
import tn.clinic.web.util.ClinicDates;
import tn.clinic.web.util.CsrfTokens;

import java.io.IOException;
import java.time.LocalDate;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Displays a single active doctor's public profile, consultation duration, specialty overview,
 * and live Morning/Afternoon slot availability board for a chosen clinic date.
 *
 * Route mapping:
 *   - {@code GET /doctor-profile?id={doctorId}&date={YYYY-MM-DD}}
 *
 * Collaborators:
 *   - Services: {@link DoctorService}, {@link SlotService}, {@link ClinicConfig}
 *   - Utilities: {@link ClinicDates}, {@link CsrfTokens}
 *   - Rendered view: {@code /WEB-INF/views/doctor-profile.jsp} (or HTTP 404 via {@code 404.jsp})
 */
@WebServlet("/doctor-profile")
public class DoctorProfileServlet extends HttpServlet {
    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Resolves an active public doctor by {@code id}, computes the live slot board for the
     * requested or default tomorrow date, and forwards to {@code /WEB-INF/views/doctor-profile.jsp}.
     * Sends HTTP 404 if {@code id} is missing, non-positive, unknown, or belongs to an inactive doctor.
     *
     * @param request  incoming HTTP GET request with {@code id} and optional {@code date}
     * @param response outgoing HTTP response
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Parse required positive doctor ID; reject missing or malformed IDs with HTTP 404.
        Long doctorId = ClinicDates.parseOptionalId(request.getParameter("id"));
        if (doctorId == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        // Only active public doctors may be viewed on the public profile route.
        var doctor = doctorService.findPublicDoctor(doctorId);
        if (doctor == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        // Resolve clinic-local today and target date (defaulting to tomorrow when omitted/invalid).
        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate date = ClinicDates.parseDateOrDefault(request.getParameter("date"), today.plusDays(1));
        // Compute live open/booked slot board and count remaining bookable intervals.
        var board = slotService.findSlotBoard(doctorId, date);
        long openCount = board.stream().filter(SlotOption::available).count();

        // Bind doctor metadata, 7-day strip, slot board, open count, and CSRF token for the view.
        request.setAttribute("doctor", doctor);
        request.setAttribute("doctorDescription", DoctorService.describeSpecialty(doctor.specialty()));
        request.setAttribute("date", date);
        request.setAttribute("dayTabs", ClinicDates.upcomingDays(today, date, 7));
        request.setAttribute("slotBoard", board);
        request.setAttribute("openCount", openCount);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        // Forward to the public doctor profile JSP view.
        request.getRequestDispatcher("/WEB-INF/views/doctor-profile.jsp").forward(request, response);
    }
}
