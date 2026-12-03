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
import tn.clinic.service.ClinicConfig;
import tn.clinic.service.DoctorService;
import tn.clinic.web.util.ClinicDates;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Flash;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Lists and filters clinic-wide appointments for Reception staff across doctors, dates,
 * lifecycle statuses, conflict follow-ups, patient search queries, and time-of-day windows.
 *
 * Route mapping:
 *   GET /reception/appointments
 *
 * Role & security rules:
 *   - RECEPTION only (enforced by {@link tn.clinic.web.filter.SecurityFilter} on
 *     {@code /reception/*} and verified by {@link AppointmentService} and {@link DoctorService}).
 *
 * Collaborators:
 *   - Services & domain: {@link AppointmentService}, {@link DoctorService}, {@link ClinicConfig},
 *     {@link ScheduleEntry}, {@link AppointmentStatus}
 *   - Sibling workflows: {@link ReceptionRescheduleServlet} ({@code /reception/reschedule}),
 *     {@link CancelServlet} ({@code /reception/cancel}) via {@code cancelMessage} flash
 *   - Utilities: {@link ClinicDates}, {@link CsrfTokens}, {@link Flash}, {@link WebErrors}
 *   - Target JSP: {@code /WEB-INF/views/reception/appointments.jsp}
 */
@WebServlet("/reception/appointments")
public class ReceptionAppointmentsServlet extends HttpServlet {

    @Inject private AppointmentService appointmentService;
    @Inject private DoctorService doctorService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Parses multi-criteria query filters, loads clinic appointments and per-row reschedulability
     * flags, and forwards to {@code /WEB-INF/views/reception/appointments.jsp}.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Parse all query-string filters for doctor, date, status, follow-up flag, patient text, and time window.
        Actor actor = (Actor) request.getAttribute("actor");
        Long doctorId = ClinicDates.parseOptionalId(request.getParameter("doctorId"));
        LocalDate date = ClinicDates.parseOptionalDate(request.getParameter("date"));
        AppointmentStatus status = parseOptionalStatus(request.getParameter("status"));
        boolean followUpOnly = "true".equalsIgnoreCase(request.getParameter("followUpOnly"));
        String query = request.getParameter("q");
        String timeFilter = request.getParameter("timeFilter");
        // Normalize null or padded timeFilter values before matching and echoing to the JSP.
        if (timeFilter == null) {
            timeFilter = "";
        } else {
            timeFilter = timeFilter.trim();
        }
        try {
            // Load all doctors (including inactive ones) for filter dropdown and query matching appointments.
            request.setAttribute("doctors", doctorService.findAllDoctorsForReception(actor));
            String selectedWindow = timeFilter;
            List<ScheduleEntry> filtered = appointmentService.receptionAppointments(
                            actor, doctorId, date, status, followUpOnly, query)
                    .stream()
                    .filter(entry -> matchesTimeFilter(entry, selectedWindow))
                    .toList();
            // Evaluate passed-appointment and status guards per row so the UI disables reschedule on past/terminal rows.
            LocalDateTime now = clinicConfig.now();
            Map<Long, Boolean> reschedulableById = new HashMap<>();
            for (ScheduleEntry entry : filtered) {
                reschedulableById.put(
                        entry.appointmentId(),
                        entry.startTime().isAfter(now)
                                && (entry.status() == AppointmentStatus.BOOKED
                                || entry.status() == AppointmentStatus.RECEPTION_ACTION_REQUIRED));
            }
            request.setAttribute("appointments", filtered);
            request.setAttribute("reschedulableById", reschedulableById);
        } catch (RuntimeException failure) {
            // Map authorization/lookup failures to an HTTP status and initialize empty collections for safe rendering.
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            request.setAttribute("doctors", List.of());
            request.setAttribute("appointments", List.of());
            request.setAttribute("reschedulableById", Map.of());
        }
        // Bind sticky filter controls, consume cancel/reschedule flash banner, ensure CSRF token, and forward.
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

    /**
     * Evaluates whether an appointment start time falls within the selected {@code timeFilter}
     * ({@code morning} before 12:00, {@code afternoon} 12:00+, or an {@code HH:mm} prefix).
     */
    private boolean matchesTimeFilter(ScheduleEntry entry, String timeFilter) {
        // Blank filter matches every appointment time.
        if (timeFilter == null || timeFilter.isBlank()) {
            return true;
        }
        // Match morning appointments starting strictly before noon.
        if ("morning".equalsIgnoreCase(timeFilter)) {
            return entry.startTime().getHour() < 12;
        }
        // Match afternoon appointments starting at or after noon.
        if ("afternoon".equalsIgnoreCase(timeFilter)) {
            return entry.startTime().getHour() >= 12;
        }
        // Otherwise treat the filter as a start-time prefix (e.g., "09:30" or "14:").
        return entry.startTime().toLocalTime().toString().startsWith(timeFilter);
    }

    /**
     * Parses an optional {@link AppointmentStatus} filter parameter, returning {@code null} when
     * blank or not a valid enum constant.
     */
    private AppointmentStatus parseOptionalStatus(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : AppointmentStatus.valueOf(raw.trim());
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
