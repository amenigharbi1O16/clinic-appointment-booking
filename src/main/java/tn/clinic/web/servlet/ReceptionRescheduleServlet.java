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
 * Reception-only controller allowing staff to reschedule an existing BOOKED or
 * RECEPTION_ACTION_REQUIRED patient appointment directly onto a valid open slot
 * (same doctor or any active doctor) without creating orphaned duplicate bookings.
 *
 * Flow:
 *   GET  /reception/reschedule?id={apptId} -> Load AppointmentDetail + active doctors + SlotService board -> reschedule.jsp
 *   POST /reception/reschedule             -> AppointmentService.rescheduleForReception -> 302 PRG /reception/appointment?id={newId}
 */
@WebServlet("/reception/reschedule")
public class ReceptionRescheduleServlet extends HttpServlet {

    @Inject private AppointmentService appointmentService;
    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private ClinicConfig clinicConfig;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Actor actor = (Actor) request.getAttribute("actor");
        Long appointmentId = ClinicDates.parseOptionalId(request.getParameter("id"));
        if (appointmentId == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try {
            AppointmentDetail detail = appointmentService.getAppointmentDetail(actor, appointmentId);
            populateModel(request, response, detail,
                    ClinicDates.parseOptionalId(request.getParameter("specialtyId")),
                    ClinicDates.parseOptionalId(request.getParameter("doctorId")),
                    ClinicDates.parseOptionalDate(request.getParameter("date")),
                    parseOptionalDateTime(request.getParameter("start")),
                    new HashMap<>());
            request.getRequestDispatcher("/WEB-INF/views/reception/reschedule.jsp").forward(request, response);
        } catch (RuntimeException failure) {
            response.sendError(WebErrors.status(failure), WebErrors.message(failure));
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        Actor actor = (Actor) request.getAttribute("actor");
        var errors = new HashMap<String, String>();

        Long appointmentId = Forms.positiveLong(request, "appointmentId", "Appointment", errors);
        Long targetDoctorId = Forms.positiveLong(request, "doctorId", "Doctor", errors);
        Long specialtyId = ClinicDates.parseOptionalId(request.getParameter("specialtyId"));
        LocalDate selectedDate = ClinicDates.parseOptionalDate(request.getParameter("date"));
        LocalDateTime newStart = parseOptionalDateTime(request.getParameter("startTime"));
        if (newStart == null) {
            errors.put("startTime", "Choose an open consultation slot for rescheduling.");
        }

        AppointmentDetail detail;
        try {
            detail = appointmentId == null ? null : appointmentService.getAppointmentDetail(actor, appointmentId);
        } catch (RuntimeException failure) {
            response.sendError(WebErrors.status(failure), WebErrors.message(failure));
            return;
        }
        if (detail == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        if (!errors.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            populateModel(request, response, detail, specialtyId, targetDoctorId, selectedDate, newStart, errors);
            request.getRequestDispatcher("/WEB-INF/views/reception/reschedule.jsp").forward(request, response);
            return;
        }

        try {
            RescheduleResult result = appointmentService.rescheduleForReception(
                    actor, appointmentId, targetDoctorId, newStart);
            Flash.put(request, "cancelMessage",
                    "Appointment #" + appointmentId + " rescheduled directly to "
                            + result.confirmation().doctorName() + " on "
                            + result.confirmation().startTime().toLocalDate() + " at "
                            + result.confirmation().startTime().toLocalTime().toString().substring(0, 5)
                            + ". New code: " + result.confirmation().code());
            String destination = result.newAppointmentId() != null
                    ? "/reception/appointment?id=" + result.newAppointmentId()
                    : "/reception/appointments";
            response.sendRedirect(request.getContextPath() + destination);
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            populateModel(request, response, detail, specialtyId, targetDoctorId, selectedDate, newStart, errors);
            request.getRequestDispatcher("/WEB-INF/views/reception/reschedule.jsp").forward(request, response);
        }
    }

    private void populateModel(
            HttpServletRequest request,
            HttpServletResponse response,
            AppointmentDetail detail,
            Long specialtyId,
            Long requestedDoctorId,
            LocalDate requestedDate,
            LocalDateTime selectedStart,
            Map<String, String> errors) {
        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate effectiveDate = requestedDate != null
                ? requestedDate
                : (!detail.startTime().toLocalDate().isBefore(today)
                        ? detail.startTime().toLocalDate()
                        : today.plusDays(1));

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

        request.setAttribute("detail", detail);
        request.setAttribute("reschedulable",
                detail.status() == AppointmentStatus.BOOKED
                        || detail.status() == AppointmentStatus.RECEPTION_ACTION_REQUIRED);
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
                if (response.getStatus() == HttpServletResponse.SC_OK) {
                    response.setStatus(WebErrors.status(failure));
                }
                request.setAttribute("slotError", WebErrors.message(failure));
                request.setAttribute("slotBoard", List.of());
            }
        } else {
            request.setAttribute("slotBoard", List.of());
        }
    }

    private LocalDateTime parseOptionalDateTime(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : LocalDateTime.parse(raw.trim());
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
