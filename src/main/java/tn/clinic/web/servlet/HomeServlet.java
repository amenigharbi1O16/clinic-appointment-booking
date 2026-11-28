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
 * Serves the public Clinic Appointment Booking home page with live database-driven catalogs.
 *
 * <p><b>MISSION:</b> Present hero quick-booking search, How It Works onboarding, specialties, and
 * active doctors without requiring a patient account.<br>
 * <b>Flow:</b> GET loads {@link DoctorService#findPublicDoctors()},
 * {@link DoctorService#findPublicSpecialtyCards()}, and {@link SlotService#findDirectoryDoctors} ->
 * forwards to {@code /WEB-INF/views/home.jsp}.</p>
 */
@WebServlet(urlPatterns = {"", "/home"})
public class HomeServlet extends HttpServlet {

    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        LocalDate tomorrow = clinicConfig.now().toLocalDate().plusDays(1);
        var doctors = doctorService.findPublicDoctors();
        var specialtyCards = doctorService.findPublicSpecialtyCards();
        var directoryDoctors = slotService.findDirectoryDoctors(null, tomorrow, false, null);

        request.setAttribute("doctors", doctors);
        request.setAttribute("directoryDoctors", directoryDoctors);
        request.setAttribute("specialtyCards", specialtyCards);
        request.setAttribute("specialties", doctorService.findPublicSpecialties());
        request.setAttribute("doctorCount", doctors.size());
        request.setAttribute("specialtyCount", specialtyCards.size());
        request.setAttribute("tomorrowDate", tomorrow);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/home.jsp").forward(request, response);
    }
}
