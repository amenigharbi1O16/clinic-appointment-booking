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
        var result = service.book(null, new AppointmentRequest(3L, now.plusHours(2), "Patient", null, null));
        assertEquals("secure-code-1234567890", result.code());
        verify(appointments).save(argThat(a -> a.getStatus() == AppointmentStatus.BOOKED
                && a.getStartTime().equals(now.plusHours(2)) && a.getEndTime().equals(now.plusHours(2).plusMinutes(30))));
    }

    @Test void overlappingAppointmentIsRejectedBeforeSave() {
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(activeDoctor());
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of(period(
                now.plusHours(1), now.plusHours(5))));
        when(appointments.countOverlapping(eq(3L), any(), any())).thenReturn(1L);
        assertThrows(OverlapException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", null, null)));
        verify(appointments, never()).save(any());
    }

    @Test void bookingInThePastIsRejectedBeforeTakingTheDoctorLock() {
        assertThrows(InvalidTimeRangeException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.minusMinutes(1), "Patient", null, null)));
        verify(doctors, never()).findByIdForUpdate(any(), anyInt());
        verify(appointments, never()).save(any());
    }

    @Test void malformedPatientEmailIsRejectedBeforeTakingTheDoctorLock() {
        assertThrows(InvalidTimeRangeException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", null, "not-an-email")));
        verify(doctors, never()).findByIdForUpdate(any(), anyInt());
        verify(appointments, never()).save(any());
    }

    @Test void doctorCannotSubmitAReceptionOnlyBooking() {
        Actor doctor = new Actor(10L, "doctor@example.test", Role.DOCTOR);

        assertThrows(ForbiddenOperationException.class, () -> service.book(doctor,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", null, null)));

        verify(doctors, never()).findByIdForUpdate(any(), anyInt());
        verify(appointments, never()).save(any());
    }

    @Test void missingDoctorIsNotFoundAndDoesNotCheckAvailability() {
        when(doctors.findByIdForUpdate(404L, 5_000)).thenReturn(null);
        assertThrows(ResourceNotFoundException.class, () -> service.book(null,
                new AppointmentRequest(404L, now.plusHours(2), "Patient", null, null)));
        verify(periods, never()).findByDoctorAndInterval(any(), any(), any());
        verify(appointments, never()).save(any());
    }

    @Test void bookingOutsideAvailabilityIsRejectedBeforeOverlapQuery() {
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(activeDoctor());
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of());
        assertThrows(OutsideAvailabilityException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2), "Patient", null, null)));
        verify(appointments, never()).countOverlapping(any(), any(), any());
        verify(appointments, never()).save(any());
    }

    @Test void bookingAtAnUnlistedStartInsideAvailabilityIsRejected() {
        when(doctors.findByIdForUpdate(3L, 5_000)).thenReturn(activeDoctor());
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of(period(
                now.plusHours(1), now.plusHours(5))));

        assertThrows(OutsideAvailabilityException.class, () -> service.book(null,
                new AppointmentRequest(3L, now.plusHours(2).plusMinutes(5), "Patient", null, null)));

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
                3L, now.plusHours(2), "Patient", null, null));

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
    }

    @Test void cancellationOfAnAlreadyStartedAppointmentIsRejected() {
        Appointment appointment = appointmentAt(now.minusMinutes(1));
        when(appointments.findByCode("code")).thenReturn(appointment);
        assertThrows(CancellationWindowClosedException.class, () -> service.cancel("code"));
        assertEquals(AppointmentStatus.BOOKED, appointment.getStatus());
    }

    private Doctor activeDoctor() {
        User user = new User(); user.setId(10L); user.setFullName("Dr Test"); user.setActive(true); user.setRole(Role.DOCTOR);
        Doctor doctor = new Doctor(); doctor.setId(3L); doctor.setUser(user); doctor.setConsultationMinutes(30);
        return doctor;
    }

    private Appointment appointmentAt(LocalDateTime start) {
        Appointment appointment = new Appointment(); appointment.setCode("code");
        appointment.setStartTime(start); appointment.setEndTime(start.plusMinutes(30));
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
