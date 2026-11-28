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
import java.util.regex.Pattern;

/**
 * Multi-step Reception Portal workflow for booking an appointment on behalf of a patient.
 *
 * <p><b>MISSION:</b> Allow Reception staff to select an active doctor, choose a live open slot,
 * collect patient details, and persist an appointment attributed to the Reception actor.<br>
 * <b>Flow:</b> GET renders progressive specialty/doctor/date/slot selection and populates
 * {@link BookingDraft} -> POST revalidates inputs and delegates to {@link AppointmentService#book}
 * -> PRG redirect to {@code /reception/book/done}.</p>
 */
@WebServlet("/reception/book")
public class ReceptionBookingServlet extends HttpServlet {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    @Inject private BookingDraft bookingDraft;
    @Inject private DoctorService doctorService;
    @Inject private SlotService slotService;
    @Inject private AppointmentService appointmentService;
    @Inject private ClinicConfig clinicConfig;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        BookingConfirmation confirmation = (BookingConfirmation) Flash.consume(request, "receptionBookingConfirmation");
        if (confirmation != null) {
            request.setAttribute("confirmation", confirmation);
            DoctorSummary doctor = confirmationDoctor(confirmation.doctorName());
            request.setAttribute("confirmedDoctor", doctor);
            request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
            request.getRequestDispatcher("/WEB-INF/views/reception/book.jsp").forward(request, response);
            return;
        }

        if ("true".equals(request.getParameter("reset"))) {
            bookingDraft.clear();
        }

        String stepParamPatientName = request.getParameter("patientName");
        String stepParamPhone = request.getParameter("patientPhone");
        String stepParamEmail = request.getParameter("patientEmail");
        if (stepParamPatientName != null || stepParamPhone != null || stepParamEmail != null) {
            bookingDraft.setPatientDetails(
                    stepParamPatientName != null ? stepParamPatientName.trim() : bookingDraft.getPatientName(),
                    stepParamPhone != null ? stepParamPhone.trim() : bookingDraft.getPatientPhone(),
                    stepParamEmail != null ? stepParamEmail.trim() : bookingDraft.getPatientEmail());
        }

        Long specialtyId = ClinicDates.parseOptionalId(request.getParameter("specialtyId"));
        Long doctorId = ClinicDates.parseOptionalId(request.getParameter("doctorId"));
        if (doctorId == null) {
            doctorId = bookingDraft.getDoctorId();
        }

        LocalDate today = clinicConfig.now().toLocalDate();
        LocalDate defaultDate = bookingDraft.getDate() != null ? bookingDraft.getDate() : today.plusDays(1);
        LocalDate selectedDate = ClinicDates.parseDateOrDefault(request.getParameter("date"), defaultDate);

        LocalDateTime selectedStart = parseOptionalDateTime(request.getParameter("start"));
        if (selectedStart == null && request.getParameter("doctorId") == null) {
            selectedStart = bookingDraft.getStartTime();
        }
        if (doctorId != null) {
            bookingDraft.selectSlot(doctorId, selectedDate, selectedStart);
        }

        var errors = new HashMap<String, String>();
        populateModel(request, response, specialtyId, doctorId, selectedDate, selectedStart, errors);
        request.getRequestDispatcher("/WEB-INF/views/reception/book.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        Actor actor = (Actor) request.getAttribute("actor");
        var errors = new HashMap<String, String>();

        Long specialtyId = ClinicDates.parseOptionalId(request.getParameter("specialtyId"));
        Long doctorId = Forms.positiveLong(request, "doctorId", "Doctor", errors);
        LocalDate selectedDate = ClinicDates.parseDateOrDefault(
                request.getParameter("date"), clinicConfig.now().toLocalDate().plusDays(1));
        LocalDateTime startTime = parseOptionalDateTime(request.getParameter("startTime"));
        if (startTime == null) {
            errors.put("startTime", "Select an open consultation slot.");
        }

        String name = Forms.required(request, "patientName", "Patient full name", errors);
        String phone = request.getParameter("patientPhone");
        String email = request.getParameter("patientEmail");
        if (name.length() > 120) {
            errors.put("patientName", "Patient name must be at most 120 characters.");
        }
        if (phone != null && phone.trim().length() > 40) {
            errors.put("patientPhone", "Phone number must be at most 40 characters.");
        }
        if (email != null && !email.isBlank()
                && (!EMAIL_PATTERN.matcher(email.trim()).matches() || email.trim().length() > 254)) {
            errors.put("patientEmail", "Enter a valid email address.");
        }

        bookingDraft.selectSlot(doctorId, selectedDate, startTime);
        bookingDraft.setPatientDetails(name, phone, email);

        if (!errors.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            populateModel(request, response, specialtyId, doctorId, selectedDate, startTime, errors);
            request.getRequestDispatcher("/WEB-INF/views/reception/book.jsp").forward(request, response);
            return;
        }

        try {
            BookingConfirmation confirmation = appointmentService.book(actor, new AppointmentRequest(
                    doctorId,
                    startTime,
                    name,
                    phone == null ? null : phone.trim(),
                    email == null ? null : email.trim()));
            bookingDraft.clear();
            Flash.put(request, "receptionBookingConfirmation", confirmation);
            response.sendRedirect(request.getContextPath() + "/reception/book?done=true");
        } catch (RuntimeException failure) {
            response.setStatus(WebErrors.status(failure));
            request.setAttribute("error", WebErrors.message(failure));
            populateModel(request, response, specialtyId, doctorId, selectedDate, startTime, errors);
            request.getRequestDispatcher("/WEB-INF/views/reception/book.jsp").forward(request, response);
        }
    }

    private void populateModel(
            HttpServletRequest request,
            HttpServletResponse response,
            Long specialtyId,
            Long doctorId,
            LocalDate selectedDate,
            LocalDateTime selectedStart,
            Map<String, String> errors) {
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

        if (doctorId != null && selectedDate != null) {
            try {
                var board = slotService.findSlotBoard(doctorId, selectedDate);
                request.setAttribute("slotBoard", board);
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

    private DoctorSummary confirmationDoctor(String doctorName) {
        return doctorService.findPublicDoctors().stream()
                .filter(d -> d.fullName().equals(doctorName))
                .findFirst()
                .orElse(null);
    }

    private LocalDateTime parseOptionalDateTime(String value) {
        try {
            return value == null || value.isBlank() ? null : LocalDateTime.parse(value.trim());
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
