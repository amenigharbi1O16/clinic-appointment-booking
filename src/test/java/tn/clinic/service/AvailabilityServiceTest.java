package tn.clinic.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.clinic.model.Appointment;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.model.AvailabilitySlot;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.model.User;
import tn.clinic.repository.AppointmentRepository;
import tn.clinic.repository.AvailabilitySlotRepository;
import tn.clinic.repository.DoctorRepository;
import tn.clinic.security.Actor;
import tn.clinic.service.exception.AvailabilityConflictException;
import tn.clinic.service.exception.InvalidTimeRangeException;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Mockito unit tests verifying {@link AvailabilityService} period management,
 * pessimistic doctor locking, overlap prevention, and automatic Reception
 * follow-up flagging/healing when availability windows change.
 *
 * Verifies:
 *   - {@link tn.clinic.service.AvailabilityService}
 *   - Collaborates with {@link ClinicConfig}, {@link AuthorizationService}, and mocked repositories
 * ============================================================
 */
class AvailabilityServiceTest {
    private AvailabilityService service;
    private DoctorRepository doctors;
    private AvailabilitySlotRepository periods;
    private AppointmentRepository appointments;
    private AuthorizationService authorization;
    private final Actor reception = new Actor(40L, "reception@example.test", Role.RECEPTION);
    private final LocalDateTime now = LocalDateTime.of(2026, 5, 12, 8, 0);

    /** Initializes AvailabilityService with mocked repositories, AuthorizationService, and fixed clock. */
    @BeforeEach
    void setUp() throws Exception {
        service = new AvailabilityService();
        doctors = mock(DoctorRepository.class);
        periods = mock(AvailabilitySlotRepository.class);
        appointments = mock(AppointmentRepository.class);
        authorization = mock(AuthorizationService.class);
        inject("doctorRepository", doctors);
        inject("availabilitySlotRepository", periods);
        inject("appointmentRepository", appointments);
        inject("authorizationService", authorization);
        inject("clinicConfig", new ClinicConfig(Clock.fixed(
                Instant.parse("2026-05-12T07:00:00Z"), ZoneId.of("Africa/Tunis"))));
    }

    /** Ensures overlapping availability windows throw AvailabilityConflictException before persistence. */
    @Test
    void overlappingAvailabilityPeriodIsRejectedBeforeItIsSaved() {
        LocalDateTime start = now.plusHours(1);
        LocalDateTime end = now.plusHours(2);
        Doctor doctor = activeDoctor();
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(doctor);
        when(periods.findByDoctorAndInterval(3L, start, end)).thenReturn(List.of(new AvailabilitySlot()));

        assertThrows(AvailabilityConflictException.class,
                () -> service.addPeriod(reception, 3L, start, end));

        verify(periods, never()).save(any());
        verifyNoInteractions(appointments);
    }

    /** Ensures valid availability periods verify Reception role, acquire doctor lock, save, and refresh flags. */
    @Test
    void validReceptionPeriodIsSavedAndExistingFlagsAreRechecked() {
        LocalDateTime start = now.plusHours(1);
        LocalDateTime end = now.plusHours(3);
        Doctor doctor = activeDoctor();
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(doctor);
        when(periods.findByDoctorAndInterval(3L, start, end)).thenReturn(List.of());
        when(appointments.findFutureForAvailabilityCheck(3L, now)).thenReturn(List.of());

        service.addPeriod(reception, 3L, start, end);

        var saved = org.mockito.ArgumentCaptor.forClass(AvailabilitySlot.class);
        verify(periods).save(saved.capture());
        assertSame(doctor, saved.getValue().getDoctor());
        assertEquals(start, saved.getValue().getStartTime());
        assertEquals(end, saved.getValue().getEndTime());
        verify(authorization).requireRole(reception, Role.RECEPTION);
        verify(doctors).refreshLinkedUser(doctor);
    }

    /** Ensures an inactive doctor detected after lock acquisition fails with ResourceNotFoundException. */
    @Test
    void inactiveDoctorCannotRestoreAvailabilityAfterItsLockIsAcquired() {
        Doctor doctor = activeDoctor();
        doctor.getUser().setActive(false);
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(doctor);

        assertThrows(tn.clinic.service.exception.ResourceNotFoundException.class,
                () -> service.addPeriod(reception, 3L, now.plusHours(1), now.plusHours(2)));

        verify(doctors).refreshLinkedUser(doctor);
        verify(periods, never()).save(any());
        verify(appointments, never()).findFutureForAvailabilityCheck(any(), any());
    }

    /** Ensures zero-length or cross-midnight periods fail validation before touching repositories. */
    @Test
    void invalidOrCrossMidnightPeriodIsRejectedBeforeRepositoryAccess() {
        LocalDateTime start = now.plusHours(1);

        assertThrows(InvalidTimeRangeException.class,
                () -> service.addPeriod(reception, 3L, start, start));
        assertThrows(InvalidTimeRangeException.class,
                () -> service.addPeriod(reception, 3L, start, start.plusDays(1)));

        verifyNoInteractions(doctors, periods, appointments, authorization);
    }

