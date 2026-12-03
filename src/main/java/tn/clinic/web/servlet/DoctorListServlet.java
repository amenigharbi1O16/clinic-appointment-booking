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
import tn.clinic.web.util.ClinicDates;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Forms;

import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Displays the searchable public directory of active clinic doctors filtered by specialty,
 * clinic-local date, live slot availability, and consultation duration.
 *
 * Route mapping:
 *   - {@code GET /doctors}
 *
 * Collaborators:
 *   - Services: {@link DoctorService}, {@link SlotService}, {@link ClinicConfig}
 *   - Utilities: {@link ClinicDates}, {@link CsrfTokens}, {@link Forms}
 *   - Rendered view: {@code /WEB-INF/views/doctors.jsp}
 */
@WebServlet("/doctors")
public class DoctorListServlet extends HttpServlet {

    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Parses optional query filters ({@code specialtyId}, {@code date}, {@code availableOnly},
     * {@code duration}), computes live directory results when parameters are valid (or sets HTTP
     * 400 with field errors), and forwards to {@code /WEB-INF/views/doctors.jsp}.
     *
     * @param request  incoming HTTP GET request with optional directory filter parameters
     * @param response outgoing HTTP response
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        var errors = new HashMap<String, String>();
        // Parse optional positive specialtyId filter; invalid non-numeric values record a field error.
        String selectedSpecialty = request.getParameter("specialtyId");
        Long specialtyId = null;
        if (selectedSpecialty != null && !selectedSpecialty.isBlank()) {
            specialtyId = Forms.positiveLong(request, "specialtyId", "specialty", errors);
        }

        // Default target date to clinic-local tomorrow unless a valid ISO date query parameter is provided.
        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate selectedDate = today.plusDays(1);
        String rawDate = request.getParameter("date");
        if (rawDate != null && !rawDate.isBlank()) {
            LocalDate parsed = ClinicDates.parseOptionalDate(rawDate);
            // Record controlled validation error instead of silently ignoring malformed dates.
            if (parsed == null) {
                errors.put("date", "Choose a valid date.");
            } else {
                selectedDate = parsed;
            }
        }

        // Parse availability toggle and optional consultation-duration filter.
        boolean availableOnly = "true".equalsIgnoreCase(request.getParameter("availableOnly"));
        String durationFilter = request.getParameter("duration");
        if (durationFilter == null) {
            durationFilter = "";
        }

        // Return 400 Bad Request when any filter parameter fails validation, while still rendering the page.
        if (!errors.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        }

        // Query live doctor directory and summary list only when query parameters passed validation.
        var directory = errors.isEmpty()
                ? slotService.findDirectoryDoctors(specialtyId, selectedDate, availableOnly, durationFilter)
                : java.util.List.<tn.clinic.domain.DoctorDirectoryItem>of();
        request.setAttribute("directoryDoctors", directory);
        request.setAttribute("doctors", errors.isEmpty()
                ? doctorService.findPublicDoctors(specialtyId)
                : java.util.List.of());
        // Bind specialty options, active filters, 7-day date tabs, validation errors, and CSRF token.
        request.setAttribute("specialties", doctorService.findPublicSpecialties());
        request.setAttribute("specialtyId", specialtyId);
        request.setAttribute("selectedDate", selectedDate);
        request.setAttribute("availableOnly", availableOnly);
        request.setAttribute("duration", durationFilter);
        request.setAttribute("dayTabs", ClinicDates.upcomingDays(today, selectedDate, 7));
        request.setAttribute("errors", errors);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        // Forward to the public doctor directory JSP view.
        request.getRequestDispatcher("/WEB-INF/views/doctors.jsp").forward(request, response);
    }
}
