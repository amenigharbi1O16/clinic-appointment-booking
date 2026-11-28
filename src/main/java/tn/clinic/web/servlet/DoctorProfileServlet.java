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
 * Displays a single active doctor's public profile and live Morning/Afternoon slot board.
 *
 * <p><b>MISSION:</b> Show doctor consultation duration, upcoming day tabs, and open vs. booked
 * intervals for public patients.<br>
 * <b>Flow:</b> GET resolves {@code id} via {@link DoctorService#findPublicDoctor} (404 if
 * inactive/missing) -> calls {@link SlotService#findSlotBoard} -> forwards to
 * {@code /WEB-INF/views/doctor-profile.jsp}.</p>
 */
@WebServlet("/doctor-profile")
public class DoctorProfileServlet extends HttpServlet {
    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Long doctorId = ClinicDates.parseOptionalId(request.getParameter("id"));
        if (doctorId == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        var doctor = doctorService.findPublicDoctor(doctorId);
        if (doctor == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate date = ClinicDates.parseDateOrDefault(request.getParameter("date"), today.plusDays(1));
        var board = slotService.findSlotBoard(doctorId, date);
        long openCount = board.stream().filter(SlotOption::available).count();

        request.setAttribute("doctor", doctor);
        request.setAttribute("doctorDescription", DoctorService.describeSpecialty(doctor.specialty()));
        request.setAttribute("date", date);
        request.setAttribute("dayTabs", ClinicDates.upcomingDays(today, date, 7));
        request.setAttribute("slotBoard", board);
        request.setAttribute("openCount", openCount);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor-profile.jsp").forward(request, response);
    }
}