    /** Ensures deleting uncovered availability moves future BOOKED appointments to RECEPTION_ACTION_REQUIRED. */
    @Test
    void removingAvailabilityMovesBookedAppointmentOutOfBookedToReceptionActionRequired() {
        // Arrange: slot 5 covers a future BOOKED appointment that will lose coverage on delete.
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setId(5L);
        slot.setDoctor(activeDoctor());
        LocalDateTime appointmentStart = now.plusHours(3);
        Appointment appointment = new Appointment();
        appointment.setStartTime(appointmentStart);
        appointment.setEndTime(appointmentStart.plusMinutes(30));
        appointment.setStatus(AppointmentStatus.BOOKED);
        when(periods.findById(5L)).thenReturn(slot);
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(activeDoctor());
        when(appointments.findFutureForAvailabilityCheck(3L, now)).thenReturn(List.of(appointment));
        when(periods.existsCoveringInterval(3L, appointmentStart, appointmentStart.plusMinutes(30)))
                .thenReturn(false);

        // Act
        service.removePeriod(reception, 5L);

        // Assert: slot removed and appointment flagged for Reception follow-up.
        verify(periods).delete(slot);
        assertEquals(AppointmentStatus.RECEPTION_ACTION_REQUIRED, appointment.getStatus());
        assertTrue(appointment.isReceptionActionRequired());
    }

    /** Ensures restoring coverage heals a flagged appointment back to BOOKED when no conflict took its slot. */
    @Test void restoringAvailabilityHealsConflictUnlessAnotherBookingTookTheSlot() {
        // Arrange: previously uncovered appointment marked RECEPTION_ACTION_REQUIRED with zero overlaps.
        Doctor doctor = activeDoctor();
        LocalDateTime start = now.plusHours(3);
        Appointment conflict = new Appointment();
        conflict.setStartTime(start);
        conflict.setEndTime(start.plusMinutes(30));
        conflict.setId(44L);
        conflict.setCode("original-booking-code");
        conflict.setPatientName("Original Patient");
        conflict.setStatus(AppointmentStatus.RECEPTION_ACTION_REQUIRED);
        conflict.setReceptionActionRequired(true);

        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(doctor);
        when(periods.findByDoctorAndInterval(3L, start.minusHours(1), start.plusHours(1))).thenReturn(List.of());
        when(appointments.findFutureForAvailabilityCheck(3L, now)).thenReturn(List.of(conflict));
        when(periods.existsCoveringInterval(3L, start, start.plusMinutes(30))).thenReturn(true);
        when(appointments.countOverlapping(3L, start, start.plusMinutes(30))).thenReturn(0L);

        // Act
        service.addPeriod(reception, 3L, start.minusHours(1), start.plusHours(1));

        // Assert: appointment healed in place without creating a duplicate row.
        assertEquals(AppointmentStatus.BOOKED, conflict.getStatus());
        assertFalse(conflict.isReceptionActionRequired());
        assertEquals(44L, conflict.getId());
        assertEquals("original-booking-code", conflict.getCode());
        assertEquals("Original Patient", conflict.getPatientName());
        verify(appointments, never()).save(any());
    }

    /** Ensures flagged appointments remain RECEPTION_ACTION_REQUIRED if another active booking now overlaps. */
    @Test void conflictingBookedAppointmentKeepsFollowUpOpenWhenAvailabilityReturns() {
        Doctor doctor = activeDoctor();
        LocalDateTime start = now.plusHours(3);
        Appointment conflict = new Appointment();
        conflict.setStartTime(start);
        conflict.setEndTime(start.plusMinutes(30));
        conflict.setStatus(AppointmentStatus.RECEPTION_ACTION_REQUIRED);
        conflict.setReceptionActionRequired(true);

        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(doctor);
        when(periods.findByDoctorAndInterval(3L, start.minusHours(1), start.plusHours(1))).thenReturn(List.of());
        when(appointments.findFutureForAvailabilityCheck(3L, now)).thenReturn(List.of(conflict));
        when(periods.existsCoveringInterval(3L, start, start.plusMinutes(30))).thenReturn(true);
        when(appointments.countOverlapping(3L, start, start.plusMinutes(30))).thenReturn(1L);

        service.addPeriod(reception, 3L, start.minusHours(1), start.plusHours(1));

        assertEquals(AppointmentStatus.RECEPTION_ACTION_REQUIRED, conflict.getStatus());
        assertTrue(conflict.isReceptionActionRequired());
        verify(appointments, never()).save(any());
    }

