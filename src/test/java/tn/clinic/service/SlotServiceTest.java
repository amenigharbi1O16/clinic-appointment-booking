package tn.clinic.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.clinic.domain.AvailableSlot;
import tn.clinic.model.Appointment;
import tn.clinic.model.AvailabilitySlot;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.model.User;
import tn.clinic.repository.AppointmentRepository;
import tn.clinic.repository.AvailabilitySlotRepository;
import tn.clinic.repository.DoctorRepository;
import tn.clinic.service.exception.ResourceNotFoundException;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Unit tests for slot generation, past-time filtering, and invalid doctor handling. */
class SlotServiceTest {
    private SlotService service;
    private DoctorRepository doctors;
    private AvailabilitySlotRepository periods;
    private AppointmentRepository appointments;
    private final LocalDate day = LocalDate.of(2026, 5, 12);

    @BeforeEach
    void setUp() throws Exception {
        service = new SlotService();
        doctors = mock(DoctorRepository.class);
        periods = mock(AvailabilitySlotRepository.class);
        appointments = mock(AppointmentRepository.class);
        inject("doctorRepository", doctors);
        inject("availabilitySlotRepository", periods);
        inject("appointmentRepository", appointments);
        inject("clinicConfig", new ClinicConfig(Clock.fixed(
                Instant.parse("2026-05-12T07:00:00Z"), ZoneId.of("Africa/Tunis"))));
    }

    @Test
    void hidesPastIntervalsAndIntervalsOverlappingAnExistingAppointment() {
        when(doctors.findById(3L)).thenReturn(activeDoctor());
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of(
                period(day.atTime(7, 0), day.atTime(11, 0))));
        when(appointments.findActiveByDoctorAndDay(eq(3L), any(), any())).thenReturn(List.of(
                appointment(day.atTime(9, 30), day.atTime(10, 0))));

        List<AvailableSlot> result = service.findOpenSlots(3L, day);

        assertEquals(List.of(day.atTime(8, 30), day.atTime(9, 0), day.atTime(10, 0), day.atTime(10, 30)),
                result.stream().map(AvailableSlot::startTime).toList());
        assertTrue(result.stream().allMatch(slot -> slot.endTime().equals(slot.startTime().plusMinutes(30))));
        verify(appointments).findActiveByDoctorAndDay(eq(3L), any(), any());
    }

    @Test
    void rejectsAnInactiveOrMissingDoctorBeforeLoadingAvailability() {
        when(doctors.findById(3L)).thenReturn(null);

        assertThrows(ResourceNotFoundException.class, () -> service.findOpenSlots(3L, day));

        verifyNoInteractions(periods, appointments);
    }

    @Test
    void requiresDoctorAndDate() {
        assertThrows(IllegalArgumentException.class, () -> service.findOpenSlots(null, day));
        assertThrows(IllegalArgumentException.class, () -> service.findOpenSlots(3L, null));
        verifyNoInteractions(doctors, periods, appointments);
    }

    private Doctor activeDoctor() {
        User user = new User();
        user.setId(10L);
        user.setFullName("Dr Test");
        user.setActive(true);
        user.setRole(Role.DOCTOR);
        Doctor doctor = new Doctor();
        doctor.setId(3L);
        doctor.setUser(user);
        doctor.setConsultationMinutes(30);
        return doctor;
    }

    @Test void findSlotBoardTagsPastBookedAndAvailableSlots() throws Exception {
        ZoneId tunis = ZoneId.of("Africa/Tunis");
        inject("clinicConfig", new ClinicConfig(Clock.fixed(
                LocalDateTime.of(2026, 5, 12, 9, 20).atZone(tunis).toInstant(), tunis)));

        User user = new User();
        user.setFullName("Dr. Amine");
        user.setActive(true);
        user.setRole(Role.DOCTOR);
        Doctor doctor = new Doctor();
        doctor.setId(3L);
        doctor.setUser(user);
        doctor.setConsultationMinutes(30);

        when(doctors.findById(3L)).thenReturn(doctor);
        when(periods.findByDoctorAndInterval(3L, day.atStartOfDay(), day.plusDays(1).atStartOfDay()))
                .thenReturn(List.of(period(day.atTime(9, 0), day.atTime(10, 30))));
        when(appointments.findActiveByDoctorAndDay(3L, day.atStartOfDay(), day.plusDays(1).atStartOfDay()))
                .thenReturn(List.of(appointment(day.atTime(10, 0), day.atTime(10, 30))));

        var board = service.findSlotBoard(3L, day);
        assertEquals(3, board.size());
        assertFalse(board.get(0).available());
        assertEquals("Past", board.get(0).statusLabel());
        assertTrue(board.get(1).available());
        assertEquals("Available", board.get(1).statusLabel());
        assertFalse(board.get(2).available());
        assertEquals("Booked", board.get(2).statusLabel());
    }

    @Test void findDirectoryDoctorsFiltersByAvailabilityAndDuration() throws Exception {
        ZoneId tunis = ZoneId.of("Africa/Tunis");
        inject("clinicConfig", new ClinicConfig(Clock.fixed(
                LocalDateTime.of(2026, 5, 12, 8, 0).atZone(tunis).toInstant(), tunis)));

        User cardioUser = new User();
        cardioUser.setFullName("Dr. Sarah Ben Ali");
        cardioUser.setActive(true);
        cardioUser.setRole(Role.DOCTOR);
        Doctor cardio = new Doctor();
        cardio.setId(1L);
        cardio.setUser(cardioUser);
        cardio.setSpecialty(new tn.clinic.model.Specialty("Cardiology"));
        cardio.setConsultationMinutes(30);

        User pedsUser = new User();
        pedsUser.setFullName("Dr. Nadia");
        pedsUser.setActive(true);
        pedsUser.setRole(Role.DOCTOR);
        Doctor peds = new Doctor();
        peds.setId(2L);
        peds.setUser(pedsUser);
        peds.setSpecialty(new tn.clinic.model.Specialty("Pediatrics"));
        peds.setConsultationMinutes(45);

        when(doctors.findAllActive()).thenReturn(List.of(cardio, peds));
        when(periods.findByDoctorAndInterval(eq(1L), any(), any()))
                .thenReturn(List.of(period(day.atTime(14, 0), day.atTime(14, 30))));
        when(periods.findByDoctorAndInterval(eq(2L), any(), any())).thenReturn(List.of());
        when(appointments.findActiveByDoctorAndDay(anyLong(), any(), any())).thenReturn(List.of());

        var items = service.findDirectoryDoctors(null, day, true, "30");
        assertEquals(1, items.size());
        assertEquals("Dr. Sarah Ben Ali", items.get(0).doctor().fullName());
        assertEquals(1, items.get(0).openSlotCountOnDate());
        assertEquals(day.atTime(14, 0), items.get(0).nextAvailableTime());
    }

    private AvailabilitySlot period(LocalDateTime start, LocalDateTime end) {
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setStartTime(start);
        slot.setEndTime(end);
        return slot;
    }

    private Appointment appointment(LocalDateTime start, LocalDateTime end) {
        Appointment appointment = new Appointment();
        appointment.setStartTime(start);
        appointment.setEndTime(end);
        return appointment;
    }

    private void inject(String name, Object value) throws Exception {
        Field field = SlotService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(service, value);
    }
}
