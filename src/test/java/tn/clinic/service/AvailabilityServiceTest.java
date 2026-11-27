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

/** Verifies availability conflict handling and preservation/flagging of existing bookings. */
class AvailabilityServiceTest {
    private AvailabilityService service;
    private DoctorRepository doctors;
    private AvailabilitySlotRepository periods;
    private AppointmentRepository appointments;
    private AuthorizationService authorization;
    private final Actor reception = new Actor(40L, "reception@example.test", Role.RECEPTION);
    private final LocalDateTime now = LocalDateTime.of(2026, 5, 12, 8, 0);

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

    @Test
    void validReceptionPeriodIsSavedAndExistingFlagsAreRechecked() {
        LocalDateTime start = now.plusHours(1);
        LocalDateTime end = now.plusHours(3);
        Doctor doctor = activeDoctor();
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(doctor);
        when(periods.findByDoctorAndInterval(3L, start, end)).thenReturn(List.of());
        when(appointments.findFutureBookedByDoctor(3L, now)).thenReturn(List.of());

        service.addPeriod(reception, 3L, start, end);

        var saved = org.mockito.ArgumentCaptor.forClass(AvailabilitySlot.class);
        verify(periods).save(saved.capture());
        assertSame(doctor, saved.getValue().getDoctor());
        assertEquals(start, saved.getValue().getStartTime());
        assertEquals(end, saved.getValue().getEndTime());
        verify(authorization).requireRole(reception, Role.RECEPTION);
    }

    @Test
    void invalidOrCrossMidnightPeriodIsRejectedBeforeRepositoryAccess() {
        LocalDateTime start = now.plusHours(1);

        assertThrows(InvalidTimeRangeException.class,
                () -> service.addPeriod(reception, 3L, start, start));
        assertThrows(InvalidTimeRangeException.class,
                () -> service.addPeriod(reception, 3L, start, start.plusDays(1)));

        verifyNoInteractions(doctors, periods, appointments, authorization);
    }

    @Test
    void removingAvailabilityPreservesBookedAppointmentAndFlagsReceptionFollowUp() {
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
        when(appointments.findFutureBookedByDoctor(3L, now)).thenReturn(List.of(appointment));
        when(periods.existsCoveringInterval(3L, appointmentStart, appointmentStart.plusMinutes(30)))
                .thenReturn(false);

        service.removePeriod(reception, 5L);

        verify(periods).delete(slot);
        assertEquals(AppointmentStatus.BOOKED, appointment.getStatus());
        assertTrue(appointment.isReceptionActionRequired());
    }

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

    private void inject(String name, Object value) throws Exception {
        Field field = AvailabilityService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(service, value);
    }
}
