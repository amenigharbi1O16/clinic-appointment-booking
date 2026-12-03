package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.domain.AvailabilityPeriod;
import tn.clinic.model.Role;
import tn.clinic.security.Actor;
import tn.clinic.service.AvailabilityService;
import tn.clinic.service.ClinicConfig;
import tn.clinic.service.DoctorService;
import tn.clinic.web.util.ClinicDates;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Flash;
import tn.clinic.web.util.Forms;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Dual-portal controller letting doctors manage their own availability windows and Reception
 * staff manage availability windows for any active doctor without hiding booking conflicts.
 *
 * Route mappings:
 *   GET/POST /doctor/availability
 *   GET/POST /reception/availability
 *
 * Role & security rules:
 *   - Shared DOCTOR / RECEPTION routes guarded by {@link tn.clinic.web.filter.SecurityFilter}.
 *   - DOCTOR may view/mutate only their own availability; RECEPTION must choose a target
 *     {@code doctorId} and may manage any active doctor via {@link AvailabilityService}.
 *   - Uncovered future bookings caused by edits/removals are flagged as
 *     {@code RECEPTION_ACTION_REQUIRED} rather than silently deleted.
 *
 * Collaborators:
 *   - Services & domain: {@link AvailabilityService}, {@link DoctorService}, {@link ClinicConfig},
 *     {@link AvailabilityPeriod}, {@link Role}
 *   - Utilities: {@link ClinicDates}, {@link CsrfTokens}, {@link Flash}, {@link Forms}, {@link WebErrors}
 *   - Target JSP: {@code /WEB-INF/views/doctor/availability.jsp}
 */
@WebServlet(urlPatterns = {"/doctor/availability", "/reception/availability"})
public class AvailabilityServlet extends HttpServlet {
    @Inject private AvailabilityService availabilityService;
    @Inject private DoctorService doctorService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Loads the selected date's availability periods, upcoming windows, optional edit target,
     * and (for Reception) the active doctor selector, then forwards to {@code doctor/availability.jsp}.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // Resolve actor, optional doctor/edit IDs, and target date (defaulting to tomorrow).
        Actor actor = (Actor) request.getAttribute("actor");
        var errors = new HashMap<String, String>();
        Long doctorId = ClinicDates.parseOptionalId(request.getParameter("doctorId"));
        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate date = ClinicDates.parseDateOrDefault(request.getParameter("date"), today.plusDays(1));
        Long editId = ClinicDates.parseOptionalId(request.getParameter("editId"));

