package tn.clinic.web.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.clinic.domain.AppointmentRequest;
import tn.clinic.domain.AvailableSlot;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.BookingDraft;
import tn.clinic.service.DoctorService;
import tn.clinic.service.SlotService;
import tn.clinic.web.util.CsrfTokens;
import tn.clinic.web.util.Flash;
import tn.clinic.web.util.Forms;
import tn.clinic.web.util.WebErrors;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.regex.Pattern;

/**
 * Coordinates the anonymous public patient booking workflow.
 *
 * <p><b>MISSION:</b> Let a public patient pick a real open slot, enter contact details into a
 * session draft without creating an account, and confirm an atomic database booking.<br>
 * <b>Flow:</b> GET checks open slot via {@link SlotService} and populates {@link BookingDraft} ->
 * POST validates patient fields, invokes {@link AppointmentService#book}, and redirects PRG to
 * {@code /book/done} displaying the cancellation code.</p>
 */
@WebServlet("/book")
public class BookingServlet extends HttpServlet {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    @Inject private BookingDraft bookingDraft;
    @Inject private SlotService slotService;
    @Inject private DoctorService doctorService;
    @Inject private AppointmentService appointmentService;

    /** Starts a session draft only when the requested time is still in the open-slot list. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        var errors = new HashMap<String, String>();
        Long doctorId = Forms.positiveLong(request, "doctorId", "doctor", errors);
        LocalDate date = parseDate(request.getParameter("date"));
        LocalDateTime start = parseDateTime(request.getParameter("start"));
        if (doctorId == null || date == null || start == null) {
            Flash.put(request, "slotNotice", "Select a doctor, date, and open time slot before booking.");
            response.sendRedirect(request.getContextPath() + "/slots");
            return;
        }
        boolean stillOpen;
        try {
            stillOpen = slotService.findOpenSlots(doctorId, date).stream()
                    .map(AvailableSlot::startTime).anyMatch(start::equals);
        } catch (RuntimeException unavailable) {
            Flash.put(request, "slotNotice", WebErrors.message(unavailable));
            response.sendRedirect(request.getContextPath() + "/slots?doctorId=" + doctorId + "&date=" + date);
            return;
        }
        if (!stillOpen) {
            Flash.put(request, "slotNotice", "That slot is no longer available. Please choose another time.");
            response.sendRedirect(request.getContextPath() + "/slots?doctorId=" + doctorId + "&date=" + date);
            return;
        }
        bookingDraft.selectSlot(doctorId, date, start);
        request.setAttribute("draft", bookingDraft);
        request.setAttribute("doctor", doctorService.findPublicDoctor(doctorId));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/book.jsp").forward(request, response);
    }

    /** Validates patient details, reserves through the transactional service, then redirects. */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        var errors = new HashMap<String, String>();
        Long submittedDoctorId = parseOptionalPositiveLong(request.getParameter("doctorId"));
        LocalDateTime submittedStart = parseDateTime(request.getParameter("startTime"));
        if (submittedDoctorId != null && submittedStart != null) {
            bookingDraft.selectSlot(submittedDoctorId, submittedStart.toLocalDate(), submittedStart);
        }
        String name = Forms.required(request, "patientName", "Patient name", errors);
        String phone = request.getParameter("patientPhone");
        String email = request.getParameter("patientEmail");
        if (phone != null && phone.trim().length() > 40) errors.put("patientPhone", "Phone number must be at most 40 characters.");
        if (email != null && !email.isBlank()
                && (!EMAIL_PATTERN.matcher(email.trim()).matches() || email.trim().length() > 254)) {
            errors.put("patientEmail", "Enter a valid email address.");
        }
        if (name.length() > 120) errors.put("patientName", "Patient name must be at most 120 characters.");
        bookingDraft.setPatientDetails(name, phone, email);
        if (bookingDraft.getDoctorId() == null || bookingDraft.getStartTime() == null) {
            errors.put("booking", "Your booking draft expired. Select a time again.");
        }
        if (!errors.isEmpty()) {
            showForm(request, response, errors, HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        try {
            Object candidate = request.getSession(false) == null ? null
                    : request.getSession(false).getAttribute("actor");
            Actor actor = candidate instanceof Actor value ? value : null;
            var confirmation = appointmentService.book(actor, new AppointmentRequest(
                    bookingDraft.getDoctorId(), bookingDraft.getStartTime(), name,
                    phone == null ? null : phone.trim(),
                    email == null ? null : email.trim()));
            bookingDraft.clear();
            Flash.put(request, "bookingConfirmation", confirmation);
            response.sendRedirect(request.getContextPath() + "/book/done");
        } catch (RuntimeException failure) {
            request.setAttribute("error", WebErrors.message(failure));
            showForm(request, response, errors, WebErrors.status(failure));
        }
    }

    /** Rebuilds safe display data and forwards the same form with field and business errors. */
    private void showForm(HttpServletRequest request, HttpServletResponse response,
                          HashMap<String, String> errors, int status)
            throws ServletException, IOException {
        response.setStatus(status);
        Long doctorId = bookingDraft.getDoctorId();
        request.setAttribute("draft", bookingDraft);
        request.setAttribute("doctor", doctorService.findPublicDoctor(doctorId));
        request.setAttribute("errors", errors);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/book.jsp").forward(request, response);
    }

    /** Parses a positive optional ID passed in a hidden form field. */
    private Long parseOptionalPositiveLong(String value) {
        try {
            if (value == null || value.isBlank()) return null;
            long parsed = Long.parseLong(value.trim());
            return parsed > 0 ? parsed : null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /** Parses a form date without letting malformed input escape as a server error. */
    private LocalDate parseDate(String value) {
        try { return LocalDate.parse(value == null ? "" : value); }
        catch (RuntimeException exception) { return null; }
    }

    /** Parses the exact local start value displayed by the slot picker. */
    private LocalDateTime parseDateTime(String value) {
        try { return LocalDateTime.parse(value == null ? "" : value); }
        catch (RuntimeException exception) { return null; }
    }
}
