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

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Mockito unit tests verifying {@link AppointmentService} business rules in isolation
 * from JPA/DB persistence:
 *   - Booking guards (past timestamps, phone/Gmail rules, doctor lock, slot grid, overlap)
 *   - Patient 1-hour cancellation cutoff vs. Reception cancellation & rescheduling rules
 *   - Masked cancellation lookup previews and bearer-code hiding from Doctor portal
 *   - Doctor/Reception dashboard metrics, daily timelines, and schedule authorization
 *
 * Verifies:
 *   - {@link tn.clinic.service.AppointmentService}
 *   - Collaborates with {@link ClinicConfig}, {@link AuthorizationService}, {@link CodeGenerator}, and mocked repositories
 * ============================================================
 */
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

    /** Initializes AppointmentService with mocked repositories, fixed 08:00 Tunis clock, and mock collaborators. */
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

    /** Verifies valid booking passes all guards, normalizes contact info, and persists BOOKED status. */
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

    /** Ensures overlapping active appointments fail with OverlapException without saving. */
    @Test void overlappingAppointmentIsRejectedBeforeSave() {
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(activeDoctor());
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of(period(
                now.plusHours(1), now.plusHours(5))));
        when(appointments.countOverlapping(eq(3L), any(), any())).thenReturn(1L);
        assertThrows(OverlapException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", "+21620123456", "patient@gmail.com")));
        verify(appointments, never()).save(any());
    }

    /** Ensures past start times fail validation before acquiring any PESSIMISTIC_WRITE lock. */
    @Test void bookingInThePastIsRejectedBeforeTakingTheDoctorLock() {
        assertThrows(InvalidTimeRangeException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.minusMinutes(1), "Patient", "+21620123456", "patient@gmail.com")));
        verify(doctors, never()).findByIdForUpdate(any(), anyInt());
        verify(appointments, never()).save(any());
    }

    /** Ensures blank phone numbers and non-Gmail addresses fail validation before acquiring any doctor lock. */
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

    /** Ensures authenticated DOCTOR accounts are blocked with 403 when trying to create bookings. */
    @Test void doctorCannotSubmitAReceptionOnlyBooking() {
        Actor doctor = new Actor(10L, "doctor@gmail.com", Role.DOCTOR);

        assertThrows(ForbiddenOperationException.class, () -> service.book(doctor,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", "+21620123456", "patient@gmail.com")));

        verify(doctors, never()).findByIdForUpdate(any(), anyInt());
        verify(appointments, never()).save(any());
    }

    /** Ensures unknown doctorId throws ResourceNotFoundException prior to checking availability. */
    @Test void missingDoctorIsNotFoundAndDoesNotCheckAvailability() {
        when(doctors.findByIdForUpdate(404L, 5_000)).thenReturn(null);
        assertThrows(ResourceNotFoundException.class, () -> service.book(null,
                new AppointmentRequest(404L, now.plusHours(2), "Patient", "+21620123456", "patient@gmail.com")));
        verify(periods, never()).findByDoctorAndInterval(any(), any(), any());
        verify(appointments, never()).save(any());
    }

    /** Ensures requested booking interval outside availability windows raises OutsideAvailabilityException. */
    @Test void bookingOutsideAvailabilityIsRejectedBeforeOverlapQuery() {
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(activeDoctor());
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of());
        assertThrows(OutsideAvailabilityException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", "+21620123456", "patient@gmail.com")));
        verify(appointments, never()).countOverlapping(any(), any(), any());
        verify(appointments, never()).save(any());
    }

    /** Ensures off-grid start times inside an open availability window are rejected as unlisted slots. */
    @Test void bookingAtAnUnlistedStartInsideAvailabilityIsRejected() {
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(activeDoctor());
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of(period(
                now.plusHours(1), now.plusHours(5))));

        assertThrows(OutsideAvailabilityException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2).plusMinutes(5), "Patient", "+21620123456", "patient@gmail.com")));

        verify(appointments, never()).countOverlapping(any(), any(), any());
        verify(appointments, never()).save(any());
    }

    /** Ensures the final slot ending right at the availability boundary is accepted when aligned with slot grid. */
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

    /** Ensures unknown bearer cancellation code raises ResourceNotFoundException. */
    @Test void unknownCancellationCodeIsNotFound() {
        when(appointments.findByCode("unknown")).thenReturn(null);
        assertThrows(ResourceNotFoundException.class, () -> service.cancel("unknown"));
    }

    /** Ensures patient self-cancellation inside the 1-hour cutoff throws CancellationWindowClosedException. */
    @Test void cancellationIsRejectedInsideTheOneHourWindow() {
        Appointment appointment = appointmentAt(now.plusMinutes(30));
        when(appointments.findByCode("code")).thenReturn(appointment);
        assertThrows(CancellationWindowClosedException.class, () -> service.cancel("code"));
        assertEquals(AppointmentStatus.BOOKED, appointment.getStatus());
    }

    /** Ensures cancelling an already-CANCELLED appointment is idempotent even inside the 1h cutoff. */
    @Test void cancellationOfAlreadyCancelledAppointmentIsIdempotent() {
        Appointment appointment = appointmentAt(now.plusMinutes(30));
        appointment.setStatus(AppointmentStatus.CANCELLED);
        when(appointments.findByCode("code")).thenReturn(appointment);
        assertDoesNotThrow(() -> service.cancel("code"));
        assertEquals(AppointmentStatus.CANCELLED, appointment.getStatus());
    }

    /** Ensures valid patient self-cancellation outside 1h acquires doctor lock, refreshes entity, and cancels. */
    @Test void cancellationBeforeTheOneHourCutoffChangesTheStatus() {
        Appointment appointment = appointmentAt(now.plusHours(2));
        when(appointments.findByCode("code")).thenReturn(appointment);
        assertDoesNotThrow(() -> service.cancel("code"));
        assertEquals(AppointmentStatus.CANCELLED, appointment.getStatus());
        assertFalse(appointment.isReceptionActionRequired());
        verify(appointments).refresh(appointment);
        verify(doctors).findByIdForUpdate(3L, 5_000);
    }

    /** Ensures Reception cancellation refreshes appointment state under lock before transitioning to CANCELLED. */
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

    /** Ensures patient self-cancellation of a started appointment is rejected with CancellationWindowClosedException. */
    @Test void cancellationOfAnAlreadyStartedAppointmentIsRejected() {
        Appointment appointment = appointmentAt(now.minusMinutes(1));
        when(appointments.findByCode("code")).thenReturn(appointment);
        assertThrows(CancellationWindowClosedException.class, () -> service.cancel("code"));
        assertEquals(AppointmentStatus.BOOKED, appointment.getStatus());
    }

    /** Ensures Reception cannot cancel passed/at-start visits while still permitted inside the 1h future window. */
    @Test void receptionCannotCancelStartedOrPassedAppointmentsButAllowsFutureInsideOneHour() {
        Actor reception = new Actor(40L, "reception@example.test", Role.RECEPTION);

        // Started 1 minute ago -> rejected.
        Appointment passedBooking = appointmentAt(now.minusMinutes(1));
        passedBooking.setStatus(AppointmentStatus.RECEPTION_ACTION_REQUIRED);
        passedBooking.setReceptionActionRequired(true);
        when(appointments.findByCode("PAST-CODE")).thenReturn(passedBooking);
        assertThrows(tn.clinic.service.exception.AppointmentConflictException.class,
                () -> service.cancelForReception(reception, "PAST-CODE"));
        assertEquals(AppointmentStatus.RECEPTION_ACTION_REQUIRED, passedBooking.getStatus());

        // Exact start timestamp boundary -> rejected.
        Appointment boundaryBooking = appointmentAt(now);
        when(appointments.findByCode("NOW-CODE")).thenReturn(boundaryBooking);
        assertThrows(tn.clinic.service.exception.AppointmentConflictException.class,
                () -> service.cancelForReception(reception, "NOW-CODE"));
        assertEquals(AppointmentStatus.BOOKED, boundaryBooking.getStatus());

        // 30m in the future (inside patient cutoff, before start) -> Reception allowed.
        Appointment upcomingNearBooking = appointmentAt(now.plusMinutes(30));
        when(appointments.findByCode("NEAR-CODE")).thenReturn(upcomingNearBooking);
        assertDoesNotThrow(() -> service.cancelForReception(reception, "NEAR-CODE"));
        assertEquals(AppointmentStatus.CANCELLED, upcomingNearBooking.getStatus());
    }

    /** Ensures Reception rescheduling is rejected on passed appointments before taking any doctor lock. */
    @Test void receptionCannotReschedulePassedAppointment() {
        User receptionUser = new User();
        receptionUser.setId(40L);
        receptionUser.setRole(Role.RECEPTION);
        receptionUser.setActive(true);
        when(users.findById(40L)).thenReturn(receptionUser);

        Appointment passedBooking = appointmentAt(now.minusMinutes(10));
        passedBooking.setId(95L);
        passedBooking.setStatus(AppointmentStatus.BOOKED);
        when(appointments.findByIdWithDetails(95L)).thenReturn(passedBooking);

        assertThrows(tn.clinic.service.exception.AppointmentConflictException.class,
                () -> service.rescheduleForReception(
                        new Actor(40L, "reception@example.test", Role.RECEPTION),
                        95L,
                        3L,
                        now.plusHours(3)));
        assertEquals(AppointmentStatus.BOOKED, passedBooking.getStatus());
        verify(doctors, never()).findByIdForUpdate(any(), anyInt());
        verify(appointments, never()).save(any());
    }

    /** Verifies DoctorDashboardStats aggregates repository counts and next upcoming appointment for owning doctor. */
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

    /** Ensures appointment detail strips bearer cancel code for doctors, exposes it to Reception, and guards ownership. */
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

        // Doctor receives details without bearer cancel code.
        var doctorDetail = service.getAppointmentDetail(
                new Actor(10L, "doctor@example.test", Role.DOCTOR), 77L);
        assertNull(doctorDetail.code(), "Doctor portal must not expose the patient bearer code");
        assertEquals("Patient A", doctorDetail.patientName());

        // Reception receives full details including bearer cancel code.
        var receptionDetail = service.getAppointmentDetail(
                new Actor(99L, "reception@example.test", Role.RECEPTION), 77L);
        assertEquals("SECRET-BEARER-CODE", receptionDetail.code());

        // Foreign doctor is rejected with ForbiddenOperationException.
        assertThrows(ForbiddenOperationException.class, () -> service.getAppointmentDetail(
                new Actor(999L, "other@example.test", Role.DOCTOR), 77L));
    }

    /** Verifies ReceptionDashboardStats aggregates clinic-wide appointment and active-doctor counters. */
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

    /** Verifies Reception rescheduling supersedes the follow-up row to RESCHEDULED and saves a BOOKED replacement. */
    @Test void rescheduleForReceptionMovesConflictToRescheduledAndBooksReplacement() {
        // Arrange: flagged follow-up conflict and open target availability window 3h-6h ahead.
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

        // Act
        var result = service.rescheduleForReception(
                new Actor(40L, "reception@example.test", Role.RECEPTION), 77L, 3L, newStart);

        // Assert: original marked RESCHEDULED & linked; new BOOKED replacement saved with fresh code.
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

    /** Ensures terminal RESCHEDULED rows reject subsequent patient cancel, Reception cancel, and reschedule calls. */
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

    /** Verifies lookupForCancellation masks patient initials and adjusts cancellable flag/message around 1h cutoff. */
    @Test void lookupForCancellationMasksPatientNameAndRespectsCutoff() {
        Doctor doctor = activeDoctor();
        doctor.setSpecialty(new tn.clinic.model.Specialty("Cardiology"));

        // Case 1: >1h ahead -> cancellable with masked full name.
        Appointment openBooking = appointmentAt(now.plusHours(3));
        openBooking.setDoctor(doctor);
        openBooking.setCode("CODE-OPEN-1234567890");
        openBooking.setPatientName("Amira Ben Salem");
        when(appointments.findByCode("CODE-OPEN-1234567890")).thenReturn(openBooking);

        var openPreview = service.lookupForCancellation("CODE-OPEN-1234567890");
        assertEquals("A*** B*** S***", openPreview.maskedPatientName());
        assertEquals("Cardiology", openPreview.specialty());
        assertTrue(openPreview.cancellable());

        // Case 2: <1h ahead -> non-cancellable with contact-reception guidance.
        Appointment lateBooking = appointmentAt(now.plusMinutes(40));
        lateBooking.setDoctor(doctor);
        lateBooking.setCode("CODE-LATE-1234567890");
        lateBooking.setPatientName("Youssef");
        when(appointments.findByCode("CODE-LATE-1234567890")).thenReturn(lateBooking);

        var latePreview = service.lookupForCancellation("CODE-LATE-1234567890");
        assertEquals("Y***", latePreview.maskedPatientName());
        assertFalse(latePreview.cancellable());
        assertTrue(latePreview.cutoffMessage().contains("contact reception"));

        // Case 3: started in the past -> non-cancellable with already-passed notice.
        Appointment passedBooking = appointmentAt(now.minusMinutes(15));
        passedBooking.setDoctor(doctor);
        passedBooking.setCode("CODE-PAST-1234567890");
        passedBooking.setPatientName("Salma");
        when(appointments.findByCode("CODE-PAST-1234567890")).thenReturn(passedBooking);

        var passedPreview = service.lookupForCancellation("CODE-PAST-1234567890");
        assertFalse(passedPreview.cancellable());
        assertTrue(passedPreview.cutoffMessage().contains("already passed"));
    }

    /** Verifies dailyTimeline interleaves BOOKED, AVAILABLE, and BREAK segments and enforces doctor ownership. */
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

    /** Verifies scheduleFor permits owning doctor and Reception while blocking foreign doctors (403) and null actors (401). */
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

    /** Fixture builder creating an active 30-min Doctor linked to user id 10. */
    private Doctor activeDoctor() {
        User user = new User(); user.setId(10L); user.setFullName("Dr Test"); user.setActive(true); user.setRole(Role.DOCTOR);
        Doctor doctor = new Doctor(); doctor.setId(3L); doctor.setUser(user); doctor.setConsultationMinutes(30);
        return doctor;
    }

    /** Fixture builder creating a BOOKED 30-min Appointment starting at {@code start}. */
    private Appointment appointmentAt(LocalDateTime start) {
        Appointment appointment = new Appointment(); appointment.setCode("code");
        appointment.setStartTime(start); appointment.setEndTime(start.plusMinutes(30));
        appointment.setDoctor(activeDoctor());
        appointment.setStatus(AppointmentStatus.BOOKED); return appointment;
    }

    /** Fixture builder creating an AvailabilitySlot window. */
    private AvailabilitySlot period(LocalDateTime start, LocalDateTime end) {
        AvailabilitySlot period = new AvailabilitySlot();
        period.setStartTime(start);
        period.setEndTime(end);
        return period;
    }

    /** Reflective field injector wiring mocks and fixed configs onto AppointmentService. */
    private void inject(String name, Object value) throws Exception {
        Field field = AppointmentService.class.getDeclaredField(name); field.setAccessible(true); field.set(service, value);
    }
}
