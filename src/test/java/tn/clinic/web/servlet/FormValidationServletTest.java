package tn.clinic.web.servlet;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tn.clinic.domain.AppointmentRequest;
import tn.clinic.domain.BookingConfirmation;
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

/** Verifies backend Servlet form validation for patient contact fields, Gmail emails, and passwords. */
class FormValidationServletTest {

    @Test
    @SuppressWarnings("unchecked")
    void publicBookingServletRejectsMissingPhoneAndNonGmailBeforeCallingService() throws Exception {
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

        servlet.doPost(req, resp);

        verify(resp).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        var errorsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(req).setAttribute(eq("errors"), errorsCaptor.capture());
        Map<String, String> errors = errorsCaptor.getValue();
        assertTrue(errors.containsKey("patientPhone"));
        assertTrue(errors.containsKey("patientEmail"));
        verifyNoInteractions(appointmentService);
    }

    @Test
    void publicBookingServletNormalizesGmailAndBooksValidPatient() throws Exception {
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

        servlet.doPost(req, resp);

        var reqCaptor = ArgumentCaptor.forClass(AppointmentRequest.class);
        verify(appointmentService).book(isNull(), reqCaptor.capture());
        assertEquals("+216 20 123 456", reqCaptor.getValue().patientPhone());
        assertEquals("amira.salem@gmail.com", reqCaptor.getValue().patientEmail());
        verify(resp).sendRedirect("/clinic-booking/book/done");
    }

    @Test
    @SuppressWarnings("unchecked")
    void receptionBookingServletRequiresPatientPhoneAndGmail() throws Exception {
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

        servlet.doPost(req, resp);

        verify(resp).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        var errorsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(req).setAttribute(eq("errors"), errorsCaptor.capture());
        Map<String, String> errors = errorsCaptor.getValue();
        assertTrue(errors.containsKey("patientPhone"));
        assertTrue(errors.containsKey("patientEmail"));
        verifyNoInteractions(appointmentService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void userAdminServletValidatesGmailAndStrongPasswordRules() throws Exception {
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

        servlet.doPost(badReq, badResp);

        verify(badResp).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        var errorsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(badReq).setAttribute(eq("errors"), errorsCaptor.capture());
        Map<String, String> errors = errorsCaptor.getValue();
        assertTrue(errors.containsKey("docEmail"));
        assertTrue(errors.containsKey("docPassword"));
        verify(userService, never()).createDoctor(any(), any(), any(), any(), anyLong(), anyInt());

        HttpServletRequest goodReq = mock(HttpServletRequest.class);
        HttpServletResponse goodResp = mock(HttpServletResponse.class);
        when(goodReq.getAttribute("actor")).thenReturn(reception);
        when(goodReq.getSession(true)).thenReturn(session);
        when(goodReq.getContextPath()).thenReturn("/clinic-booking");
        when(goodReq.getParameter("operation")).thenReturn("createReception");
        when(goodReq.getParameter("fullName")).thenReturn("Nadia Mansouri");
        when(goodReq.getParameter("email")).thenReturn("  Nadia.Mansouri@Gmail.Com ");
        when(goodReq.getParameter("password")).thenReturn("Passw1_a");

        servlet.doPost(goodReq, goodResp);

        verify(userService).createReceptionist(reception, "nadia.mansouri@gmail.com", "Passw1_a", "Nadia Mansouri");
        verify(goodResp).sendRedirect("/clinic-booking/reception/users?roleFilter=ALL");
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
