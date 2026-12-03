package tn.clinic.web.servlet;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tn.clinic.domain.AppointmentDetail;
import tn.clinic.domain.AppointmentRequest;
import tn.clinic.domain.BookingConfirmation;
import tn.clinic.domain.CancellationPreview;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.model.Role;
import tn.clinic.security.Actor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.BookingDraft;
import tn.clinic.service.ClinicConfig;
import tn.clinic.service.DoctorService;
import tn.clinic.service.SlotService;
import tn.clinic.service.UserService;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Mockito Servlet unit tests verifying server-side form validation, Gmail
 * normalization, PRG redirects, and passed-appointment action disabling across
 * public and staff-facing Servlets.
 *
 * Verifies:
 *   - {@link tn.clinic.web.servlet.BookingServlet}
 *   - {@link tn.clinic.web.servlet.ReceptionBookingServlet}
 *   - {@link tn.clinic.web.servlet.UserAdminServlet}
 *   - {@link tn.clinic.web.servlet.CancelServlet}
 *   - {@link tn.clinic.web.servlet.StaffAppointmentDetailServlet}
 *   - {@link tn.clinic.web.servlet.ReceptionRescheduleServlet}
 * ============================================================
 */
class FormValidationServletTest {

    /** Ensures BookingServlet rejects blank phone / non-Gmail inputs with HTTP 400 before calling service. */
    @Test
    @SuppressWarnings("unchecked")
    void publicBookingServletRejectsMissingPhoneAndNonGmailBeforeCallingService() throws Exception {
        // Arrange: wire BookingServlet with real BookingDraft and mocked services.
        BookingServlet servlet = new BookingServlet();
        BookingDraft draft = new BookingDraft();
        AppointmentService appointmentService = mock(AppointmentService.class);
        DoctorService doctorService = mock(DoctorService.class);
        inject(servlet, "bookingDraft", draft);
        inject(servlet, "appointmentService", appointmentService);
        inject(servlet, "doctorService", doctorService);
        inject(servlet, "slotService", mock(SlotService.class));

        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(req.getSession(true)).thenReturn(session);
        when(session.getAttribute("csrfToken")).thenReturn("csrf-tok");
        when(req.getRequestDispatcher("/WEB-INF/views/book.jsp")).thenReturn(dispatcher);
        when(req.getParameter("doctorId")).thenReturn("3");
        when(req.getParameter("startTime")).thenReturn("2030-05-13T09:00");
        when(req.getParameter("patientName")).thenReturn("Amira Ben Salem");
        when(req.getParameter("patientPhone")).thenReturn("   ");
        when(req.getParameter("patientEmail")).thenReturn("amira@yahoo.com");

        // Act: submit invalid public booking POST.
        servlet.doPost(req, resp);

        // Assert: HTTP 400 validation map populated and AppointmentService never invoked.
        verify(resp).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        var errorsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(req).setAttribute(eq("errors"), errorsCaptor.capture());
        Map<String, String> errors = errorsCaptor.getValue();
        assertTrue(errors.containsKey("patientPhone"));
        assertTrue(errors.containsKey("patientEmail"));
        verifyNoInteractions(appointmentService);
    }

