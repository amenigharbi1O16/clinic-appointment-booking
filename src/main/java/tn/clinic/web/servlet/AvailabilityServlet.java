package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.security.Actor;
import tn.clinic.service.AvailabilityService;
import tn.clinic.service.DoctorService;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Forms;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;

/** Lets doctors manage their own availability and reception manage any active doctor. */
@WebServlet(urlPatterns = {"/doctor/availability", "/reception/availability"})
public class AvailabilityServlet extends HttpServlet {
    @Inject private AvailabilityService availabilityService;
    @Inject private DoctorService doctorService;
    @Inject private tn.clinic.service.ClinicConfig clinicConfig;

    /** Loads a date's periods and supplies a doctor selector only for reception users. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        var errors = new HashMap<String, String>();
        Long doctorId = optionalId(request.getParameter("doctorId"));
        LocalDate date = dateOrTomorrow(request.getParameter("date"));
        request.setAttribute("date", date);
        request.setAttribute("doctorId", doctorId);
        if (actor.role().name().equals("RECEPTION")) request.setAttribute("doctors", doctorService.findPublicDoctors());
        try {
            if (actor.role().name().equals("RECEPTION") && doctorId == null) {
                request.setAttribute("periods", java.util.List.of());
            } else {
                request.setAttribute("periods", availabilityService.periodsFor(actor, doctorId, date));
            }
        } catch (RuntimeException failure) {
            errors.put("page", WebErrors.message(failure));
            response.setStatus(WebErrors.status(failure));
        }
        request.setAttribute("errors", errors);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor/availability.jsp").forward(request, response);
    }

    /** Adds or removes a period; authorization and the availability-change rule stay in the service. */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        String base = actor.role().name().equals("RECEPTION") ? "/reception/availability" : "/doctor/availability";
        var errors = new HashMap<String, String>();
        try {
            if ("add".equals(request.getParameter("operation"))) {
                LocalDateTime start = parseTime(request.getParameter("startTime"), "startTime", errors);
                LocalDateTime end = parseTime(request.getParameter("endTime"), "endTime", errors);
                if (errors.isEmpty()) {
                    availabilityService.addPeriod(actor, optionalId(request.getParameter("doctorId")), start, end);
                }
            } else if ("remove".equals(request.getParameter("operation"))) {
                Long slotId = Forms.positiveLong(request, "slotId", "period", errors);
                if (slotId != null) availabilityService.removePeriod(actor, slotId);
            } else {
                errors.put("operation", "Choose a supported availability action.");
            }
            if (errors.isEmpty()) {
                response.sendRedirect(request.getContextPath() + base + "?date=" + request.getParameter("date")
                        + (request.getParameter("doctorId") == null ? "" : "&doctorId=" + request.getParameter("doctorId")));
                return;
            }
        } catch (RuntimeException failure) {
            errors.put("page", WebErrors.message(failure));
            response.setStatus(WebErrors.status(failure));
        }
        request.setAttribute("errors", errors);
        request.setAttribute("startTime", request.getParameter("startTime"));
        request.setAttribute("endTime", request.getParameter("endTime"));
        request.setAttribute("date", dateOrTomorrow(request.getParameter("date")));
        request.setAttribute("doctorId", optionalId(request.getParameter("doctorId")));
        request.setAttribute("periods", java.util.List.of());
        if (actor.role().name().equals("RECEPTION")) request.setAttribute("doctors", doctorService.findPublicDoctors());
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/doctor/availability.jsp").forward(request, response);
    }

    /** Parses an optional doctor identifier, leaving the service to resolve a doctor's own profile. */
    private Long optionalId(String text) {
        try { return text == null || text.isBlank() ? null : Long.valueOf(text); }
        catch (NumberFormatException exception) { return null; }
    }

    /** Uses the requested ISO day or the clinic's next day as a safe default. */
    private LocalDate dateOrTomorrow(String text) {
        try { return text == null || text.isBlank() ? clinicConfig.now().toLocalDate().plusDays(1) : LocalDate.parse(text); }
        catch (RuntimeException exception) { return clinicConfig.now().toLocalDate().plusDays(1); }
    }

    /** Parses one local date-time form field and records a field-specific validation message. */
    private LocalDateTime parseTime(String text, String field, java.util.Map<String, String> errors) {
        try { return LocalDateTime.parse(text == null ? "" : text); }
        catch (RuntimeException exception) {
            errors.put(field, "Choose a valid " + (field.equals("startTime") ? "start" : "end") + " time.");
            return null;
        }
    }
}
