package tn.clinic.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.clinic.domain.AppointmentRequest;
import tn.clinic.model.Appointment;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.model.AvailabilitySlot;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.model.User;
import tn.clinic.repository.AppointmentRepository;
import tn.clinic.repository.AvailabilitySlotRepository;
import tn.clinic.repository.DoctorRepository;
import tn.clinic.repository.UserRepository;
import tn.clinic.security.Actor;
import tn.clinic.service.exception.CancellationWindowClosedException;
import tn.clinic.service.exception.ForbiddenOperationException;
import tn.clinic.service.exception.InvalidTimeRangeException;
import tn.clinic.service.exception.OverlapException;
import tn.clinic.service.exception.OutsideAvailabilityException;
import tn.clinic.service.exception.ResourceNotFoundException;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Mockito unit tests isolate service decisions from the persistence provider. */
class AppointmentServiceTest {
    private AppointmentService service;
    private DoctorRepository doctors;
    private AppointmentRepository appointments;
    private AvailabilitySlotRepository periods;
    private UserRepository users;
    private ClinicConfig config;
    private CodeGenerator codes;
    private AuthorizationService authorization;
    private final LocalDateTime now = LocalDateTime.of(2026, 5, 12, 8, 0);

    @BeforeEach void setUp() throws Exception {
        service = new AppointmentService();
        doctors = mock(DoctorRepository.class);
        appointments = mock(AppointmentRepository.class);
        periods = mock(AvailabilitySlotRepository.class);
        users = mock(UserRepository.class);
        config = new ClinicConfig(Clock.fixed(Instant.parse("2026-05-12T07:00:00Z"), ZoneId.of("Africa/Tunis")));
        codes = mock(CodeGenerator.class);
        authorization = mock(AuthorizationService.class);
        when(doctors.findByIdForUpdate(anyLong(), anyInt())).thenReturn(activeDoctor());
        inject("doctorRepository", doctors); inject("appointmentRepository", appointments);
        inject("availabilitySlotRepository", periods); inject("userRepository", users);
        inject("clinicConfig", config); inject("codeGenerator", codes); inject("authorizationService", authorization);
    }

