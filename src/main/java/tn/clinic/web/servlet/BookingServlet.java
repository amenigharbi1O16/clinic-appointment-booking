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

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Coordinates the anonymous public patient booking workflow using a session-scoped
 * {@link BookingDraft} and Post/Redirect/Get (PRG) completion without requiring patient accounts.
 *
 * Route mapping:
 *   - {@code GET /book?doctorId={id}&date={YYYY-MM-DD}&start={YYYY-MM-DDTHH:mm}} -> validates slot
 *     availability via {@link SlotService#findOpenSlots} and opens {@code /WEB-INF/views/book.jsp}.
 *   - {@code POST /book} -> validates CSRF (via {@link tn.clinic.web.filter.CsrfFilter}) and patient
 *     fields ({@link Forms}, {@link tn.clinic.security.InputValidation}), reserves atomically via
 *     {@link AppointmentService#book}, stores confirmation in {@link Flash}, and redirects PRG to
 *     {@code /book/done}.
 *
 * Collaborators:
 *   - Services & session state: {@link AppointmentService}, {@link SlotService}, {@link DoctorService},
 *     {@link BookingDraft}
 *   - Utilities: {@link CsrfTokens}, {@link Flash}, {@link Forms}, {@link WebErrors}
 *   - Views & redirects: {@code /WEB-INF/views/book.jsp}, {@code /book/done} ({@link BookingDoneServlet}),
 *     {@code /slots} ({@link SlotListServlet})
 */
@WebServlet("/book")
public class BookingServlet extends HttpServlet {

    @Inject private BookingDraft bookingDraft;
    @Inject private SlotService slotService;
    @Inject private DoctorService doctorService;
    @Inject private AppointmentService appointmentService;

    /**
     * Validates selected doctor/date/time query parameters, confirms the slot is still open in
     * {@link SlotService}, initializes the session {@link BookingDraft}, and forwards to
     * {@code /WEB-INF/views/book.jsp} (or redirects PRG to {@code /slots} with a flash notice).
     *
     * @param request  incoming HTTP GET request carrying {@code doctorId}, {@code date}, and {@code start}
     * @param response outgoing HTTP response
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        var errors = new HashMap<String, String>();
        // Parse required slot-selection parameters from query string.
        Long doctorId = Forms.positiveLong(request, "doctorId", "doctor", errors);
        LocalDate date = parseDate(request.getParameter("date"));
        LocalDateTime start = parseDateTime(request.getParameter("start"));
        // Redirect back to slot discovery when any selection parameter is missing or malformed.
        if (doctorId == null || date == null || start == null) {
            Flash.put(request, "slotNotice", "Select a doctor, date, and open time slot before booking.");
            response.sendRedirect(request.getContextPath() + "/slots");
            return;
        }
        // Verify live slot availability before letting the patient enter contact details.
        boolean stillOpen;
        try {
            stillOpen = slotService.findOpenSlots(doctorId, date).stream()
                    .map(AvailableSlot::startTime).anyMatch(start::equals);
        } catch (RuntimeException unavailable) {
            // Surface controlled domain reason via flash notice and return to the slot board.
            Flash.put(request, "slotNotice", WebErrors.message(unavailable));
            response.sendRedirect(request.getContextPath() + "/slots?doctorId=" + doctorId + "&date=" + date);
            return;
        }
        // Guard against stale links whose slot was booked or closed in the meantime.
        if (!stillOpen) {
            Flash.put(request, "slotNotice", "That slot is no longer available. Please choose another time.");
            response.sendRedirect(request.getContextPath() + "/slots?doctorId=" + doctorId + "&date=" + date);
            return;
        }
        // Populate session BookingDraft, bind model attributes + CSRF token, and forward to booking form.
        bookingDraft.selectSlot(doctorId, date, start);
        request.setAttribute("draft", bookingDraft);
        request.setAttribute("doctor", doctorService.findPublicDoctor(doctorId));
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        request.getRequestDispatcher("/WEB-INF/views/book.jsp").forward(request, response);
    }

    /**
     * Validates submitted patient contact fields, delegates transactional reservation to
     * {@link AppointmentService#book}, clears {@link BookingDraft}, stores the receipt in
     * {@link Flash}, and sends a PRG redirect to {@code /book/done} (or re-renders {@code book.jsp}
     * with field/concurrency errors).
     *
     * @param request  incoming HTTP POST request (CSRF-verified by {@link tn.clinic.web.filter.CsrfFilter})
     * @param response outgoing HTTP response
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        var errors = new HashMap<String, String>();
        // Allow hidden form fields to refresh the selected slot inside the session draft when present.
        Long submittedDoctorId = parseOptionalPositiveLong(request.getParameter("doctorId"));
        LocalDateTime submittedStart = parseDateTime(request.getParameter("startTime"));
        if (submittedDoctorId != null && submittedStart != null) {
            bookingDraft.selectSlot(submittedDoctorId, submittedStart.toLocalDate(), submittedStart);
        }
        // Validate mandatory patient contact details via Forms and InputValidation rules.
        String name = Forms.required(request, "patientName", "Patient name", errors);
        String phone = Forms.requiredPhone(request, "patientPhone", "Phone number", errors);
        String email = Forms.requiredGmail(request, "patientEmail", "Email", errors);
        if (name.length() > 120) errors.put("patientName", "Patient name must be at most 120 characters.");
        // Preserve entered fields in BookingDraft so validation or 409 errors retain form inputs.
        String draftEmailRaw = request.getParameter("patientEmail");
        bookingDraft.setPatientDetails(name, phone, draftEmailRaw == null ? email : draftEmailRaw.trim());
        // Ensure the session draft still references a chosen doctor and start slot.
        if (bookingDraft.getDoctorId() == null || bookingDraft.getStartTime() == null) {
            errors.put("booking", "Your booking draft expired. Select a time again.");
        }
        // Re-render form with HTTP 400 when any input validation error was recorded.
        if (!errors.isEmpty()) {
            showForm(request, response, errors, HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        try {
            // Pass optional session Actor (null for anonymous public booking; staff identity if signed in).
            Object candidate = request.getSession(false) == null ? null
                    : request.getSession(false).getAttribute("actor");
            Actor actor = candidate instanceof Actor value ? value : null;
            // Execute pessimistic-locked atomic booking inside AppointmentService.
            var confirmation = appointmentService.book(actor, new AppointmentRequest(
                    bookingDraft.getDoctorId(), bookingDraft.getStartTime(), name, phone, email));
            // Clear draft, put one-time confirmation into Flash, and redirect PRG to /book/done.
            bookingDraft.clear();
            Flash.put(request, "bookingConfirmation", confirmation);
            response.sendRedirect(request.getContextPath() + "/book/done");
        } catch (RuntimeException failure) {
            // Map concurrency/business conflicts (e.g., 409 Overlap/LockTimeout) safely back onto the form.
            request.setAttribute("error", WebErrors.message(failure));
            showForm(request, response, errors, WebErrors.status(failure));
        }
    }

    /**
     * Rebuilds display attributes for the booking form and forwards to
     * {@code /WEB-INF/views/book.jsp} with the specified HTTP status code.
     *
     * @param request  current HTTP request
     * @param response current HTTP response
     * @param errors   field-level validation messages
     * @param status   HTTP status code (e.g. 400 or 409)
     */
    private void showForm(HttpServletRequest request, HttpServletResponse response,
                          HashMap<String, String> errors, int status)
            throws ServletException, IOException {
        response.setStatus(status);
        Long doctorId = bookingDraft.getDoctorId();
        request.setAttribute("draft", bookingDraft);
        request.setAttribute("doctor", doctorService.findPublicDoctor(doctorId));
        request.setAttribute("errors", errors);
        request.setAttribute("csrfToken", CsrfTokens.ensureToken(request));
        // Forward back to the booking form view with preserved draft and errors.
        request.getRequestDispatcher("/WEB-INF/views/book.jsp").forward(request, response);
    }

    /**
     * Parses a positive optional ID passed in a hidden form field.
     *
     * @param value raw parameter string
     * @return positive {@link Long}, or {@code null} when blank or invalid
     */
    private Long parseOptionalPositiveLong(String value) {
        try {
            if (value == null || value.isBlank()) return null;
            long parsed = Long.parseLong(value.trim());
            return parsed > 0 ? parsed : null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /**
     * Parses an ISO local date without letting malformed input escape as a server error.
     *
     * @param value raw date string
     * @return parsed {@link LocalDate}, or {@code null} on failure
     */
    private LocalDate parseDate(String value) {
        try { return LocalDate.parse(value == null ? "" : value); }
        catch (RuntimeException exception) { return null; }
    }

    /**
     * Parses the exact ISO local date-time start value supplied by the slot picker.
     *
     * @param value raw date-time string
     * @return parsed {@link LocalDateTime}, or {@code null} on failure
     */
    private LocalDateTime parseDateTime(String value) {
        try { return LocalDateTime.parse(value == null ? "" : value); }
        catch (RuntimeException exception) { return null; }
    }
}
