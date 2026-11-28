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
 * Displays the searchable public directory of active clinic doctors.
 *
 * <p><b>MISSION:</b> Filter active doctors dynamically by specialty, date, real slot availability,
 * and consultation duration.<br>
 * <b>Flow:</b> GET parses optional filters -> calls {@link SlotService#findDirectoryDoctors} and
 * {@link DoctorService#findPublicSpecialties()} -> forwards to {@code /WEB-INF/views/doctors.jsp}.</p>
 */
@WebServlet("/doctors")
public class DoctorListServlet extends HttpServlet {

    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        var errors = new HashMap<String, String>();
        String selectedSpecialty = request.getParameter("specialtyId");
        Long specialtyId = null;
        if (selectedSpecialty != null && !selectedSpecialty.isBlank()) {
            specialtyId = Forms.positiveLong(request, "specialtyId", "specialty", errors);
        }

        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate selectedDate = today.plusDays(1);
        String rawDate = request.getParameter("date");
        if (rawDate != null && !rawDate.isBlank()) {
            LocalDate parsed = ClinicDates.parseOptionalDate(rawDate);
            if (parsed == null) {
                errors.put("date", "Choose a valid date.");
            } else {
                selectedDate = parsed;
            }
        }

        boolean availableOnly = "true".equalsIgnoreCase(request.getParameter("availableOnly"));
        String durationFilter = request.getParameter("duration");
        if (durationFilter == null) {
            durationFilter = "";
        }

        if (!errors.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        }

        var directory = errors.isEmpty()
                ? slotService.findDirectoryDoctors(specialtyId, selectedDate, availableOnly, durationFilter)
                : java.util.List.<tn.clinic.domain.DoctorDirectoryItem>of();
        request.setAttribute("directoryDoctors", directory);
        request.setAttribute("doctors", errors.isEmpty()
                ? doctorService.findPublicDoctors(specialtyId)
                : java.util.List.of());
        request.setAttribute("specialties", doctorService.findPublicSpecialties());
        request.setAttribute("specialtyId", specialtyId);
        request.setAttribute("selectedDate", selectedDate);
        request.setAttribute("availableOnly", availableOnly);
        request.setAttribute("duration", durationFilter);
        request.setAttribute("dayTabs", ClinicDates.upcomingDays(today, selectedDate, 7));
        request.setAttribute("errors", errors);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctors.jsp").forward(request, response);
    }
}
