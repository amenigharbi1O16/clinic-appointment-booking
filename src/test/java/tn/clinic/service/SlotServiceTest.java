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

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Mockito unit tests verifying {@link SlotService} slot computation,
 * fixed-clock past filtering, active-appointment overlap exclusion,
 * slot board status tagging (Past / Available / Booked), and public directory
 * availability + duration filtering.
 *
 * Verifies:
 *   - {@link tn.clinic.service.SlotService}
 *   - Collaborates with {@link ClinicConfig} and mocked repositories
 * ============================================================
 */
class SlotServiceTest {
    private SlotService service;
    private DoctorRepository doctors;
    private AvailabilitySlotRepository periods;
    private AppointmentRepository appointments;
    private final LocalDate day = LocalDate.of(2026, 5, 12);

    /** Initializes SlotService with mocked repositories and a fixed Africa/Tunis clock (08:00 local). */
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

    /** Verifies findOpenSlots omits elapsed slots before 08:00 and excludes slots overlapping BOOKED visits. */
    @Test
    void hidesPastIntervalsAndIntervalsOverlappingAnExistingAppointment() {
        // Arrange: availability 07:00-11:00 with 09:30-10:00 already booked while clock is 08:00 Tunis.
        when(doctors.findById(3L)).thenReturn(activeDoctor());
        when(periods.findByDoctorAndInterval(eq(3L), any(), any())).thenReturn(List.of(
                period(day.atTime(7, 0), day.atTime(11, 0))));
        when(appointments.findActiveByDoctorAndDay(eq(3L), any(), any())).thenReturn(List.of(
                appointment(day.atTime(9, 30), day.atTime(10, 0))));

        // Act
        List<AvailableSlot> result = service.findOpenSlots(3L, day);

        // Assert: only future unbooked 30-min intervals (08:30, 09:00, 10:00, 10:30) remain.
        assertEquals(List.of(day.atTime(8, 30), day.atTime(9, 0), day.atTime(10, 0), day.atTime(10, 30)),
                result.stream().map(AvailableSlot::startTime).toList());
        assertTrue(result.stream().allMatch(slot -> slot.endTime().equals(slot.startTime().plusMinutes(30))));
        verify(appointments).findActiveByDoctorAndDay(eq(3L), any(), any());
    }

    /** Ensures missing or inactive doctor fails with ResourceNotFoundException before querying slots/appointments. */
    @Test
    void rejectsAnInactiveOrMissingDoctorBeforeLoadingAvailability() {
        when(doctors.findById(3L)).thenReturn(null);

        assertThrows(ResourceNotFoundException.class, () -> service.findOpenSlots(3L, day));

        verifyNoInteractions(periods, appointments);
    }

    /** Ensures null doctorId or date fails fast with IllegalArgumentException. */
    @Test
    void requiresDoctorAndDate() {
        assertThrows(IllegalArgumentException.class, () -> service.findOpenSlots(null, day));
        assertThrows(IllegalArgumentException.class, () -> service.findOpenSlots(3L, null));
        verifyNoInteractions(doctors, periods, appointments);
    }

    /** Fixture builder creating an active 30-minute consultation Doctor entity. */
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

    /** Verifies findSlotBoard labels slots accurately as Past, Available, or Booked relative to clock. */
    @Test void findSlotBoardTagsPastBookedAndAvailableSlots() throws Exception {
        // Arrange: clock at 09:20 Tunis; availability 09:00-10:30; 10:00-10:30 booked.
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

        // Act
        var board = service.findSlotBoard(3L, day);

        // Assert: 09:00 is Past, 09:30 is Available, 10:00 is Booked.
        assertEquals(3, board.size());
        assertFalse(board.get(0).available());
        assertEquals("Past", board.get(0).statusLabel());
        assertTrue(board.get(1).available());
        assertEquals("Available", board.get(1).statusLabel());
        assertFalse(board.get(2).available());
        assertEquals("Booked", board.get(2).statusLabel());
    }

    /** Verifies findDirectoryDoctors filters by open-slot availability on date and consultation duration. */
    @Test void findDirectoryDoctorsFiltersByAvailabilityAndDuration() throws Exception {
        // Arrange: clock at 08:00; 30-min cardio doctor has 14:00 slot while 45-min peds doctor has none.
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

        // Act: filter for open-only doctors with 30-minute visits.
        var items = service.findDirectoryDoctors(null, day, true, "30");

        // Assert: only Dr. Sarah Ben Ali matches with 1 open slot at 14:00.
        assertEquals(1, items.size());
        assertEquals("Dr. Sarah Ben Ali", items.get(0).doctor().fullName());
        assertEquals(1, items.get(0).openSlotCountOnDate());
        assertEquals(day.atTime(14, 0), items.get(0).nextAvailableTime());
    }

    /** Fixture builder creating an AvailabilitySlot window. */
    private AvailabilitySlot period(LocalDateTime start, LocalDateTime end) {
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setStartTime(start);
        slot.setEndTime(end);
        return slot;
    }

    /** Fixture builder creating an active Appointment interval. */
    private Appointment appointment(LocalDateTime start, LocalDateTime end) {
        Appointment appointment = new Appointment();
        appointment.setStartTime(start);
        appointment.setEndTime(end);
        return appointment;
    }

    /** Reflective field injector for setting mocks and fixed ClinicConfig on SlotService. */
    private void inject(String name, Object value) throws Exception {
        Field field = SlotService.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(service, value);
    }
}
