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
import tn.clinic.web.util.Flash;
import tn.clinic.web.util.Forms;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Renders the clinic's interactive public slot-discovery page grouped into Morning and Afternoon
 * blocks so anonymous patients can pick a specialty, active doctor, and date and click only
 * non-conflicting future open slots.
 *
 * Route mapping:
 *   - {@code GET /slots} (optional filters: {@code specialtyId}, {@code doctorId}, {@code date},
 *     {@code period=morning|afternoon})
 *
 * Collaborators:
 *   - Services: {@link DoctorService}, {@link SlotService}, {@link ClinicConfig}
 *   - Utilities: {@link ClinicDates}, {@link CsrfTokens}, {@link Flash}, {@link Forms}, {@link WebErrors}
 *   - Rendered view: {@code /WEB-INF/views/slots.jsp}
 */
@WebServlet("/slots")
public class SlotListServlet extends HttpServlet {

    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Validates optional specialty/doctor/date/period query filters, consumes any PRG flash notice
     * from {@link BookingServlet}, loads live slot availability when a doctor and date are chosen,
     * and forwards to {@code /WEB-INF/views/slots.jsp}.
     *
     * @param request  incoming HTTP GET request
     * @param response outgoing HTTP response
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        var errors = new HashMap<String, String>();
        // Parse optional specialtyId filter when non-blank.
        String rawSpecialtyId = request.getParameter("specialtyId");
        Long specialtyId = null;
        if (rawSpecialtyId != null && !rawSpecialtyId.isBlank()) {
            specialtyId = Forms.positiveLong(request, "specialtyId", "specialty", errors);
        }

        // Parse optional doctorId filter when non-blank.
        String rawDoctorId = request.getParameter("doctorId");
        Long doctorId = null;
        if (rawDoctorId != null && !rawDoctorId.isBlank()) {
            doctorId = Forms.positiveLong(request, "doctorId", "doctor", errors);
        }

        // Parse optional ISO date parameter, defaulting to clinic-local tomorrow when omitted.
        LocalDate today = clinicConfig.now().toLocalDate();
        String dateText = request.getParameter("date");
        LocalDate date;
        try {
            date = dateText == null || dateText.isBlank()
                    ? today.plusDays(1)
                    : LocalDate.parse(dateText.trim());
        } catch (RuntimeException exception) {
            // Capture malformed date as a controlled field error rather than a 500 error.
            date = null;
            errors.put("date", "Choose a valid date.");
        }

        // Read optional period tab filter ("morning", "afternoon", or empty for all).
        String period = request.getParameter("period");
        if (period == null) {
            period = "";
        }

        // Bind dropdown catalogs, selected filter state, 7-day strip, and any PRG flash notice from /book.
        request.setAttribute("specialties", doctorService.findPublicSpecialties());
        request.setAttribute("specialtyId", specialtyId);
        request.setAttribute("doctors", doctorService.findPublicDoctors(specialtyId));
        request.setAttribute("doctorId", doctorId);
        request.setAttribute("selectedDoctor", doctorId == null ? null : doctorService.findPublicDoctor(doctorId));
        request.setAttribute("date", date);
        request.setAttribute("period", period);
        request.setAttribute("dayTabs", ClinicDates.upcomingDays(today, date == null ? today.plusDays(1) : date, 7));
        request.setAttribute("notice", Flash.consume(request, "slotNotice"));
        request.setAttribute("errors", errors);
        // Set HTTP 400 when filter parsing failed before querying slot data.
        if (!errors.isEmpty() && response.getStatus() == HttpServletResponse.SC_OK) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        }
        // Only query live slots when both doctorId and date are valid and no parameter errors exist.
        if (doctorId != null && date != null && errors.isEmpty()) {
            try {
                // Fetch full slot board, apply morning/afternoon filter, and expose open-slot count.
                var fullBoard = slotService.findSlotBoard(doctorId, date);
                String activePeriod = period;
                List<SlotOption> displayed = fullBoard.stream()
                        .filter(slot -> matchesPeriod(slot, activePeriod))
                        .toList();
                request.setAttribute("slots", slotService.findOpenSlots(doctorId, date));
                request.setAttribute("slotBoard", displayed);
                request.setAttribute("openCount", displayed.stream().filter(SlotOption::available).count());
            } catch (RuntimeException failure) {
                // Translate domain exceptions (such as inactive/unknown doctor) to controlled status + error.
                errors.put("page", WebErrors.message(failure));
                response.setStatus(WebErrors.status(failure));
                request.setAttribute("errors", errors);
            }
        }
        // Ensure CSRF token and forward to the interactive slot-picker JSP view.
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/slots.jsp").forward(request, response);
    }

    /**
     * Filters slot options by time-of-day window ({@code "morning"} before 12:00,
     * {@code "afternoon"} at or after 12:00, or all slots when blank).
     *
     * @param slot   candidate slot option
     * @param period requested period query parameter
     * @return {@code true} if the slot belongs to the selected period filter
     */
    private boolean matchesPeriod(SlotOption slot, String period) {
        // Morning block runs prior to 12:00 clinic time.
        if ("morning".equalsIgnoreCase(period)) {
            return slot.startTime().getHour() < 12;
        }
        // Afternoon block starts at 12:00 clinic time.
        if ("afternoon".equalsIgnoreCase(period)) {
            return slot.startTime().getHour() >= 12;
        }
        // Unfiltered view returns both morning and afternoon slots.
        return true;
    }
}
