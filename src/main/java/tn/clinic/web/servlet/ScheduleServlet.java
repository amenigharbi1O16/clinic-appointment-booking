package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.DoctorService;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.time.LocalDate;

/** Displays the doctor's own schedule or a selected doctor's schedule to reception. */
@WebServlet(urlPatterns = {"/doctor/schedule", "/reception/schedule"})
public class ScheduleServlet extends HttpServlet {
    @Inject private AppointmentService appointmentService;
    @Inject private DoctorService doctorService;
    @Inject private tn.clinic.service.ClinicConfig clinicConfig;

    /** Loads DTO rows through the service, which repeats role and profile-ownership checks. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        LocalDate date;
        try { date = LocalDate.parse(request.getParameter("date")); }
        catch (RuntimeException exception) { date = clinicConfig.now().toLocalDate(); }
        Long doctorId = null;
        try { doctorId = Long.valueOf(request.getParameter("doctorId")); }
        catch (RuntimeException ignored) { /* The service resolves a doctor actor to their own profile. */ }
        try {
            request.setAttribute("entries", appointmentService.scheduleFor(actor, doctorId, date));
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            request.setAttribute("entries", java.util.List.of());
        }
        if (actor.role().name().equals("RECEPTION")) request.setAttribute("doctors", doctorService.findPublicDoctors());
        request.setAttribute("date", date);
        request.setAttribute("doctorId", doctorId);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor/schedule.jsp").forward(request, response);
    }
}
