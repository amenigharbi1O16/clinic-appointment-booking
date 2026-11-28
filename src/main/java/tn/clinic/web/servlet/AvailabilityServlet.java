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
 * Lets doctors manage their own availability windows and reception manage any active doctor.
 *
 * <p><b>MISSION:</b> Render the availability editor and apply create/update/remove changes without
 * masking conflicting bookings.<br>
 * <b>Flow:</b> GET loads {@code doctor}, existing {@link AvailabilityPeriod} rows, and open slots
 * for the selected date -> POST dispatches {@code create}/{@code update}/{@code delete} into
 * {@link AvailabilityService}, which flags uncovered future bookings as
 * {@code RECEPTION_ACTION_REQUIRED} -> redirects PRG back to the date view.</p>
 */
@WebServlet(urlPatterns = {"/doctor/availability", "/reception/availability"})
public class AvailabilityServlet extends HttpServlet {
    @Inject private AvailabilityService availabilityService;
    @Inject private DoctorService doctorService;
    @Inject private ClinicConfig clinicConfig;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        var errors = new HashMap<String, String>();
        Long doctorId = ClinicDates.parseOptionalId(request.getParameter("doctorId"));
        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate date = ClinicDates.parseDateOrDefault(request.getParameter("date"), today.plusDays(1));
        Long editId = ClinicDates.parseOptionalId(request.getParameter("editId"));

        request.setAttribute("date", date);
        request.setAttribute("doctorId", doctorId);
        request.setAttribute("dayTabs", ClinicDates.upcomingDays(today, date, 7));
        request.setAttribute("message", Flash.consume(request, "availabilityMessage"));
        populatePageData(request, response, actor, doctorId, date, editId, errors);
        request.setAttribute("errors", errors);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor/availability.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        String base = actor.role() == Role.RECEPTION ? "/reception/availability" : "/doctor/availability";
        var errors = new HashMap<String, String>();
        Long doctorId = ClinicDates.parseOptionalId(request.getParameter("doctorId"));
        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate selectedDate = ClinicDates.parseDateOrDefault(request.getParameter("date"), today.plusDays(1));
        LocalDate redirectDate = selectedDate;
        Long editSlotId = null;

        try {
            String operation = request.getParameter("operation");
            if ("add".equals(operation)) {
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
                editSlotId = Forms.positiveLong(request, "slotId", "period", errors);
                LocalDateTime start = parseBoundaryTime(request, selectedDate, "startTime", "startClock", errors);
                LocalDateTime end = parseBoundaryTime(request, selectedDate, "endTime", "endClock", errors);
                if (errors.isEmpty() && editSlotId != null) {
                    availabilityService.updatePeriod(actor, editSlotId, start, end);
                    redirectDate = start.toLocalDate();
                    Flash.put(request, "availabilityMessage", "Availability period updated successfully.");
                }
            } else if ("remove".equals(operation)) {
                Long slotId = Forms.positiveLong(request, "slotId", "period", errors);
                if (slotId != null) {
                    availabilityService.removePeriod(actor, slotId);
                    Flash.put(request, "availabilityMessage", "Availability period removed.");
                }
            } else {
                errors.put("operation", "Choose a supported availability action.");
            }
            if (errors.isEmpty()) {
                String redirectUrl = request.getContextPath() + base + "?date=" + redirectDate
                        + (actor.role() == Role.RECEPTION && doctorId != null ? "&doctorId=" + doctorId : "");
                response.sendRedirect(redirectUrl);
                return;
            }
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        } catch (RuntimeException failure) {
            errors.put("page", WebErrors.message(failure));
            response.setStatus(WebErrors.status(failure));
        }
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

    private void populatePageData(
            HttpServletRequest request,
            HttpServletResponse response,
            Actor actor,
            Long doctorId,
            LocalDate date,
            Long editId,
            Map<String, String> errors) {
        if (actor.role() == Role.RECEPTION) {
            request.setAttribute("doctors", doctorService.findPublicDoctors());
        }
        try {
            if (actor.role() == Role.RECEPTION && doctorId == null) {
                request.setAttribute("periods", List.of());
                request.setAttribute("upcomingPeriods", List.of());
            } else {
                List<AvailabilityPeriod> periods = availabilityService.periodsFor(actor, doctorId, date);
                List<AvailabilityPeriod> upcoming = availabilityService.upcomingPeriodsFor(actor, doctorId);
                request.setAttribute("periods", periods);
                request.setAttribute("upcomingPeriods", upcoming);
                if (editId != null) {
                    AvailabilityPeriod matched = periods.stream().filter(p -> p.id().equals(editId)).findFirst()
                            .orElseGet(() -> upcoming.stream().filter(p -> p.id().equals(editId)).findFirst().orElse(null));
                    request.setAttribute("editSlot", matched);
                }
            }
        } catch (RuntimeException failure) {
            request.setAttribute("periods", List.of());
            request.setAttribute("upcomingPeriods", List.of());
            errors.putIfAbsent("page", WebErrors.message(failure));
            if (response.getStatus() == HttpServletResponse.SC_OK) {
                response.setStatus(WebErrors.status(failure));
            }
        }
    }

    private LocalDateTime parseBoundaryTime(
            HttpServletRequest request,
            LocalDate date,
            String isoParam,
            String clockParam,
            Map<String, String> errors) {
        String clockText = request.getParameter(clockParam);
        if (clockText != null && !clockText.isBlank()) {
            try {
                return LocalDateTime.of(date, LocalTime.parse(clockText.trim()));
            } catch (RuntimeException exception) {
                errors.put(isoParam, "Choose a valid " + (isoParam.equals("startTime") ? "start" : "end") + " time.");
                return null;
            }
        }
        String isoText = request.getParameter(isoParam);
        try {
            return LocalDateTime.parse(isoText == null ? "" : isoText.trim());
        } catch (RuntimeException exception) {
            errors.put(isoParam, "Choose a valid " + (isoParam.equals("startTime") ? "start" : "end") + " time.");
            return null;
        }
    }
}