    /** Ensures RECEPTION_ACTION_REQUIRED rows with inconsistent boolean flag are normalized without auto-healing. */
    @Test void inconsistentFollowUpFlagDoesNotMakeAppointmentEligibleForRestoration() {
        Doctor doctor = activeDoctor();
        LocalDateTime start = now.plusHours(3);
        Appointment conflict = new Appointment();
        conflict.setStartTime(start);
        conflict.setEndTime(start.plusMinutes(30));
        conflict.setStatus(AppointmentStatus.RECEPTION_ACTION_REQUIRED);
        conflict.setReceptionActionRequired(false);

        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(doctor);
        when(periods.findByDoctorAndInterval(3L, start.minusHours(1), start.plusHours(1))).thenReturn(List.of());
        when(appointments.findFutureForAvailabilityCheck(3L, now)).thenReturn(List.of(conflict));
        when(periods.existsCoveringInterval(3L, start, start.plusMinutes(30))).thenReturn(true);

        service.addPeriod(reception, 3L, start.minusHours(1), start.plusHours(1));

        assertEquals(AppointmentStatus.RECEPTION_ACTION_REQUIRED, conflict.getStatus());
        assertTrue(conflict.isReceptionActionRequired());
        verify(appointments, never()).countOverlapping(any(), any(), any());
    }

    /** Ensures a doctor can resize their own availability period without tripping self-overlap. */
    @Test void doctorMayUpdateOwnAvailabilityPeriodWithoutSiblingOverlap() throws Exception {
        inject("authorizationService", new AuthorizationService());
        Doctor doctor = activeDoctor();
        AvailabilitySlot existing = new AvailabilitySlot();
        existing.setId(5L);
        existing.setDoctor(doctor);
        existing.setStartTime(now.plusHours(1));
        existing.setEndTime(now.plusHours(3));

        when(doctors.findByUserId(30L)).thenReturn(doctor);
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(doctor);
        when(periods.findById(5L)).thenReturn(existing);
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of(existing));
        when(appointments.findFutureForAvailabilityCheck(eq(3L), any())).thenReturn(List.of());

        service.updatePeriod(new Actor(30L, "doctor@example.test", Role.DOCTOR),
                5L, now.plusHours(2), now.plusHours(5));

        assertEquals(now.plusHours(2), existing.getStartTime());
        assertEquals(now.plusHours(5), existing.getEndTime());
    }

    /** Ensures updatePeriod blocks overlaps against sibling slots and blocks foreign doctors with 403. */
    @Test void updatePeriodRejectsOverlappingSiblingOrForeignDoctor() throws Exception {
        // Arrange: existing slot 5 and sibling slot 6 for doctor 3.
        inject("authorizationService", new AuthorizationService());
        Doctor doctor = activeDoctor();
        AvailabilitySlot existing = new AvailabilitySlot();
        existing.setId(5L);
        existing.setDoctor(doctor);
        existing.setStartTime(now.plusHours(1));
        existing.setEndTime(now.plusHours(3));
        AvailabilitySlot sibling = new AvailabilitySlot();
        sibling.setId(6L);
        sibling.setDoctor(doctor);
        sibling.setStartTime(now.plusHours(4));
        sibling.setEndTime(now.plusHours(6));

        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(doctor);
        when(periods.findById(5L)).thenReturn(existing);
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of(existing, sibling));

        // Assert sibling overlap fails with AvailabilityConflictException.
        assertThrows(AvailabilityConflictException.class, () -> service.updatePeriod(
                reception, 5L, now.plusHours(2), now.plusHours(5)));

        // Assert foreign doctor actor fails with ForbiddenOperationException.
        User foreignUser = new User();
        foreignUser.setId(99L);
        foreignUser.setRole(Role.DOCTOR);
        Doctor foreignDoctor = new Doctor();
        foreignDoctor.setId(9L);
        foreignDoctor.setUser(foreignUser);
        when(doctors.findByUserId(99L)).thenReturn(foreignDoctor);

        assertThrows(tn.clinic.service.exception.ForbiddenOperationException.class, () -> service.updatePeriod(
                new Actor(99L, "other@example.test", Role.DOCTOR), 5L, now.plusHours(2), now.plusHours(3)));
    }

    /** Fixture builder creating an active 30-min Doctor linked to user id 30. */
    private Doctor activeDoctor() {
        User user = new User();
        user.setId(30L);
        user.setFullName("Dr Test");
        user.setActive(true);
        user.setRole(Role.DOCTOR);
        Doctor doctor = new Doctor();
        doctor.setId(3L);
        doctor.setUser(user);
        doctor.setConsultationMinutes(30);
        return doctor;
    }

    /** Reflective field injector used to wire mocks and fixed ClinicConfig onto AvailabilityService. */
    private void inject(String name, Object value) throws Exception {
        Field field = AvailabilityService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(service, value);
    }
}
