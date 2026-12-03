package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.service.ClinicConfig;
import tn.clinic.service.DoctorService;
import tn.clinic.service.SlotService;
import tn.clinic.web.util.CsrfTokens;

import java.io.IOException;
import java.time.LocalDate;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Serves the public Clinic Appointment Booking landing page populated with live database-driven
 * doctor, specialty, and next-day slot-availability catalogs without requiring a patient account.
 *
 * Route mapping:
 *   - {@code GET /} (welcome-file {@code home} in {@code WEB-INF/web.xml}) and {@code GET /home}
 *
 * Collaborators:
 *   - Services: {@link DoctorService}, {@link SlotService}, {@link ClinicConfig}
 *   - Utilities: {@link CsrfTokens}
 *   - Rendered view: {@code /WEB-INF/views/home.jsp}
 */
@WebServlet(urlPatterns = {"", "/home"})
public class HomeServlet extends HttpServlet {

    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Loads active public doctors, specialty cards, tomorrow's directory availability, and a
     * session anti-CSRF token, then forwards to {@code /WEB-INF/views/home.jsp}.
     *
     * @param request  incoming HTTP GET request
     * @param response outgoing HTTP response
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Use clinic-local tomorrow as the default quick-search target date.
        LocalDate tomorrow = clinicConfig.now().toLocalDate().plusDays(1);
        // Fetch live catalog cards and next-day availability counts from transactional services.
        var doctors = doctorService.findPublicDoctors();
        var specialtyCards = doctorService.findPublicSpecialtyCards();
        var directoryDoctors = slotService.findDirectoryDoctors(null, tomorrow, false, null);

        // Bind catalog lists, counts, default date, and CSRF token for JSP rendering.
        request.setAttribute("doctors", doctors);
        request.setAttribute("directoryDoctors", directoryDoctors);
        request.setAttribute("specialtyCards", specialtyCards);
        request.setAttribute("specialties", doctorService.findPublicSpecialties());
        request.setAttribute("doctorCount", doctors.size());
        request.setAttribute("specialtyCount", specialtyCards.size());
        request.setAttribute("tomorrowDate", tomorrow);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        // Forward to the public home JSP view.
        request.getRequestDispatcher("/WEB-INF/views/home.jsp").forward(request, response);
    }
}
