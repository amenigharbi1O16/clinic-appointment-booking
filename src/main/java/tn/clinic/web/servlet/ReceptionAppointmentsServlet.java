package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.domain.ScheduleEntry;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.DoctorService;
import tn.clinic.web.util.ClinicDates;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Flash;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/**
 * Lists and filters clinic-wide appointments for Reception staff.
 *
 * <p><b>MISSION:</b> Support filtering across doctor, date, status (including conflict and
 * rescheduled records), conflict-only queue, patient search, and time window.<br>
 * <b>Flow:</b> Parses filter params -> loads doctors and {@code receptionAppointments} ->
 * applies time-window filter -> forwards to {@code reception/appointments.jsp}.</p>
 */
@WebServlet("/reception/appointments")
public class ReceptionAppointmentsServlet extends HttpServlet {

    @Inject private AppointmentService appointmentService;
    @Inject private DoctorService doctorService;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        Long doctorId = ClinicDates.parseOptionalId(request.getParameter("doctorId"));
        LocalDate date = ClinicDates.parseOptionalDate(request.getParameter("date"));
        AppointmentStatus status = parseOptionalStatus(request.getParameter("status"));
        boolean followUpOnly = "true".equalsIgnoreCase(request.getParameter("followUpOnly"));
        String query = request.getParameter("q");
        String timeFilter = request.getParameter("timeFilter");
        if (timeFilter == null) {
            timeFilter = "";
        } else {
            timeFilter = timeFilter.trim();
        }
        try {
            request.setAttribute("doctors", doctorService.findAllDoctorsForReception(actor));
            String selectedWindow = timeFilter;
            List<ScheduleEntry> filtered = appointmentService.receptionAppointments(
                            actor, doctorId, date, status, followUpOnly, query)
                    .stream()
                    .filter(entry -> matchesTimeFilter(entry, selectedWindow))
                    .toList();
            request.setAttribute("appointments", filtered);
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            request.setAttribute("doctors", List.of());
            request.setAttribute("appointments", List.of());
        }
        request.setAttribute("selectedDoctorId", doctorId);
        request.setAttribute("selectedDate", date);
        request.setAttribute("selectedStatus", status == null ? "" : status.name());
        request.setAttribute("followUpOnly", followUpOnly);
        request.setAttribute("searchQuery", query == null ? "" : query.trim());
        request.setAttribute("timeFilter", timeFilter);
        request.setAttribute("message", Flash.consume(request, "cancelMessage"));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/reception/appointments.jsp").forward(request, response);
    }

    private boolean matchesTimeFilter(ScheduleEntry entry, String timeFilter) {
        if (timeFilter == null || timeFilter.isBlank()) {
            return true;
        }
        if ("morning".equalsIgnoreCase(timeFilter)) {
            return entry.startTime().getHour() < 12;
        }
        if ("afternoon".equalsIgnoreCase(timeFilter)) {
            return entry.startTime().getHour() >= 12;
        }
        return entry.startTime().toLocalTime().toString().startsWith(timeFilter);
    }

    private AppointmentStatus parseOptionalStatus(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : AppointmentStatus.valueOf(raw.trim());
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