    /** Ensures valid BookingServlet submission trims/normalizes phone and Gmail before PRG redirect. */
    @Test
    void publicBookingServletNormalizesGmailAndBooksValidPatient() throws Exception {
        // Arrange: configure BookingServlet and stub successful service confirmation.
        BookingServlet servlet = new BookingServlet();
        BookingDraft draft = new BookingDraft();
        AppointmentService appointmentService = mock(AppointmentService.class);
        inject(servlet, "bookingDraft", draft);
        inject(servlet, "appointmentService", appointmentService);
        inject(servlet, "doctorService", mock(DoctorService.class));
        inject(servlet, "slotService", mock(SlotService.class));

        when(appointmentService.book(isNull(), any())).thenReturn(new BookingConfirmation(
                "code-1234567890123456", "Dr. Ahmed",
                LocalDateTime.of(2030, 5, 13, 9, 0), LocalDateTime.of(2030, 5, 13, 9, 30), "Amira"));

        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        when(req.getSession(false)).thenReturn(session);
        when(req.getSession(true)).thenReturn(session);
        when(session.getAttribute("csrfToken")).thenReturn("csrf-tok");
        when(req.getContextPath()).thenReturn("/clinic-booking");
        when(req.getParameter("doctorId")).thenReturn("3");
        when(req.getParameter("startTime")).thenReturn("2030-05-13T09:00");
        when(req.getParameter("patientName")).thenReturn("Amira Ben Salem");
        when(req.getParameter("patientPhone")).thenReturn(" +216 20 123 456 ");
        when(req.getParameter("patientEmail")).thenReturn("  Amira.Salem@Gmail.Com ");

        // Act
        servlet.doPost(req, resp);

        // Assert: normalized payload sent to AppointmentService and browser redirected to /book/done.
        var reqCaptor = ArgumentCaptor.forClass(AppointmentRequest.class);
        verify(appointmentService).book(isNull(), reqCaptor.capture());
        assertEquals("+216 20 123 456", reqCaptor.getValue().patientPhone());
        assertEquals("amira.salem@gmail.com", reqCaptor.getValue().patientEmail());
        verify(resp).sendRedirect("/clinic-booking/book/done");
    }

    /** Ensures ReceptionBookingServlet requires valid patient phone and Gmail even for walk-in/staff bookings. */
    @Test
    @SuppressWarnings("unchecked")
    void receptionBookingServletRequiresPatientPhoneAndGmail() throws Exception {
        // Arrange: configure ReceptionBookingServlet with fixed ClinicConfig and mocked lookups.
        ReceptionBookingServlet servlet = new ReceptionBookingServlet();
        BookingDraft draft = new BookingDraft();
        AppointmentService appointmentService = mock(AppointmentService.class);
        DoctorService doctorService = mock(DoctorService.class);
        SlotService slotService = mock(SlotService.class);
        when(doctorService.findPublicDoctors(any())).thenReturn(List.of());
        when(doctorService.findPublicSpecialties()).thenReturn(List.of());
        inject(servlet, "bookingDraft", draft);
        inject(servlet, "appointmentService", appointmentService);
        inject(servlet, "doctorService", doctorService);
        inject(servlet, "slotService", slotService);
        inject(servlet, "clinicConfig", new ClinicConfig(Clock.fixed(
                Instant.parse("2026-05-12T07:00:00Z"), ZoneId.of("Africa/Tunis"))));

        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(req.getAttribute("actor")).thenReturn(new Actor(1L, "reception@gmail.com", Role.RECEPTION));
        when(req.getSession(true)).thenReturn(session);
        when(session.getAttribute("csrfToken")).thenReturn("csrf-tok");
        when(req.getRequestDispatcher("/WEB-INF/views/reception/book.jsp")).thenReturn(dispatcher);
        when(req.getParameter("doctorId")).thenReturn("3");
        when(req.getParameter("date")).thenReturn("2030-05-13");
        when(req.getParameter("startTime")).thenReturn("2030-05-13T09:00");
        when(req.getParameter("patientName")).thenReturn("Youssef Trabelsi");
        when(req.getParameter("patientPhone")).thenReturn("");
        when(req.getParameter("patientEmail")).thenReturn("");

        // Act
        servlet.doPost(req, resp);

        // Assert: HTTP 400 and field errors on both phone and email without calling service.
        verify(resp).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        var errorsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(req).setAttribute(eq("errors"), errorsCaptor.capture());
        Map<String, String> errors = errorsCaptor.getValue();
        assertTrue(errors.containsKey("patientPhone"));
        assertTrue(errors.containsKey("patientEmail"));
        verifyNoInteractions(appointmentService);
    }

