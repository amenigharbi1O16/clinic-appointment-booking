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
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Lists the signed-in doctor's own appointments with optional date and status filters.
 *
 * Route mapping:
 *   GET /doctor/appointments
 *
 * Role & security rules:
 *   - DOCTOR only (enforced by {@link tn.clinic.web.filter.SecurityFilter} on {@code /doctor/*}).
 *   - Passes any optional {@code doctorId} parameter to {@link AppointmentService#doctorAppointments}
 *     so service ownership checks block cross-doctor inspection.
 *
 * Collaborators:
 *   - Services & domain: {@link AppointmentService}, {@link AppointmentStatus}
 *   - Utilities: {@link CsrfTokens}, {@link WebErrors}
 *   - Target JSP: {@code /WEB-INF/views/doctor/appointments.jsp}
 */
@WebServlet("/doctor/appointments")
public class DoctorAppointmentsServlet extends HttpServlet {

    @Inject private AppointmentService appointmentService;

    /**
     * Parses optional date and status filters, loads the doctor's matching appointments under
     * service-side ownership enforcement, and forwards to {@code /WEB-INF/views/doctor/appointments.jsp}.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Extract the authenticated actor and parse optional IDOR-checked doctorId plus date/status filter params.
        Actor actor = (Actor) request.getAttribute("actor");
        Long requestedDoctorId = parseOptionalId(request.getParameter("doctorId"));
        LocalDate date = parseOptionalDate(request.getParameter("date"));
        AppointmentStatus status = parseOptionalStatus(request.getParameter("status"));
        try {
            // Delegate filtering and self-ownership verification to AppointmentService.
            request.setAttribute("appointments",
                    appointmentService.doctorAppointments(actor, requestedDoctorId, date, status));
        } catch (RuntimeException failure) {
            // Propagate mapped HTTP status (e.g., 403 on foreign doctorId) and supply an empty list to the JSP.
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            request.setAttribute("appointments", List.of());
        }
        // Preserve active filter state and bind CSRF token before forwarding to the appointments view.
        request.setAttribute("selectedDate", date);
        request.setAttribute("selectedStatus", status == null ? "" : status.name());
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor/appointments.jsp").forward(request, response);
    }

    /**
     * Parses an optional {@code doctorId} query parameter solely so service ownership validation
     * can reject tampering with another doctor's identifier.
     */
    private Long parseOptionalId(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : Long.valueOf(raw.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /**
     * Parses an optional ISO-8601 date filter ({@code yyyy-MM-dd}), returning {@code null} when
     * absent or unparseable.
     */
    private LocalDate parseOptionalDate(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : LocalDate.parse(raw.trim());
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /**
     * Parses an optional {@link AppointmentStatus} filter against valid enum constants, returning
     * {@code null} when absent or unrecognized.
     */
    private AppointmentStatus parseOptionalStatus(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : AppointmentStatus.valueOf(raw.trim());
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
