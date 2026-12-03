package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.domain.AppointmentDetail;
import tn.clinic.domain.AvailableSlot;
import tn.clinic.domain.RescheduleResult;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.ClinicConfig;
import tn.clinic.service.DoctorService;
import tn.clinic.service.SlotService;
import tn.clinic.web.util.ClinicDates;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Flash;
import tn.clinic.web.util.Forms;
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
 * Reception-only controller allowing staff to reschedule an existing {@code BOOKED} or
 * {@code RECEPTION_ACTION_REQUIRED} patient appointment directly onto a valid open slot
 * (same doctor or any active doctor) without creating orphaned duplicate bookings.
 *
 * Route mapping:
 *   GET/POST /reception/reschedule
 *
 * Role & security rules:
 *   - RECEPTION only (enforced by {@link tn.clinic.web.filter.SecurityFilter} on {@code /reception/*}).
 *   - {@link AppointmentService#getAppointmentDetail} and
 *     {@link AppointmentService#rescheduleForReception} enforce Reception role, passed-appointment
 *     guards, and atomic state transitions ({@code RESCHEDULED} original -> {@code BOOKED} replacement).
 *
 * Collaborators:
 *   - Services & domain: {@link AppointmentService}, {@link DoctorService}, {@link SlotService},
 *     {@link ClinicConfig}, {@link AppointmentDetail}, {@link AvailableSlot},
 *     {@link RescheduleResult}, {@link AppointmentStatus}
 *   - Sibling views: {@link StaffAppointmentDetailServlet} ({@code /reception/appointment}),
 *     {@link ReceptionAppointmentsServlet} ({@code /reception/appointments})
 *   - Utilities: {@link ClinicDates}, {@link CsrfTokens}, {@link Flash}, {@link Forms}, {@link WebErrors}
 *   - Target JSP: {@code /WEB-INF/views/reception/reschedule.jsp}
 */
@WebServlet("/reception/reschedule")
public class ReceptionRescheduleServlet extends HttpServlet {

    @Inject private AppointmentService appointmentService;
    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Loads the source appointment detail along with target specialty/doctor/date slot options
     * and forwards to {@code /WEB-INF/views/reception/reschedule.jsp}.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Resolve Reception actor and required source appointment ID from query params.
        Actor actor = (Actor) request.getAttribute("actor");
        Long appointmentId = ClinicDates.parseOptionalId(request.getParameter("id"));
        // Return HTTP 404 when the appointment id parameter is absent or malformed.
        if (appointmentId == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try {
            // Load original appointment context and populate selectable target doctors and slot board.
            AppointmentDetail detail = appointmentService.getAppointmentDetail(actor, appointmentId);
            populateModel(request, response, detail,
                    ClinicDates.parseOptionalId(request.getParameter("specialtyId")),
                    ClinicDates.parseOptionalId(request.getParameter("doctorId")),
                    ClinicDates.parseOptionalDate(request.getParameter("date")),
                    parseOptionalDateTime(request.getParameter("start")),
                    new HashMap<>());
            request.getRequestDispatcher("/WEB-INF/views/reception/reschedule.jsp").forward(request, response);
        } catch (RuntimeException failure) {
            // Translate missing appointment or unauthorized access into an HTTP error response.
            response.sendError(WebErrors.status(failure), WebErrors.message(failure));
        }
    }

    /**
     * Validates target doctor and open slot inputs, executes an atomic reschedule via
     * {@link AppointmentService#rescheduleForReception}, flashes confirmation details, and
     * redirects PRG to {@code /reception/appointment?id={newAppointmentId}}.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Enforce UTF-8 encoding and read authenticated actor plus reschedule form inputs.
        request.setCharacterEncoding("UTF-8");
        Actor actor = (Actor) request.getAttribute("actor");
        var errors = new HashMap<String, String>();

        // Validate source appointment ID, target active doctor ID, and selected replacement slot time.
        Long appointmentId = Forms.positiveLong(request, "appointmentId", "Appointment", errors);
        Long targetDoctorId = Forms.positiveLong(request, "doctorId", "Doctor", errors);
        Long specialtyId = ClinicDates.parseOptionalId(request.getParameter("specialtyId"));
        LocalDate selectedDate = ClinicDates.parseOptionalDate(request.getParameter("date"));
        LocalDateTime newStart = parseOptionalDateTime(request.getParameter("startTime"));
        if (newStart == null) {
            errors.put("startTime", "Choose an open consultation slot for rescheduling.");
        }

        // Reload the original appointment detail to verify existence/permissions and support error re-rendering.
        AppointmentDetail detail;
        try {
            detail = appointmentId == null ? null : appointmentService.getAppointmentDetail(actor, appointmentId);
        } catch (RuntimeException failure) {
            response.sendError(WebErrors.status(failure), WebErrors.message(failure));
            return;
        }
        // Reject missing appointment records with HTTP 404.
        if (detail == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        // Return HTTP 400 and re-render the reschedule screen when field validation failed.
        if (!errors.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            populateModel(request, response, detail, specialtyId, targetDoctorId, selectedDate, newStart, errors);
            request.getRequestDispatcher("/WEB-INF/views/reception/reschedule.jsp").forward(request, response);
            return;
        }

        try {
            // Atomically mark old appointment RESCHEDULED and create the replacement BOOKED appointment.
            RescheduleResult result = appointmentService.rescheduleForReception(
                    actor, appointmentId, targetDoctorId, newStart);
            // Store PRG flash banner summarizing the new doctor, slot timestamp, and confirmation code.
            Flash.put(request, "cancelMessage",
                    "Appointment #" + appointmentId + " rescheduled directly to "
                            + result.confirmation().doctorName() + " on "
                            + result.confirmation().startTime().toLocalDate() + " at "
                            + result.confirmation().startTime().toLocalTime().toString().substring(0, 5)
                            + ". New code: " + result.confirmation().code());
            // Redirect PRG to the replacement appointment detail page (or appointments list fallback).
            String destination = result.newAppointmentId() != null
                    ? "/reception/appointment?id=" + result.newAppointmentId()
                    : "/reception/appointments";
            response.sendRedirect(request.getContextPath() + destination);
        } catch (RuntimeException failure) {
            // Map concurrency/business errors (e.g., passed appointment, inactive doctor, slot taken) and re-render.
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            populateModel(request, response, detail, specialtyId, targetDoctorId, selectedDate, newStart, errors);
            request.getRequestDispatcher("/WEB-INF/views/reception/reschedule.jsp").forward(request, response);
        }
    }

    /**
     * Populates appointment context, passed/reschedulable guards, specialty and active-doctor
     * selectors, day tabs, CSRF token, and the target doctor's live slot board.
     */
    private void populateModel(
            HttpServletRequest request,
            HttpServletResponse response,
            AppointmentDetail detail,
            Long specialtyId,
            Long requestedDoctorId,
            LocalDate requestedDate,
            LocalDateTime selectedStart,
            Map<String, String> errors) {
        // Resolve effective schedule date: requested date -> original date if not past -> tomorrow.
        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate effectiveDate = requestedDate != null
                ? requestedDate
                : (!detail.startTime().toLocalDate().isBefore(today)
                        ? detail.startTime().toLocalDate()
                        : today.plusDays(1));

        // Load active public doctors and default to the original doctor if still active, else first active doctor.
        var publicDoctors = doctorService.findPublicDoctors(specialtyId);
        Long effectiveDoctorId = requestedDoctorId;
        if (effectiveDoctorId == null) {
            boolean originalIsActive = publicDoctors.stream()
                    .anyMatch(doc -> doc.id().equals(detail.doctorId()));
            if (originalIsActive) {
                effectiveDoctorId = detail.doctorId();
            } else if (!publicDoctors.isEmpty()) {
                effectiveDoctorId = publicDoctors.get(0).id();
            }
        }

        // Compute passed-appointment and status guards so UI blocks rescheduling of past or terminal bookings.
        boolean passed = !detail.startTime().isAfter(clinicConfig.now());
        request.setAttribute("detail", detail);
        request.setAttribute("passed", passed);
        request.setAttribute("reschedulable",
                !passed && (detail.status() == AppointmentStatus.BOOKED
                        || detail.status() == AppointmentStatus.RECEPTION_ACTION_REQUIRED));
        // Bind specialty/doctor selectors, date navigation tabs, validation errors, and CSRF token.
        request.setAttribute("specialties", doctorService.findPublicSpecialties());
        request.setAttribute("specialtyId", specialtyId);
        request.setAttribute("doctors", publicDoctors);
        request.setAttribute("doctorId", effectiveDoctorId);
        request.setAttribute("selectedDoctor",
                effectiveDoctorId == null ? null : doctorService.findPublicDoctor(effectiveDoctorId));
        request.setAttribute("date", effectiveDate);
        request.setAttribute("dayTabs", ClinicDates.upcomingDays(today, effectiveDate, 7));
        request.setAttribute("selectedStart", selectedStart);
        request.setAttribute("errors", errors);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));

        // Fetch slot availability board for the target doctor and resolve any currently selected open slot.
        if (effectiveDoctorId != null && effectiveDate != null) {
            try {
                var board = slotService.findSlotBoard(effectiveDoctorId, effectiveDate);
                request.setAttribute("slotBoard", board);
                if (selectedStart != null) {
                    AvailableSlot matched = slotService.findOpenSlots(effectiveDoctorId, effectiveDate).stream()
                            .filter(slot -> slot.startTime().equals(selectedStart))
                            .findFirst()
                            .orElse(null);
                    request.setAttribute("selectedSlot", matched);
                }
            } catch (RuntimeException failure) {
                // Preserve any prior 4xx status while surfacing slot-board loading errors.
                if (response.getStatus() == HttpServletResponse.SC_OK) {
                    response.setStatus(WebErrors.status(failure));
                }
                request.setAttribute("slotError", WebErrors.message(failure));
                request.setAttribute("slotBoard", List.of());
            }
        } else {
            // Provide an empty slot board when no active target doctor is available.
            request.setAttribute("slotBoard", List.of());
        }
    }

    /**
     * Parses an optional ISO-8601 {@link LocalDateTime} parameter, returning {@code null} when
     * absent or invalid.
     */
    private LocalDateTime parseOptionalDateTime(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : LocalDateTime.parse(raw.trim());
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