    /** Verifies UserAdminServlet enforces Gmail/password rules on doctor creation and normalizes valid Reception input. */
    @Test
    @SuppressWarnings("unchecked")
    void userAdminServletValidatesGmailAndStrongPasswordRules() throws Exception {
        // Arrange: configure UserAdminServlet with mocked services.
        UserAdminServlet servlet = new UserAdminServlet();
        UserService userService = mock(UserService.class);
        DoctorService doctorService = mock(DoctorService.class);
        when(userService.listStaff(any())).thenReturn(List.of());
        when(userService.listSpecialties(any())).thenReturn(List.of());
        when(doctorService.findAllDoctorsForReception(any())).thenReturn(List.of());
        inject(servlet, "userService", userService);
        inject(servlet, "doctorService", doctorService);

        Actor reception = new Actor(1L, "reception@gmail.com", Role.RECEPTION);
        HttpServletRequest badReq = mock(HttpServletRequest.class);
        HttpServletResponse badResp = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(badReq.getAttribute("actor")).thenReturn(reception);
        when(badReq.getSession(true)).thenReturn(session);
        when(session.getAttribute("csrfToken")).thenReturn("csrf-tok");
        when(badReq.getRequestDispatcher("/WEB-INF/views/reception/users.jsp")).thenReturn(dispatcher);
        when(badReq.getParameter("operation")).thenReturn("createDoctor");
        when(badReq.getParameter("fullName")).thenReturn("Dr. Sami");
        when(badReq.getParameter("email")).thenReturn("sami@outlook.com");
        when(badReq.getParameter("password")).thenReturn("weakpass");
        when(badReq.getParameter("specialtyId")).thenReturn("1");
        when(badReq.getParameter("consultationMinutes")).thenReturn("30");

        // Act 1: invalid outlook email + weak password on createDoctor.
        servlet.doPost(badReq, badResp);

        // Assert 1: HTTP 400 with docEmail/docPassword errors and no service creation call.
        verify(badResp).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        var errorsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(badReq).setAttribute(eq("errors"), errorsCaptor.capture());
        Map<String, String> errors = errorsCaptor.getValue();
        assertTrue(errors.containsKey("docEmail"));
        assertTrue(errors.containsKey("docPassword"));
        verify(userService, never()).createDoctor(any(), any(), any(), any(), anyLong(), anyInt());

        // Arrange 2: valid Reception creation with mixed-case/whitespace Gmail.
        HttpServletRequest goodReq = mock(HttpServletRequest.class);
        HttpServletResponse goodResp = mock(HttpServletResponse.class);
        when(goodReq.getAttribute("actor")).thenReturn(reception);
        when(goodReq.getSession(true)).thenReturn(session);
        when(goodReq.getContextPath()).thenReturn("/clinic-booking");
        when(goodReq.getParameter("operation")).thenReturn("createReception");
        when(goodReq.getParameter("fullName")).thenReturn("Nadia Mansouri");
        when(goodReq.getParameter("email")).thenReturn("  Nadia.Mansouri@Gmail.Com ");
        when(goodReq.getParameter("password")).thenReturn("Passw1_a");

        // Act 2
        servlet.doPost(goodReq, goodResp);

        // Assert 2: lowercased email forwarded to UserService and PRG redirect sent.
        verify(userService).createReceptionist(reception, "nadia.mansouri@gmail.com", "Passw1_a", "Nadia Mansouri");
        verify(goodResp).sendRedirect("/clinic-booking/reception/users?roleFilter=ALL");
    }

    /** Ensures CancelServlet, StaffAppointmentDetailServlet, and ReceptionRescheduleServlet disable actions on past appointments. */
    @Test
    void passedAppointmentsDisableReceptionCancelAndRescheduleActionsInServlets() throws Exception {
        // Arrange: fixed clock at 2026-05-12T10:00Z with appointment already started 30m earlier.
        ClinicConfig fixedConfig = new ClinicConfig(
                Clock.fixed(Instant.parse("2026-05-12T10:00:00Z"), ZoneId.of("Africa/Tunis")));
        LocalDateTime now = fixedConfig.now();
        LocalDateTime pastStart = now.minusMinutes(30);
        AppointmentService appointmentService = mock(AppointmentService.class);
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute("csrfToken")).thenReturn("csrf-tok");

