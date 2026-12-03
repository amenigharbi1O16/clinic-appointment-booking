package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.domain.AppointmentRequest;
import tn.clinic.domain.AvailableSlot;
import tn.clinic.domain.BookingConfirmation;
import tn.clinic.domain.DoctorSummary;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.BookingDraft;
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
 * Multi-step Reception Portal workflow for booking an appointment on behalf of a patient.
 *
 * Route mapping:
 *   GET/POST /reception/book
 *
 * Role & security rules:
 *   - RECEPTION only (enforced by {@link tn.clinic.web.filter.SecurityFilter} on {@code /reception/*}).
 *   - Passes the authenticated Reception {@link Actor} into {@link AppointmentService#book}
 *     for server-side audit attribution and atomic slot reservation.
 *
 * Collaborators:
 *   - Services & domain: {@link BookingDraft}, {@link DoctorService}, {@link SlotService},
 *     {@link AppointmentService}, {@link ClinicConfig}, {@link AppointmentRequest},
 *     {@link AvailableSlot}, {@link BookingConfirmation}, {@link DoctorSummary}
 *   - Utilities: {@link ClinicDates}, {@link CsrfTokens}, {@link Flash}, {@link Forms}, {@link WebErrors}
 *   - Target JSP: {@code /WEB-INF/views/reception/book.jsp}
 */
@WebServlet("/reception/book")
public class ReceptionBookingServlet extends HttpServlet {

    @Inject private BookingDraft bookingDraft;
    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private AppointmentService appointmentService;
    @Inject private ClinicConfig clinicConfig;

    /**
     * Renders either the post-booking PRG confirmation banner or the progressive specialty,
     * active-doctor, date, and open-slot selection view backed by session {@link BookingDraft}.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Short-circuit to the confirmation screen when arriving from a successful PRG booking redirect.
        BookingConfirmation confirmation = (BookingConfirmation) Flash.consume(request, "receptionBookingConfirmation");
        if (confirmation != null) {
            request.setAttribute("confirmation", confirmation);
            DoctorSummary doctor = confirmationDoctor(confirmation.doctorName());
            request.setAttribute("confirmedDoctor", doctor);
            request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
            request.getRequestDispatcher("/WEB-INF/views/reception/book.jsp").forward(request, response);
            return;
        }

        // Clear any leftover session draft state when explicitly requested by the user.
        if ("true".equals(request.getParameter("reset"))) {
            bookingDraft.clear();
        }

        // Persist partially typed patient details across GET step transitions (specialty/doctor/date changes).
        String stepParamPatientName = request.getParameter("patientName");
        String stepParamPhone = request.getParameter("patientPhone");
        String stepParamEmail = request.getParameter("patientEmail");
        if (stepParamPatientName != null || stepParamPhone != null || stepParamEmail != null) {
            bookingDraft.setPatientDetails(
                    stepParamPatientName != null ? stepParamPatientName.trim() : bookingDraft.getPatientName(),
                    stepParamPhone != null ? stepParamPhone.trim() : bookingDraft.getPatientPhone(),
                    stepParamEmail != null ? stepParamEmail.trim() : bookingDraft.getPatientEmail());
        }

        // Resolve specialty and doctor selection, falling back to the session draft doctor when omitted.
        Long specialtyId = ClinicDates.parseOptionalId(request.getParameter("specialtyId"));
        Long doctorId = ClinicDates.parseOptionalId(request.getParameter("doctorId"));
        if (doctorId == null) {
            doctorId = bookingDraft.getDoctorId();
        }

        // Resolve target date (defaulting to draft date or tomorrow) and optional slot timestamp.
        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate defaultDate = bookingDraft.getDate() != null ? bookingDraft.getDate() : today.plusDays(1);
        LocalDate selectedDate = ClinicDates.parseDateOrDefault(request.getParameter("date"), defaultDate);

        // Reuse the draft start time only when the doctor was not switched via query parameter.
        LocalDateTime selectedStart = parseOptionalDateTime(request.getParameter("start"));
        if (selectedStart == null && request.getParameter("doctorId") == null) {
            selectedStart = bookingDraft.getStartTime();
        }
        // Keep the session draft synchronized whenever a doctor is selected.
        if (doctorId != null) {
            bookingDraft.selectSlot(doctorId, selectedDate, selectedStart);
        }

        // Populate catalog dropdowns, slot board, and CSRF token, then forward to the booking JSP.
        var errors = new HashMap<String, String>();
        populateModel(request, response, specialtyId, doctorId, selectedDate, selectedStart, errors);
        request.getRequestDispatcher("/WEB-INF/views/reception/book.jsp").forward(request, response);
    }

    /**
     * Validates Reception booking form parameters, delegates atomic slot reservation to
     * {@link AppointmentService#book}, and executes a 302 PRG redirect to {@code /reception/book?done=true}.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // Enforce UTF-8 for patient names and resolve the authenticated Reception actor.
        request.setCharacterEncoding("UTF-8");
        Actor actor = (Actor) request.getAttribute("actor");
        var errors = new HashMap<String, String>();

        // Validate required doctor selection, consultation date, and open slot start timestamp.
        Long specialtyId = ClinicDates.parseOptionalId(request.getParameter("specialtyId"));
        Long doctorId = Forms.positiveLong(request, "doctorId", "Doctor", errors);
        LocalDate selectedDate = ClinicDates.parseDateOrDefault(
                request.getParameter("date"), clinicConfig.now().toLocalDate().plusDays(1));
        LocalDateTime startTime = parseOptionalDateTime(request.getParameter("startTime"));
        if (startTime == null) {
            errors.put("startTime", "Select an open consultation slot.");
        }

        // Validate required patient contact fields and enforce the 120-character name limit.
        String name = Forms.required(request, "patientName", "Patient full name", errors);
        String phone = Forms.requiredPhone(request, "patientPhone", "Phone number", errors);
        String email = Forms.requiredGmail(request, "patientEmail", "Email", errors);
        if (name.length() > 120) {
            errors.put("patientName", "Patient name must be at most 120 characters.");
        }

        // Snapshot submitted selections and patient fields into the session draft so errors keep inputs sticky.
        String draftEmailRaw = request.getParameter("patientEmail");
        bookingDraft.selectSlot(doctorId, selectedDate, startTime);
        bookingDraft.setPatientDetails(name, phone, draftEmailRaw == null ? email : draftEmailRaw.trim());

        // Return HTTP 400 and re-render the booking form immediately when field validation fails.
        if (!errors.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            populateModel(request, response, specialtyId, doctorId, selectedDate, startTime, errors);
            request.getRequestDispatcher("/WEB-INF/views/reception/book.jsp").forward(request, response);
            return;
        }

        try {
            // Execute atomic booking under Reception actor attribution, clear draft, flash confirmation, and PRG redirect.
            BookingConfirmation confirmation = appointmentService.book(actor, new AppointmentRequest(
                    doctorId,
                    startTime,
                    name,
                    phone,
                    email));
            bookingDraft.clear();
            Flash.put(request, "receptionBookingConfirmation", confirmation);
            response.sendRedirect(request.getContextPath() + "/reception/book?done=true");
        } catch (RuntimeException failure) {
            // Map concurrency/business conflicts (e.g., 409 slot taken) and re-render the form with error details.
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            populateModel(request, response, specialtyId, doctorId, selectedDate, startTime, errors);
            request.getRequestDispatcher("/WEB-INF/views/reception/book.jsp").forward(request, response);
        }
    }

    /**
     * Populates specialties, active doctors, day tabs, session draft state, CSRF token, and
     * the live {@link SlotService#findSlotBoard} / selected open slot for the JSP view.
     */
    private void populateModel(
            HttpServletRequest request,
            HttpServletResponse response,
            Long specialtyId,
            Long doctorId,
            LocalDate selectedDate,
            LocalDateTime selectedStart,
            Map<String, String> errors) {
        // Bind catalog selectors, date navigation tabs, draft inputs, and CSRF token.
        LocalDate today = clinicConfig.now().toLocalDate();
        request.setAttribute("specialties", doctorService.findPublicSpecialties());
        request.setAttribute("specialtyId", specialtyId);
        request.setAttribute("doctors", doctorService.findPublicDoctors(specialtyId));
        request.setAttribute("doctorId", doctorId);
        request.setAttribute("selectedDoctor", doctorId == null ? null : doctorService.findPublicDoctor(doctorId));
        request.setAttribute("date", selectedDate);
        request.setAttribute("dayTabs", ClinicDates.upcomingDays(today, selectedDate, 7));
        request.setAttribute("draft", bookingDraft);
        request.setAttribute("selectedStart", selectedStart);
        request.setAttribute("errors", errors);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));

        // Load the doctor's slot board for the chosen date whenever both doctor and date are set.
        if (doctorId != null && selectedDate != null) {
            try {
                var board = slotService.findSlotBoard(doctorId, selectedDate);
                request.setAttribute("slotBoard", board);
                // Clear stale selectedStart if that slot is no longer available and resolve the matching AvailableSlot.
                if (selectedStart != null) {
                    boolean available = board.stream()
                            .anyMatch(slot -> slot.available() && slot.startTime().equals(selectedStart));
                    if (!available && !board.isEmpty()) {
                        request.setAttribute("selectedStart", null);
                    }
                    AvailableSlot matched = slotService.findOpenSlots(doctorId, selectedDate).stream()
                            .filter(slot -> slot.startTime().equals(selectedStart))
                            .findFirst()
                            .orElse(null);
                    request.setAttribute("selectedSlot", matched);
                }
            } catch (RuntimeException failure) {
                // Preserve any prior 4xx status while reporting slot-loading failures safely.
                if (response.getStatus() == HttpServletResponse.SC_OK) {
                    response.setStatus(WebErrors.status(failure));
                }
                request.setAttribute("slotError", WebErrors.message(failure));
                request.setAttribute("slotBoard", List.of());
            }
        } else {
            // Provide an empty slot board before a doctor and date are selected.
            request.setAttribute("slotBoard", List.of());
        }
    }

    /**
     * Resolves the {@link DoctorSummary} matching a completed booking's doctor name for display
     * on the post-booking confirmation panel.
     */
    private DoctorSummary confirmationDoctor(String doctorName) {
        return doctorService.findPublicDoctors().stream()
                .filter(d -> d.fullName().equals(doctorName))
                .findFirst()
                .orElse(null);
    }

    /**
     * Parses an optional ISO-8601 {@link LocalDateTime} parameter, returning {@code null} when
     * absent or malformed.
     */
    private LocalDateTime parseOptionalDateTime(String value) {
        try {
            return value == null || value.isBlank() ? null : LocalDateTime.parse(value.trim());
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
