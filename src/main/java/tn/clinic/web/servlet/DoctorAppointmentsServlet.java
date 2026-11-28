package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/**
 * Lists the signed-in doctor's own appointments with optional date and status filtering.
 *
 * <p><b>MISSION:</b> Let doctors inspect booked, conflicted, rescheduled, and cancelled visits for
 * their own profile without exposing other doctors' records.<br>
 * <b>Flow:</b> Parses optional filter params -> calls
 * {@link AppointmentService#doctorAppointments} (service enforces self-ownership) -> forwards to
 * {@code doctor/appointments.jsp}.</p>
 */
@WebServlet("/doctor/appointments")
public class DoctorAppointmentsServlet extends HttpServlet {

    @Inject private AppointmentService appointmentService;

    /** Loads the doctor's own appointments while enforcing server-side ownership checks. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        Long requestedDoctorId = parseOptionalId(request.getParameter("doctorId"));
        LocalDate date = parseOptionalDate(request.getParameter("date"));
        AppointmentStatus status = parseOptionalStatus(request.getParameter("status"));
        try {
            request.setAttribute("appointments",
                    appointmentService.doctorAppointments(actor, requestedDoctorId, date, status));
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            request.setAttribute("appointments", List.of());
        }
        request.setAttribute("selectedDate", date);
        request.setAttribute("selectedStatus", status == null ? "" : status.name());
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor/appointments.jsp").forward(request, response);
    }

    /** Parses optional doctorId solely to pass through to service ownership enforcement. */
    private Long parseOptionalId(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : Long.valueOf(raw.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /** Parses an optional ISO date filter, returning null when absent or invalid. */
    private LocalDate parseOptionalDate(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : LocalDate.parse(raw.trim());
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /** Parses an optional appointment status filter against the real enum values. */
    private AppointmentStatus parseOptionalStatus(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : AppointmentStatus.valueOf(raw.trim());
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