        // Check CancelServlet under /reception/cancel disables receptionCancellable for passed visits.
        CancelServlet cancelServlet = new CancelServlet();
        inject(cancelServlet, "appointmentService", appointmentService);
        inject(cancelServlet, "clinicConfig", fixedConfig);
        when(appointmentService.lookupForCancellation("PAST-CODE")).thenReturn(new CancellationPreview(
                "PAST-CODE", "Dr. Ahmed", "Cardiology", pastStart, pastStart.plusMinutes(30),
                "A***", AppointmentStatus.BOOKED, false, "Already passed.", null));
        HttpServletRequest cancelReq = mock(HttpServletRequest.class);
        HttpServletResponse cancelResp = mock(HttpServletResponse.class);
        RequestDispatcher cancelDisp = mock(RequestDispatcher.class);
        when(cancelReq.getParameter("code")).thenReturn("PAST-CODE");
        when(cancelReq.getServletPath()).thenReturn("/reception/cancel");
        when(cancelReq.getSession(true)).thenReturn(session);
        when(cancelReq.getRequestDispatcher("/WEB-INF/views/cancel.jsp")).thenReturn(cancelDisp);
        cancelServlet.doGet(cancelReq, cancelResp);
        verify(cancelReq).setAttribute("receptionCancellable", false);

        // Stub appointment detail lookup for the remaining staff servlets.
        AppointmentDetail pastDetail = new AppointmentDetail(
                77L, 3L, "Dr. Ahmed", "Cardiology", pastStart, pastStart.plusMinutes(30),
                "Patient", "+21620000000", "patient@gmail.com", AppointmentStatus.BOOKED,
                pastStart.minusHours(2), false, null, "PAST-CODE", null, null);
        when(appointmentService.getAppointmentDetail(any(), eq(77L))).thenReturn(pastDetail);

        // Check StaffAppointmentDetailServlet flags passed=true on past BOOKED appointments.
        StaffAppointmentDetailServlet detailServlet = new StaffAppointmentDetailServlet();
        inject(detailServlet, "appointmentService", appointmentService);
        inject(detailServlet, "clinicConfig", fixedConfig);
        HttpServletRequest detailReq = mock(HttpServletRequest.class);
        HttpServletResponse detailResp = mock(HttpServletResponse.class);
        RequestDispatcher detailDisp = mock(RequestDispatcher.class);
        when(detailReq.getAttribute("actor")).thenReturn(new Actor(1L, "rec@gmail.com", Role.RECEPTION));
        when(detailReq.getParameter("id")).thenReturn("77");
        when(detailReq.getSession(true)).thenReturn(session);
        when(detailReq.getRequestDispatcher("/WEB-INF/views/staff/appointment-detail.jsp")).thenReturn(detailDisp);
        detailServlet.doGet(detailReq, detailResp);
        verify(detailReq).setAttribute("passed", true);

        // Check ReceptionRescheduleServlet flags passed=true and reschedulable=false.
        DoctorService doctorService = mock(DoctorService.class);
        SlotService slotService = mock(SlotService.class);
        when(doctorService.findPublicSpecialties()).thenReturn(List.of());
        when(doctorService.findPublicDoctors(null)).thenReturn(List.of());
        ReceptionRescheduleServlet rescheduleServlet = new ReceptionRescheduleServlet();
        inject(rescheduleServlet, "appointmentService", appointmentService);
        inject(rescheduleServlet, "doctorService", doctorService);
        inject(rescheduleServlet, "slotService", slotService);
        inject(rescheduleServlet, "clinicConfig", fixedConfig);
        HttpServletRequest reschReq = mock(HttpServletRequest.class);
        HttpServletResponse reschResp = mock(HttpServletResponse.class);
        RequestDispatcher reschDisp = mock(RequestDispatcher.class);
        when(reschReq.getAttribute("actor")).thenReturn(new Actor(1L, "rec@gmail.com", Role.RECEPTION));
        when(reschReq.getParameter("id")).thenReturn("77");
        when(reschReq.getSession(true)).thenReturn(session);
        when(reschReq.getRequestDispatcher("/WEB-INF/views/reception/reschedule.jsp")).thenReturn(reschDisp);
        rescheduleServlet.doGet(reschReq, reschResp);
        verify(reschReq).setAttribute("passed", true);
        verify(reschReq).setAttribute("reschedulable", false);
    }

    /** Reflective field injector used to supply mocks into CDI-managed Servlet fields during unit tests. */
    private static void inject(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