        // Bind navigation tabs, consume any PRG flash message, and populate availability lists.
        request.setAttribute("date", date);
        request.setAttribute("doctorId", doctorId);
        request.setAttribute("dayTabs", ClinicDates.upcomingDays(today, date, 7));
        request.setAttribute("message", Flash.consume(request, "availabilityMessage"));
        populatePageData(request, response, actor, doctorId, date, editId, errors);
        // Bind accumulated errors and CSRF token before forwarding to the availability editor view.
        request.setAttribute("errors", errors);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor/availability.jsp").forward(request, response);
    }

    /**
     * Handles {@code add}, {@code edit}, and {@code remove} availability period actions, executing
     * a 302 PRG redirect on success or re-rendering with HTTP 400 / mapped error status on failure.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // Determine role-scoped redirect base and parse submitted date/doctor context.
        Actor actor = (Actor) request.getAttribute("actor");
        String base = actor.role() == Role.RECEPTION ? "/reception/availability" : "/doctor/availability";
        var errors = new HashMap<String, String>();
        Long doctorId = ClinicDates.parseOptionalId(request.getParameter("doctorId"));
        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate selectedDate = ClinicDates.parseDateOrDefault(request.getParameter("date"), today.plusDays(1));
        LocalDate redirectDate = selectedDate;
        Long editSlotId = null;

        try {
            // Dispatch availability mutation based on the submitted operation parameter.
            String operation = request.getParameter("operation");
            if ("add".equals(operation)) {
                // Parse start/end times and verify Reception selected a doctor before adding a period.
                LocalDateTime start = parseBoundaryTime(request, selectedDate, "startTime", "startClock", errors);
                LocalDateTime end = parseBoundaryTime(request, selectedDate, "endTime", "endClock", errors);
                if (actor.role() == Role.RECEPTION && doctorId == null) {
                    errors.put("doctorId", "Choose a doctor.");
                }
                if (errors.isEmpty()) {
                    availabilityService.addPeriod(actor, doctorId, start, end);
                    redirectDate = start.toLocalDate();
                    Flash.put(request, "availabilityMessage", "Availability period added successfully.");
                }
            } else if ("edit".equals(operation)) {
                // Validate target period ID and updated window boundaries before applying the edit.
                editSlotId = Forms.positiveLong(request, "slotId", "period", errors);
                LocalDateTime start = parseBoundaryTime(request, selectedDate, "startTime", "startClock", errors);
                LocalDateTime end = parseBoundaryTime(request, selectedDate, "endTime", "endClock", errors);
                if (errors.isEmpty() && editSlotId != null) {
                    availabilityService.updatePeriod(actor, editSlotId, start, end);
                    redirectDate = start.toLocalDate();
                    Flash.put(request, "availabilityMessage", "Availability period updated successfully.");
                }
            } else if ("remove".equals(operation)) {
                // Validate target period ID and delegate removal (flags affected future bookings as conflicts).
                Long slotId = Forms.positiveLong(request, "slotId", "period", errors);
                if (slotId != null) {
                    availabilityService.removePeriod(actor, slotId);
                    Flash.put(request, "availabilityMessage", "Availability period removed.");
                }
            } else {
                // Reject unknown or missing operation values with a field-level validation error.
                errors.put("operation", "Choose a supported availability action.");
            }
            // PRG redirect back to the selected date (and selected doctorId for Reception) on clean success.
            if (errors.isEmpty()) {
                String redirectUrl = request.getContextPath() + base + "?date=" + redirectDate
                        + (actor.role() == Role.RECEPTION && doctorId != null ? "&doctorId=" + doctorId : "");
                response.sendRedirect(redirectUrl);
                return;
            }
            // Mark form validation failures with HTTP 400 Bad Request before re-rendering.
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        } catch (RuntimeException failure) {
            // Surface service-layer domain/authorization failures as a page-level error with mapped status.
            errors.put("page", WebErrors.message(failure));
            response.setStatus(WebErrors.status(failure));
        }
        // Preserve sticky form inputs, reload period lists, and forward back to the editor view.
        request.setAttribute("errors", errors);
        request.setAttribute("startClock", request.getParameter("startClock"));
        request.setAttribute("endClock", request.getParameter("endClock"));
        request.setAttribute("startTime", request.getParameter("startTime"));
        request.setAttribute("endTime", request.getParameter("endTime"));
        request.setAttribute("date", selectedDate);
        request.setAttribute("doctorId", doctorId);
        request.setAttribute("dayTabs", ClinicDates.upcomingDays(today, selectedDate, 7));
        populatePageData(request, response, actor, doctorId, selectedDate, editSlotId, errors);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor/availability.jsp").forward(request, response);
    }

    /**
     * Populates active doctor options (for Reception), daily and upcoming {@link AvailabilityPeriod}
     * lists, and any selected {@code editSlot} record onto the request model.
     */
    private void populatePageData(
            HttpServletRequest request,
            HttpServletResponse response,
            Actor actor,
            Long doctorId,
            LocalDate date,
            Long editId,
            Map<String, String> errors) {
        // Reception needs the active public doctor selector to pick whose availability to manage.
        if (actor.role() == Role.RECEPTION) {
            request.setAttribute("doctors", doctorService.findPublicDoctors());
        }
        try {
            // Wait until Reception selects a doctor before querying availability windows.
            if (actor.role() == Role.RECEPTION && doctorId == null) {
                request.setAttribute("periods", List.of());
                request.setAttribute("upcomingPeriods", List.of());
            } else {
                // Load selected-day windows and upcoming windows under service ownership/role validation.
                List<AvailabilityPeriod> periods = availabilityService.periodsFor(actor, doctorId, date);
                List<AvailabilityPeriod> upcoming = availabilityService.upcomingPeriodsFor(actor, doctorId);
                request.setAttribute("periods", periods);
                request.setAttribute("upcomingPeriods", upcoming);
                // Resolve the period currently opened for inline editing from today's or upcoming rows.
                if (editId != null) {
                    AvailabilityPeriod matched = periods.stream().filter(p -> p.id().equals(editId)).findFirst()
                            .orElseGet(() -> upcoming.stream().filter(p -> p.id().equals(editId)).findFirst().orElse(null));
                    request.setAttribute("editSlot", matched);
                }
            }
        } catch (RuntimeException failure) {
            // Fall back to empty period lists and preserve any prior 4xx status set by doPost.
            request.setAttribute("periods", List.of());
            request.setAttribute("upcomingPeriods", List.of());
            errors.putIfAbsent("page", WebErrors.message(failure));
            if (response.getStatus() == HttpServletResponse.SC_OK) {
                response.setStatus(WebErrors.status(failure));
            }
        }
    }

    /**
     * Parses a window boundary timestamp, preferring {@code HH:mm} clock input combined with the
     * selected {@code date} and falling back to an ISO {@link LocalDateTime} parameter.
     */
    private LocalDateTime parseBoundaryTime(
            HttpServletRequest request,
            LocalDate date,
            String isoParam,
            String clockParam,
            Map<String, String> errors) {
        // Prefer the clock time input when provided by the HTML time picker.
        String clockText = request.getParameter(clockParam);
        if (clockText != null && !clockText.isBlank()) {
            try {
                return LocalDateTime.of(date, LocalTime.parse(clockText.trim()));
            } catch (RuntimeException exception) {
                errors.put(isoParam, "Choose a valid " + (isoParam.equals("startTime") ? "start" : "end") + " time.");
                return null;
            }
        }
        // Fall back to full ISO LocalDateTime input when no clock string was submitted.
        String isoText = request.getParameter(isoParam);
        try {
            return LocalDateTime.parse(isoText == null ? "" : isoText.trim());
        } catch (RuntimeException exception) {
            errors.put(isoParam, "Choose a valid " + (isoParam.equals("startTime") ? "start" : "end") + " time.");
            return null;
        }
    }
}
