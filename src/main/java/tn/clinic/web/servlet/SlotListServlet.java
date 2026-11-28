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
 * Renders the clinic's interactive slot discovery page grouped into Morning and Afternoon blocks.
 *
 * <p><b>MISSION:</b> Let anonymous patients pick a specialty, active doctor, and date and select
 * only non-conflicting future {@code BOOKED}-free slots.<br>
 * <b>Flow:</b> GET resolves specialty/doctor/date -> loads {@link SlotService#findSlotBoard} ->
 * forwards to {@code /WEB-INF/views/slots.jsp}.</p>
 */
@WebServlet("/slots")
public class SlotListServlet extends HttpServlet {

    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        var errors = new HashMap<String, String>();
        String rawSpecialtyId = request.getParameter("specialtyId");
        Long specialtyId = null;
        if (rawSpecialtyId != null && !rawSpecialtyId.isBlank()) {
            specialtyId = Forms.positiveLong(request, "specialtyId", "specialty", errors);
        }

        String rawDoctorId = request.getParameter("doctorId");
        Long doctorId = null;
        if (rawDoctorId != null && !rawDoctorId.isBlank()) {
            doctorId = Forms.positiveLong(request, "doctorId", "doctor", errors);
        }

        LocalDate today = clinicConfig.now().toLocalDate();
        String dateText = request.getParameter("date");
        LocalDate date;
        try {
            date = dateText == null || dateText.isBlank()
                    ? today.plusDays(1)
                    : LocalDate.parse(dateText.trim());
        } catch (RuntimeException exception) {
            date = null;
            errors.put("date", "Choose a valid date.");
        }

        String period = request.getParameter("period");
        if (period == null) {
            period = "";
        }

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
        if (!errors.isEmpty() && response.getStatus() == HttpServletResponse.SC_OK) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        }
        if (doctorId != null && date != null && errors.isEmpty()) {
            try {
                var fullBoard = slotService.findSlotBoard(doctorId, date);
                String activePeriod = period;
                List<SlotOption> displayed = fullBoard.stream()
                        .filter(slot -> matchesPeriod(slot, activePeriod))
                        .toList();
                request.setAttribute("slots", slotService.findOpenSlots(doctorId, date));
                request.setAttribute("slotBoard", displayed);
                request.setAttribute("openCount", displayed.stream().filter(SlotOption::available).count());
            } catch (RuntimeException failure) {
                errors.put("page", WebErrors.message(failure));
                response.setStatus(WebErrors.status(failure));
                request.setAttribute("errors", errors);
            }
        }
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/slots.jsp").forward(request, response);
    }

    private boolean matchesPeriod(SlotOption slot, String period) {
        if ("morning".equalsIgnoreCase(period)) {
            return slot.startTime().getHour() < 12;
        }
        if ("afternoon".equalsIgnoreCase(period)) {
            return slot.startTime().getHour() >= 12;
        }
        return true;
    }
}
