package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.domain.CancellationPreview;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.ClinicConfig;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Flash;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Serves both the public bearer-code appointment lookup/cancellation flow and the authenticated
 * Reception follow-up cancellation action. Shows real-time appointment status (including
 * {@code BOOKED}, {@code RECEPTION_ACTION_REQUIRED}, {@code CANCELLED}, {@code COMPLETED}, and
 * {@code RESCHEDULED}) and performs atomic cancellation through {@link AppointmentService}.
 *
 * Route mapping:
 *   - Public patient flow: {@code GET /cancel?code=...}, {@code POST /cancel} -> PRG to {@code /cancel/done}
 *   - Reception desk flow (guarded as {@code RECEPTION} by {@link tn.clinic.web.filter.SecurityFilter}):
 *     {@code GET /reception/cancel?code=...}, {@code POST /reception/cancel} -> PRG to
 *     {@code /reception/appointments} or {@code /reception/home}
 *
 * Collaborators:
 *   - Services & security: {@link AppointmentService}, {@link ClinicConfig}, {@link Actor}
 *   - Utilities: {@link CsrfTokens}, {@link Flash}, {@link WebErrors}
 *   - Rendered view & PRG targets: {@code /WEB-INF/views/cancel.jsp}, {@code /cancel/done}
 *     ({@link CancelDoneServlet}), {@code /reception/appointments}, {@code /reception/home}
 */
@WebServlet(urlPatterns = {"/cancel", "/reception/cancel"})
public class CancelServlet extends HttpServlet {

    @Inject private AppointmentService appointmentService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Looks up an optional bearer cancellation {@code code} via
     * {@link AppointmentService#lookupForCancellation(String)}, computes Reception cancellability,
     * and forwards to {@code /WEB-INF/views/cancel.jsp}.
     *
     * @param request  incoming HTTP GET request with optional {@code code} parameter
     * @param response outgoing HTTP response
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String code = request.getParameter("code");
        // Detect whether the caller accessed the staff-only /reception/cancel route.
        boolean reception = request.getServletPath().startsWith("/reception/");
        CancellationPreview preview = null;
        // Look up live appointment status only when a non-blank cancellation code was entered.
        if (code != null && !code.isBlank()) {
            try {
                preview = appointmentService.lookupForCancellation(code);
                request.setAttribute("preview", preview);
            } catch (RuntimeException failure) {
                // Map unknown/invalid code exceptions to HTTP status (e.g. 404/400) and safe error text.
                response.setStatus(WebErrors.status(failure));
                request.setAttribute("error", WebErrors.message(failure));
            }
        }
        // Bind cancellability flag, trimmed code, portal flag, and CSRF token for JSP rendering.
        request.setAttribute("receptionCancellable", isReceptionCancellable(preview));
        request.setAttribute("code", code == null ? "" : code.trim());
        request.setAttribute("receptionAction", reception);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        // Forward to the shared lookup-and-cancel JSP view.
        request.getRequestDispatcher("/WEB-INF/views/cancel.jsp").forward(request, response);
    }

    /**
     * Executes cancellation through {@link AppointmentService#cancelForReception} (for
     * {@code /reception/cancel}) or {@link AppointmentService#cancel} (for {@code /cancel}), stores
     * a confirmation flash notice, and redirects PRG; on cutoff/status errors (such as HTTP 409 for
     * {@code RESCHEDULED}, past, or cutoff-violating bookings), re-renders {@code cancel.jsp}.
     *
     * @param request  incoming HTTP POST request (CSRF-verified by {@link tn.clinic.web.filter.CsrfFilter})
     * @param response outgoing HTTP response
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String code = request.getParameter("code");
        boolean reception = request.getServletPath().startsWith("/reception/");
        try {
            // Branch between staff-authorized Reception cancellation and anonymous patient cancellation.
            if (reception) {
                Object candidate = request.getAttribute("actor");
                appointmentService.cancelForReception(candidate instanceof Actor actor ? actor : null, code);
                // Store single-use confirmation message and return to the requested Reception screen.
                Flash.put(request, "cancelMessage", "Appointment cancelled successfully by Reception.");
                String returnTo = request.getParameter("returnTo");
                String destination = "appointments".equals(returnTo)
                        ? "/reception/appointments"
                        : "/reception/home";
                response.sendRedirect(request.getContextPath() + destination);
            } else {
                // Public cancellation enforces the clinic cutoff window and rejects RESCHEDULED/past items.
                appointmentService.cancel(code);
                Flash.put(request, "cancelMessage", "Appointment cancelled successfully.");
                response.sendRedirect(request.getContextPath() + "/cancel/done");
            }
        } catch (RuntimeException failure) {
            // Translate cutoff, status-conflict (409), or missing-code (404) errors onto the form.
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            CancellationPreview preview = null;
            // Reload live preview when possible so the user sees why cancellation was blocked.
            if (code != null && !code.isBlank()) {
                try {
                    preview = appointmentService.lookupForCancellation(code);
                    request.setAttribute("preview", preview);
                } catch (RuntimeException ignored) { /* Primary failure message takes precedence. */ }
            }
            request.setAttribute("receptionCancellable", isReceptionCancellable(preview));
            request.setAttribute("code", code == null ? "" : code.trim());
            request.setAttribute("receptionAction", reception);
            request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
            // Forward back to cancel.jsp with preserved preview and controlled error alert.
            request.getRequestDispatcher("/WEB-INF/views/cancel.jsp").forward(request, response);
        }
    }

    /**
     * Checks whether Reception can cancel the previewed appointment (future start time and status
     * {@code BOOKED} or {@code RECEPTION_ACTION_REQUIRED}).
     *
     * @param preview appointment status preview returned by {@link AppointmentService#lookupForCancellation}
     * @return {@code true} when Reception follow-up cancellation is permitted
     */
    private boolean isReceptionCancellable(CancellationPreview preview) {
        return preview != null
                && (preview.status() == AppointmentStatus.BOOKED
                || preview.status() == AppointmentStatus.RECEPTION_ACTION_REQUIRED)
                && preview.startTime().isAfter(clinicConfig.now());
    }
}