    @Test void bookSavesOneAppointmentAfterEveryGuardPasses() {
        Doctor doctor = activeDoctor();
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(doctor);
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of(period(
                now.plusHours(1), now.plusHours(5))));
        when(appointments.countOverlapping(eq(3L), any(), any())).thenReturn(0L);
        when(codes.nextCode()).thenReturn("secure-code-1234567890");
        when(appointments.findByCode(anyString())).thenReturn(null);
        var result = service.book(null, new AppointmentRequest(
                3L, now.plusHours(2), "Patient", " +216 20 123 456 ", "  Amira.Patient@Gmail.Com  "));
        assertEquals("secure-code-1234567890", result.code());
        verify(appointments).save(argThat(a -> a.getStatus() == AppointmentStatus.BOOKED
                && a.getStartTime().equals(now.plusHours(2))
                && a.getEndTime().equals(now.plusHours(2).plusMinutes(30))
                && "+216 20 123 456".equals(a.getPatientPhone())
                && "amira.patient@gmail.com".equals(a.getPatientEmail())));
    }

    @Test void overlappingAppointmentIsRejectedBeforeSave() {
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(activeDoctor());
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of(period(
                now.plusHours(1), now.plusHours(5))));
        when(appointments.countOverlapping(eq(3L), any(), any())).thenReturn(1L);
        assertThrows(OverlapException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", "+21620123456", "patient@gmail.com")));
        verify(appointments, never()).save(any());
    }

    @Test void bookingInThePastIsRejectedBeforeTakingTheDoctorLock() {
        assertThrows(InvalidTimeRangeException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.minusMinutes(1), "Patient", "+21620123456", "patient@gmail.com")));
        verify(doctors, never()).findByIdForUpdate(any(), anyInt());
        verify(appointments, never()).save(any());
    }

    @Test void missingPhoneOrNonGmailEmailIsRejectedBeforeTakingTheDoctorLock() {
        assertThrows(InvalidTimeRangeException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", null, "patient@gmail.com")));
        assertThrows(InvalidTimeRangeException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", "   ", "patient@gmail.com")));
        assertThrows(InvalidTimeRangeException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", "+21620123456", null)));
        assertThrows(InvalidTimeRangeException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", "+21620123456", "   ")));
        assertThrows(InvalidTimeRangeException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", "+21620123456", "not-an-email")));
        assertThrows(InvalidTimeRangeException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", "+21620123456", "patient@yahoo.com")));
        verify(doctors, never()).findByIdForUpdate(any(), anyInt());
        verify(appointments, never()).save(any());
    }

    @Test void doctorCannotSubmitAReceptionOnlyBooking() {
        Actor doctor = new Actor(10L, "doctor@gmail.com", Role.DOCTOR);

        assertThrows(ForbiddenOperationException.class, () -> service.book(doctor,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", "+21620123456", "patient@gmail.com")));

        verify(doctors, never()).findByIdForUpdate(any(), anyInt());
        verify(appointments, never()).save(any());
    }

    @Test void missingDoctorIsNotFoundAndDoesNotCheckAvailability() {
        when(doctors.findByIdForUpdate(404L, 5_000)).thenReturn(null);
        assertThrows(ResourceNotFoundException.class, () -> service.book(null,
                new AppointmentRequest(404L, now.plusHours(2), "Patient", "+21620123456", "patient@gmail.com")));
        verify(periods, never()).findByDoctorAndInterval(any(), any(), any());
        verify(appointments, never()).save(any());
    }

    @Test void bookingOutsideAvailabilityIsRejectedBeforeOverlapQuery() {
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(activeDoctor());
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of());
        assertThrows(OutsideAvailabilityException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", "+21620123456", "patient@gmail.com")));
        verify(appointments, never()).countOverlapping(any(), any(), any());
        verify(appointments, never()).save(any());
    }

    @Test void bookingAtAnUnlistedStartInsideAvailabilityIsRejected() {
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(activeDoctor());
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of(period(
                now.plusHours(1), now.plusHours(5))));

        assertThrows(OutsideAvailabilityException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2).plusMinutes(5), "Patient", "+21620123456", "patient@gmail.com")));

        verify(appointments, never()).countOverlapping(any(), any(), any());
        verify(appointments, never()).save(any());
    }

    @Test void bookingAtTheAvailabilityEndBoundaryIsAllowedWhenItMatchesTheSlotGrid() {
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(activeDoctor());
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of(period(
                now.plusHours(1), now.plusHours(2).plusMinutes(30))));
        when(appointments.countOverlapping(eq(3L), any(), any())).thenReturn(0L);
        when(codes.nextCode()).thenReturn("secure-code-1234567890");
        when(appointments.findByCode(anyString())).thenReturn(null);

        var confirmation = service.book(null, new AppointmentRequest(
                3L, now.plusHours(2), "Patient", "+21620123456", "patient@gmail.com"));

        assertEquals(now.plusHours(2).plusMinutes(30), confirmation.endTime());
        verify(appointments).save(any());
    }

    @Test void unknownCancellationCodeIsNotFound() {
        when(appointments.findByCode("unknown")).thenReturn(null);
        assertThrows(ResourceNotFoundException.class, () -> service.cancel("unknown"));
    }

    @Test void cancellationIsRejectedInsideTheOneHourWindow() {
        Appointment appointment = appointmentAt(now.plusMinutes(30));
        when(appointments.findByCode("code")).thenReturn(appointment);
        assertThrows(CancellationWindowClosedException.class, () -> service.cancel("code"));
        assertEquals(AppointmentStatus.BOOKED, appointment.getStatus());
    }

    @Test void cancellationOfAlreadyCancelledAppointmentIsIdempotent() {
        Appointment appointment = appointmentAt(now.plusMinutes(30));
        appointment.setStatus(AppointmentStatus.CANCELLED);
        when(appointments.findByCode("code")).thenReturn(appointment);
        assertDoesNotThrow(() -> service.cancel("code"));
        assertEquals(AppointmentStatus.CANCELLED, appointment.getStatus());
    }

    @Test void cancellationBeforeTheOneHourCutoffChangesTheStatus() {
        Appointment appointment = appointmentAt(now.plusHours(2));
        when(appointments.findByCode("code")).thenReturn(appointment);
        assertDoesNotThrow(() -> service.cancel("code"));
        assertEquals(AppointmentStatus.CANCELLED, appointment.getStatus());
        assertFalse(appointment.isReceptionActionRequired());
        verify(appointments).refresh(appointment);
        verify(doctors).findByIdForUpdate(3L, 5_000);
    }

    @Test void receptionCancellationRefreshesAfterLockAndRecordsOnlyConfirmedCancellation() {
        Actor reception = new Actor(40L, "reception@example.test", Role.RECEPTION);
        Appointment appointment = appointmentAt(now.plusHours(2));
        appointment.setStatus(AppointmentStatus.RECEPTION_ACTION_REQUIRED);
        appointment.setReceptionActionRequired(true);
        when(appointments.findByCode("code")).thenReturn(appointment);
        doAnswer(invocation -> {
            appointment.setStatus(AppointmentStatus.BOOKED);
            appointment.setReceptionActionRequired(false);
            return null;
        }).when(appointments).refresh(appointment);

        service.cancelForReception(reception, "code");

        assertEquals(AppointmentStatus.CANCELLED, appointment.getStatus());
        assertFalse(appointment.isReceptionActionRequired());
        verify(appointments).refresh(appointment);
        verify(doctors).findByIdForUpdate(3L, 5_000);
    }

    @Test void cancellationOfAnAlreadyStartedAppointmentIsRejected() {
        Appointment appointment = appointmentAt(now.minusMinutes(1));
        when(appointments.findByCode("code")).thenReturn(appointment);
        assertThrows(CancellationWindowClosedException.class, () -> service.cancel("code"));
        assertEquals(AppointmentStatus.BOOKED, appointment.getStatus());
    }

    @Test void doctorDashboardReturnsRealCountsAndNextAppointmentForOwningDoctor() {
        Doctor doctor = activeDoctor();
        Appointment next = appointmentAt(now.plusHours(2));
        next.setId(55L);
        next.setDoctor(doctor);
        next.setPatientName("Next Patient");
        when(doctors.findByUserIdWithDetails(10L)).thenReturn(doctor);
        when(appointments.countBookedByDoctorAndRange(eq(3L), any(), any())).thenReturn(2L);
        when(appointments.countUpcomingBookedByDoctor(3L, now)).thenReturn(4L);
        when(periods.countActiveFrom(3L, now)).thenReturn(3L);
        when(appointments.countConflictsByDoctorFrom(3L, now)).thenReturn(1L);
        when(appointments.findNextBookedByDoctor(3L, now)).thenReturn(next);

        var stats = service.doctorDashboard(new Actor(10L, "doctor@example.test", Role.DOCTOR));

        assertEquals(2L, stats.todayAppointmentsCount());
        assertEquals(4L, stats.upcomingAppointmentsCount());
        assertEquals(3L, stats.activeAvailabilityCount());
        assertEquals(1L, stats.conflictAppointmentsCount());
        assertNotNull(stats.nextAppointment());
        assertEquals("Next Patient", stats.nextAppointment().patientName());
    }

    @Test void appointmentDetailHidesCancelCodeFromDoctorAndEnforcesOwnership() throws Exception {
        inject("authorizationService", new AuthorizationService());
        Doctor doctor = activeDoctor();
        doctor.setSpecialty(new tn.clinic.model.Specialty("Cardiology"));
        Appointment appointment = appointmentAt(now.plusHours(2));
        appointment.setId(77L);
        appointment.setDoctor(doctor);
        appointment.setCode("SECRET-BEARER-CODE");
        appointment.setPatientName("Patient A");
        when(appointments.findByIdWithDetails(77L)).thenReturn(appointment);

        var doctorDetail = service.getAppointmentDetail(
                new Actor(10L, "doctor@example.test", Role.DOCTOR), 77L);
        assertNull(doctorDetail.code(), "Doctor portal must not expose the patient bearer code");
        assertEquals("Patient A", doctorDetail.patientName());

        var receptionDetail = service.getAppointmentDetail(
                new Actor(99L, "reception@example.test", Role.RECEPTION), 77L);
        assertEquals("SECRET-BEARER-CODE", receptionDetail.code());

        assertThrows(ForbiddenOperationException.class, () -> service.getAppointmentDetail(
                new Actor(999L, "other@example.test", Role.DOCTOR), 77L));
    }

    @Test void receptionDashboardAggregatesClinicCounts() {
        when(appointments.countBookedBetween(any(), any())).thenReturn(5L);
        when(appointments.countUpcomingBooked(now)).thenReturn(11L);
        when(appointments.countByStatus(AppointmentStatus.CANCELLED)).thenReturn(2L);
        when(appointments.countByStatus(AppointmentStatus.RESCHEDULED)).thenReturn(3L);
        when(appointments.countReceptionFollowUps(now)).thenReturn(1L);
        when(doctors.countActiveDoctors()).thenReturn(3L);

        var stats = service.receptionDashboard(new Actor(40L, "reception@example.test", Role.RECEPTION));

        assertEquals(5L, stats.todayAppointmentsCount());
        assertEquals(11L, stats.upcomingAppointmentsCount());
        assertEquals(2L, stats.cancelledAppointmentsCount());
        assertEquals(3L, stats.rescheduledAppointmentsCount());
        assertEquals(1L, stats.followUpsCount());
        assertEquals(3L, stats.activeDoctorsCount());
    }

    @Test void rescheduleForReceptionMovesConflictToRescheduledAndBooksReplacement() {
        User receptionUser = new User();
        receptionUser.setId(40L);
        receptionUser.setRole(Role.RECEPTION);
        receptionUser.setActive(true);
        receptionUser.setFullName("Reception Desk");

        Doctor originalDoctor = activeDoctor();
        originalDoctor.setSpecialty(new tn.clinic.model.Specialty("Cardiology"));

        Appointment conflict = appointmentAt(now.plusHours(2));
        conflict.setId(77L);
        conflict.setDoctor(originalDoctor);
        conflict.setPatientName("Amira Ben Salem");
        conflict.setPatientPhone("+21622000111");
        conflict.setPatientEmail("amira@example.test");
        conflict.setStatus(AppointmentStatus.RECEPTION_ACTION_REQUIRED);
        conflict.setReceptionActionRequired(true);

        LocalDateTime newStart = now.plusHours(4);
        when(users.findById(40L)).thenReturn(receptionUser);
        when(appointments.findByIdWithDetails(77L)).thenReturn(conflict);
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(originalDoctor);
        when(periods.findByDoctorAndInterval(eq(3L), any(), any()))
                .thenReturn(List.of(period(now.plusHours(3), now.plusHours(6))));
        when(appointments.countOverlapping(eq(3L), any(), any())).thenReturn(0L);
        when(codes.nextCode()).thenReturn("RESCHEDULED-CODE-123");
        when(appointments.findByCode("RESCHEDULED-CODE-123")).thenReturn(null);

        var result = service.rescheduleForReception(
                new Actor(40L, "reception@example.test", Role.RECEPTION), 77L, 3L, newStart);

        assertEquals(AppointmentStatus.RESCHEDULED, conflict.getStatus());
        assertFalse(conflict.isReceptionActionRequired());
        assertNotNull(conflict.getRescheduledTo());
        assertEquals("RESCHEDULED-CODE-123", result.confirmation().code());
        assertEquals(newStart, result.confirmation().startTime());
        verify(appointments).save(argThat(saved ->
                saved.getStatus() == AppointmentStatus.BOOKED
                        && !saved.isReceptionActionRequired()
                        && "Amira Ben Salem".equals(saved.getPatientName())
                        && "RESCHEDULED-CODE-123".equals(saved.getCode())));
    }

    @Test void cancelAndRescheduleRejectAlreadyRescheduledAppointments() {
        Appointment alreadyRescheduled = appointmentAt(now.plusHours(4));
        alreadyRescheduled.setId(88L);
        alreadyRescheduled.setDoctor(activeDoctor());
        alreadyRescheduled.setStatus(AppointmentStatus.RESCHEDULED);

        when(appointments.findByCode("OLD-CODE")).thenReturn(alreadyRescheduled);
        when(appointments.findByIdWithDetails(88L)).thenReturn(alreadyRescheduled);
        User receptionUser = new User();
        receptionUser.setId(40L);
        receptionUser.setRole(Role.RECEPTION);
        receptionUser.setActive(true);
        when(users.findById(40L)).thenReturn(receptionUser);

        assertThrows(tn.clinic.service.exception.AppointmentConflictException.class,
                () -> service.cancel("OLD-CODE"));
        assertThrows(tn.clinic.service.exception.AppointmentConflictException.class,
                () -> service.cancelForReception(new Actor(40L, "rec@test", Role.RECEPTION), "OLD-CODE"));
        assertThrows(tn.clinic.service.exception.AppointmentConflictException.class,
                () -> service.rescheduleForReception(
                        new Actor(40L, "rec@test", Role.RECEPTION), 88L, 3L, now.plusHours(5)));
    }

    @Test void lookupForCancellationMasksPatientNameAndRespectsCutoff() {
        Doctor doctor = activeDoctor();
        doctor.setSpecialty(new tn.clinic.model.Specialty("Cardiology"));

        Appointment openBooking = appointmentAt(now.plusHours(3));
        openBooking.setDoctor(doctor);
        openBooking.setCode("CODE-OPEN-1234567890");
        openBooking.setPatientName("Amira Ben Salem");
        when(appointments.findByCode("CODE-OPEN-1234567890")).thenReturn(openBooking);

        var openPreview = service.lookupForCancellation("CODE-OPEN-1234567890");
        assertEquals("A*** B*** S***", openPreview.maskedPatientName());
        assertEquals("Cardiology", openPreview.specialty());
        assertTrue(openPreview.cancellable());

        Appointment lateBooking = appointmentAt(now.plusMinutes(40));
        lateBooking.setDoctor(doctor);
        lateBooking.setCode("CODE-LATE-1234567890");
        lateBooking.setPatientName("Youssef");
        when(appointments.findByCode("CODE-LATE-1234567890")).thenReturn(lateBooking);

        var latePreview = service.lookupForCancellation("CODE-LATE-1234567890");
        assertEquals("Y***", latePreview.maskedPatientName());
        assertFalse(latePreview.cancellable());
    }

    @Test void dailyTimelineCombinesBookedAvailableAndBreakEntriesWithOwnershipGuard() throws Exception {
        inject("authorizationService", new AuthorizationService());
        Doctor doctor = activeDoctor();
        java.time.LocalDate date = now.toLocalDate();
        var morning = period(date.atTime(9, 0), date.atTime(10, 0));
        var lateMorning = period(date.atTime(11, 0), date.atTime(11, 30));
        Appointment booked = appointmentAt(date.atTime(9, 0));
        booked.setId(77L);
        booked.setDoctor(doctor);
        booked.setPatientName("Amira Ben Salem");

        when(doctors.findByUserId(10L)).thenReturn(doctor);
        when(doctors.findById(3L)).thenReturn(doctor);
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of(lateMorning, morning));
        when(appointments.findActiveByDoctorAndDay(eq(3L), any(), any())).thenReturn(List.of(booked));

        var timeline = service.dailyTimeline(new Actor(10L, "doctor@example.test", Role.DOCTOR), null, date);
        assertEquals(4, timeline.size());
        assertEquals("BOOKED", timeline.get(0).kind());
        assertEquals("AVAILABLE", timeline.get(1).kind());
        assertEquals("BREAK", timeline.get(2).kind());
        assertEquals("AVAILABLE", timeline.get(3).kind());

        assertThrows(ForbiddenOperationException.class, () -> service.dailyTimeline(
                new Actor(10L, "doctor@example.test", Role.DOCTOR), 99L, date));
    }

    @Test void scheduleForAllowsOwnDoctorAndReceptionWhileBlockingForeignDoctorAndAnonymous() throws Exception {
        inject("authorizationService", new AuthorizationService());
        Doctor doctor = activeDoctor();
        java.time.LocalDate date = now.toLocalDate();
        Appointment booked = appointmentAt(date.atTime(9, 0));
        booked.setId(91L);
        booked.setDoctor(doctor);
        booked.setPatientName("Schedule Patient");

        when(doctors.findByUserId(10L)).thenReturn(doctor);
        when(doctors.findById(3L)).thenReturn(doctor);
        when(appointments.findActiveByDoctorAndDay(eq(3L), any(), any())).thenReturn(List.of(booked));

        Actor ownDoctor = new Actor(10L, "doctor@example.test", Role.DOCTOR);
        var doctorEntries = service.scheduleFor(ownDoctor, 3L, date);
        assertEquals(1, doctorEntries.size());
        assertEquals("Schedule Patient", doctorEntries.get(0).patientName());

        Actor reception = new Actor(40L, "reception@example.test", Role.RECEPTION);
        var receptionEntries = service.scheduleFor(reception, 3L, date);
        assertEquals(1, receptionEntries.size());

        assertThrows(ForbiddenOperationException.class, () -> service.scheduleFor(ownDoctor, 99L, date));
        assertThrows(tn.clinic.service.exception.AuthenticationRequiredException.class,
                () -> service.scheduleFor(null, 3L, date));
    }

    private Doctor activeDoctor() {
        User user = new User(); user.setId(10L); user.setFullName("Dr Test"); user.setActive(true); user.setRole(Role.DOCTOR);
        Doctor doctor = new Doctor(); doctor.setId(3L); doctor.setUser(user); doctor.setConsultationMinutes(30);
        return doctor;
    }

    private Appointment appointmentAt(LocalDateTime start) {
        Appointment appointment = new Appointment(); appointment.setCode("code");
        appointment.setStartTime(start); appointment.setEndTime(start.plusMinutes(30));
        appointment.setDoctor(activeDoctor());
        appointment.setStatus(AppointmentStatus.BOOKED); return appointment;
    }

    private AvailabilitySlot period(LocalDateTime start, LocalDateTime end) {
        AvailabilitySlot period = new AvailabilitySlot();
        period.setStartTime(start);
        period.setEndTime(end);
        return period;
    }

    private void inject(String name, Object value) throws Exception {
        Field field = AppointmentService.class.getDeclaredField(name); field.setAccessible(true); field.set(service, value);
    }
}
