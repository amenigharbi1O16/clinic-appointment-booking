package tn.clinic.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.clinic.model.Appointment;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.model.AvailabilitySlot;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.model.User;
import tn.clinic.domain.AppointmentRequest;
import tn.clinic.domain.AvailableSlot;
import tn.clinic.repository.AppointmentRepository;
import tn.clinic.repository.AvailabilitySlotRepository;
import tn.clinic.repository.DoctorRepository;
import tn.clinic.repository.JpaRepositoryIntegrationTestSupport;
import tn.clinic.repository.UserRepository;
import tn.clinic.security.Actor;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * H2 JPA end-to-end workflow integration tests running real services
 * ({@link AvailabilityService}, {@link AppointmentService}, {@link SlotService})
 * against real JPA repositories to verify full appointment conflict/healing,
 * 1-hour self-cancellation cutoff, atomic Reception rescheduling, and past-visit guards.
 *
 * Verifies:
 *   - {@link tn.clinic.service.AvailabilityService}
 *   - {@link tn.clinic.service.AppointmentService}
 *   - {@link tn.clinic.service.SlotService}
 *   - Repositories extending {@link JpaRepositoryIntegrationTestSupport}
 * ============================================================
 */
class AvailabilityCancellationWorkflowIntegrationTest extends JpaRepositoryIntegrationTestSupport {
    private static final ZoneId CLINIC_ZONE = ZoneId.of("Africa/Tunis");
    private static final LocalDateTime NOW = LocalDateTime.of(2035, 5, 13, 8, 0);
    private static final LocalDateTime APPOINTMENT_START = LocalDateTime.of(2035, 5, 13, 10, 0);
    private static final String ORIGINAL_CODE = "workflow-original-code";

    private final DoctorRepository doctors = new DoctorRepository();
    private final AppointmentRepository appointments = new AppointmentRepository();
    private final AvailabilitySlotRepository periods = new AvailabilitySlotRepository();
    private final UserRepository users = new UserRepository();
    private ClinicConfig config;

    /** Injects shared test EntityManager into repositories and freezes clinic clock to 2035-05-13T08:00 Tunis. */
    @BeforeEach
    void injectRepositories() throws Exception {
        injectEntityManager(doctors);
        injectEntityManager(appointments);
        injectEntityManager(periods);
        injectEntityManager(users);
        config = new ClinicConfig(Clock.fixed(NOW.atZone(CLINIC_ZONE).toInstant(), CLINIC_ZONE));
    }

    /** Verifies removing then restoring availability heals the original appointment in place without duplicates. */
    @Test
    void restoringAvailabilityUpdatesTheOriginalAppointmentWithoutCreatingAnother() throws Exception {
        // Arrange: doctor with 09:30-11:00 slot and one 10:00 BOOKED appointment.
        Doctor doctor = persistDoctorGraph();
        AvailabilitySlot originalPeriod = savePeriod(doctor, APPOINTMENT_START.minusMinutes(30), APPOINTMENT_START.plusHours(1));
        Appointment original = saveAppointment(doctor, ORIGINAL_CODE, APPOINTMENT_START,
                AppointmentStatus.BOOKED, false);
        entityManager.flush();
        Long originalId = original.getId();
        Long periodId = originalPeriod.getId();

        // Act 1: delete period -> appointment transitions to RECEPTION_ACTION_REQUIRED.
        AvailabilityService service = availabilityService();
        service.removePeriod(reception(), periodId);
        assertEquals(AppointmentStatus.RECEPTION_ACTION_REQUIRED, original.getStatus());
        assertTrue(original.isReceptionActionRequired());

        // Act 2: restore covering period -> original row returns to BOOKED without new rows.
        service.addPeriod(reception(), doctor.getId(), originalPeriodStart(), originalPeriodEnd());

        // Assert
        entityManager.flush();
        assertEquals(AppointmentStatus.BOOKED, original.getStatus());
        assertFalse(original.isReceptionActionRequired());
        assertEquals(originalId, original.getId());
        assertEquals(ORIGINAL_CODE, original.getCode());
        assertEquals(APPOINTMENT_START, original.getStartTime());
        assertEquals(1L, appointmentCount(doctor.getId()));
    }

    /** Verifies an unanswered follow-up keeps RECEPTION_ACTION_REQUIRED open and auto-heals if availability returns. */
    @Test
    void unansweredContactLeavesFollowUpEligibleForAutomaticRestoration() throws Exception {
        Doctor doctor = persistDoctorGraph();
        AvailabilitySlot oldPeriod = savePeriod(doctor, APPOINTMENT_START.minusMinutes(30), APPOINTMENT_START.plusHours(1));
        Appointment appointment = saveAppointment(doctor, ORIGINAL_CODE, APPOINTMENT_START,
                AppointmentStatus.BOOKED, false);
        entityManager.flush();

        AvailabilityService service = availabilityService();
        service.removePeriod(reception(), oldPeriod.getId());

        // No-answer has no state-changing service operation: the pending follow-up remains open.
        assertEquals(AppointmentStatus.RECEPTION_ACTION_REQUIRED, appointment.getStatus());
        assertTrue(appointment.isReceptionActionRequired());
        service.addPeriod(reception(), doctor.getId(), originalPeriodStart(), originalPeriodEnd());

        assertEquals(AppointmentStatus.BOOKED, appointment.getStatus());
        assertFalse(appointment.isReceptionActionRequired());
        assertEquals(1L, appointmentCount(doctor.getId()));
    }

    /** Ensures appointments cancelled by Reception stay CANCELLED even after availability is re-added. */
    @Test
    void confirmedReceptionCancellationRemainsCancelledWhenAvailabilityReturns() throws Exception {
        Doctor doctor = persistDoctorGraph();
        AvailabilitySlot oldPeriod = savePeriod(doctor, originalPeriodStart(), originalPeriodEnd());
        Appointment appointment = saveAppointment(doctor, ORIGINAL_CODE, APPOINTMENT_START,
                AppointmentStatus.BOOKED, false);
        entityManager.flush();
        Long appointmentId = appointment.getId();

        // Remove availability then explicitly cancel via Reception.
        AvailabilityService availability = availabilityService();
        availability.removePeriod(reception(), oldPeriod.getId());
        appointmentService().cancelForReception(reception(), ORIGINAL_CODE);
        assertEquals(AppointmentStatus.CANCELLED, appointment.getStatus());
        assertFalse(appointment.isReceptionActionRequired());

        // Re-add availability and confirm terminal CANCELLED status is preserved.
        availability.addPeriod(reception(), doctor.getId(), originalPeriodStart(), originalPeriodEnd());

        assertEquals(AppointmentStatus.CANCELLED, appointment.getStatus());
        assertEquals(appointmentId, appointment.getId());
        assertEquals(1L, appointmentCount(doctor.getId()));
    }

    /** Verifies public 1-hour self-cancellation cutoff applies even to flagged appointments and blocks auto-restore after cancel. */
    @Test
    void patientCancellationKeepsTheOneHourCutoffAndIsNotRestored() throws Exception {
        // Arrange: one future 10:00 visit (>1h away) and one 08:30 visit (<1h away from 08:00 NOW).
        Doctor doctor = persistDoctorGraph();
        AvailabilitySlot oldPeriod = savePeriod(doctor, originalPeriodStart(), originalPeriodEnd());
        Appointment appointment = saveAppointment(doctor, ORIGINAL_CODE, APPOINTMENT_START,
                AppointmentStatus.BOOKED, false);
        Appointment nearAppointment = saveAppointment(doctor, "inside-cutoff-code",
                NOW.plusMinutes(30), AppointmentStatus.RECEPTION_ACTION_REQUIRED, true);
        entityManager.flush();

        AvailabilityService availability = availabilityService();
        availability.removePeriod(reception(), oldPeriod.getId());
        AppointmentService service = appointmentService();

        // Act 1: patient self-cancellation inside 1-hour cutoff is rejected.
        assertThrows(tn.clinic.service.exception.CancellationWindowClosedException.class,
                () -> service.cancel("inside-cutoff-code"));
        assertEquals(AppointmentStatus.RECEPTION_ACTION_REQUIRED, nearAppointment.getStatus());

        // Act 2: patient self-cancellation outside 1-hour cutoff succeeds and stays CANCELLED after restore.
        service.cancel(ORIGINAL_CODE);
        assertEquals(AppointmentStatus.CANCELLED, appointment.getStatus());
        assertFalse(appointment.isReceptionActionRequired());
        availability.addPeriod(reception(), doctor.getId(), originalPeriodStart(), originalPeriodEnd());
        assertEquals(AppointmentStatus.CANCELLED, appointment.getStatus());
        assertEquals(2L, appointmentCount(doctor.getId()));
    }

    /** Verifies rescheduled appointments stay RESCHEDULED and release their old slot for new bookings. */
    @Test
    void rescheduledOriginalIsNotRestoredAndReplacementStaysBooked() throws Exception {
        // Arrange: doctor with original 10:00 BOOKED visit and an adjacent 10:30 CANCELLED historical row.
        Doctor doctor = persistDoctorGraph();
        User receptionist = persistReception();
        AvailabilitySlot oldPeriod = savePeriod(doctor, originalPeriodStart(), originalPeriodEnd());
        Appointment original = saveAppointment(doctor, ORIGINAL_CODE, APPOINTMENT_START,
                AppointmentStatus.BOOKED, false);
        Appointment cancelledHistory = saveAppointment(doctor, "cancelled-history-code",
                APPOINTMENT_START.plusMinutes(30), AppointmentStatus.CANCELLED, false);
        entityManager.flush();
        Long originalId = original.getId();
        LocalDateTime originalEnd = original.getEndTime();

        // Act 1: move availability to 11:00-12:00 and reschedule original appointment to 11:00.
        AvailabilityService availability = availabilityService();
        availability.removePeriod(reception(), oldPeriod.getId());
        availability.addPeriod(reception(), doctor.getId(),
                APPOINTMENT_START.plusHours(1), APPOINTMENT_START.plusHours(2));
        AppointmentService service = appointmentService();
        var result = service.rescheduleForReception(
                new Actor(receptionist.getId(), receptionist.getEmail(), Role.RECEPTION),
                originalId, doctor.getId(), APPOINTMENT_START.plusHours(1));
        Appointment replacement = appointments.findById(result.newAppointmentId());
        assertNotNull(replacement);
        assertEquals(AppointmentStatus.RESCHEDULED, original.getStatus());
        assertEquals(AppointmentStatus.BOOKED, replacement.getStatus());

        // Act 2: restore the original morning availability window and check slot visibility/overlap.
        availability.addPeriod(reception(), doctor.getId(), originalPeriodStart(), originalPeriodEnd());

        List<AvailableSlot> openSlots = slotService().findOpenSlots(doctor.getId(), APPOINTMENT_START.toLocalDate());
        assertTrue(openSlots.stream().anyMatch(slot -> slot.startTime().equals(APPOINTMENT_START)),
                "the original rescheduled time must be offered for a new patient");
        assertTrue(openSlots.stream().anyMatch(slot -> slot.startTime().equals(APPOINTMENT_START.plusMinutes(30))),
                "a cancelled historical appointment must not occupy its old slot");
        assertEquals(0L, appointments.countOverlapping(doctor.getId(), APPOINTMENT_START, originalEnd),
                "a rescheduled historical appointment must not count as a slot conflict");
        assertEquals(0L, appointments.countOverlapping(
                        doctor.getId(), APPOINTMENT_START.plusMinutes(30), APPOINTMENT_START.plusHours(1)),
                "a cancelled historical appointment must not count as a slot conflict");

        // Act 3: book a new patient into the vacated 10:00 slot and verify final persisted state.
        var newBooking = appointmentService().book(null, new AppointmentRequest(
                doctor.getId(), APPOINTMENT_START, "New Patient", "+21621111111", "new.patient@gmail.com"));
        Appointment newPatientAppointment = appointments.findByCode(newBooking.code());

        // Assert: original linked to replacement via rescheduledTo, history preserved, new patient booked.
        assertEquals(AppointmentStatus.RESCHEDULED, original.getStatus());
        assertEquals(originalId, original.getId());
        assertEquals(ORIGINAL_CODE, original.getCode());
        assertEquals(APPOINTMENT_START, original.getStartTime());
        assertEquals(originalEnd, original.getEndTime());
        assertEquals(replacement.getId(), original.getRescheduledTo().getId());
        assertEquals(AppointmentStatus.BOOKED, replacement.getStatus());
        assertEquals(AppointmentStatus.CANCELLED, cancelledHistory.getStatus());
        assertNotNull(newPatientAppointment);
        assertEquals(AppointmentStatus.BOOKED, newPatientAppointment.getStatus());
        assertNotNull(appointments.findById(newPatientAppointment.getId()));
        assertEquals(1L, appointments.countOverlapping(
                doctor.getId(), APPOINTMENT_START, originalEnd),
                "only the newly booked patient should occupy the original interval");
        assertEquals(4L, appointmentCount(doctor.getId()));
    }

    /** Ensures overlapping BOOKED appointments prevent automatic restoration of RECEPTION_ACTION_REQUIRED rows. */
    @Test
    void conflictingBookedAppointmentPreventsRestoration() throws Exception {
        Doctor doctor = persistDoctorGraph();
        Appointment followUp = saveAppointment(doctor, ORIGINAL_CODE, APPOINTMENT_START,
                AppointmentStatus.RECEPTION_ACTION_REQUIRED, true);
        Appointment occupying = saveAppointment(doctor, "overlapping-booked-code",
                APPOINTMENT_START.plusMinutes(15), AppointmentStatus.BOOKED, false);
        entityManager.flush();

        availabilityService().addPeriod(reception(), doctor.getId(),
                APPOINTMENT_START.minusMinutes(30), APPOINTMENT_START.plusHours(1));

        assertEquals(AppointmentStatus.RECEPTION_ACTION_REQUIRED, followUp.getStatus());
        assertTrue(followUp.isReceptionActionRequired());
        assertEquals(AppointmentStatus.BOOKED, occupying.getStatus());
        assertEquals(2L, appointmentCount(doctor.getId()));
    }

    /** Ensures already-started/passed appointments reject public cancel, Reception cancel, and reschedule. */
    @Test
    void passedAppointmentCannotBeCancelledOrRescheduled() throws Exception {
        Doctor doctor = persistDoctorGraph();
        User receptionist = persistReception();
        Actor receptionActor = new Actor(receptionist.getId(), receptionist.getEmail(), Role.RECEPTION);
        savePeriod(doctor, NOW.plusHours(1), NOW.plusHours(3));
        Appointment passed = saveAppointment(doctor, "past-appt-code", NOW.minusMinutes(5),
                AppointmentStatus.BOOKED, false);
        entityManager.flush();

        AppointmentService service = appointmentService();
        assertThrows(tn.clinic.service.exception.CancellationWindowClosedException.class,
                () -> service.cancel("past-appt-code"));
        assertThrows(tn.clinic.service.exception.AppointmentConflictException.class,
                () -> service.cancelForReception(receptionActor, "past-appt-code"));
        assertThrows(tn.clinic.service.exception.AppointmentConflictException.class,
                () -> service.rescheduleForReception(receptionActor, passed.getId(), doctor.getId(), NOW.plusHours(1)));

        entityManager.clear();
        Appointment reloaded = appointments.findById(passed.getId());
        assertEquals(AppointmentStatus.BOOKED, reloaded.getStatus());
        assertNull(reloaded.getRescheduledTo());
        assertEquals(1L, appointmentCount(doctor.getId()));
    }

    /** Builds an AvailabilityService wired to H2 repositories and fixed clock. */
    private AvailabilityService availabilityService() throws Exception {
        AvailabilityService service = new AvailabilityService();
        inject(service, "doctorRepository", doctors);
        inject(service, "availabilitySlotRepository", periods);
        inject(service, "appointmentRepository", appointments);
        inject(service, "authorizationService", new AuthorizationService());
        inject(service, "clinicConfig", config);
        return service;
    }

    /** Builds an AppointmentService wired to H2 repositories, CodeGenerator, and fixed clock. */
    private AppointmentService appointmentService() throws Exception {
        AppointmentService service = new AppointmentService();
        inject(service, "doctorRepository", doctors);
        inject(service, "appointmentRepository", appointments);
        inject(service, "userRepository", users);
        inject(service, "availabilitySlotRepository", periods);
        inject(service, "clinicConfig", config);
        inject(service, "codeGenerator", new CodeGenerator());
        inject(service, "authorizationService", new AuthorizationService());
        return service;
    }

    /** Builds a SlotService wired to H2 repositories and fixed clock. */
    private SlotService slotService() throws Exception {
        SlotService service = new SlotService();
        inject(service, "doctorRepository", doctors);
        inject(service, "availabilitySlotRepository", periods);
        inject(service, "appointmentRepository", appointments);
        inject(service, "clinicConfig", config);
        return service;
    }

    /** Persists an AvailabilitySlot window for the given doctor. */
    private AvailabilitySlot savePeriod(Doctor doctor, LocalDateTime start, LocalDateTime end) {
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setDoctor(doctor);
        slot.setStartTime(start);
        slot.setEndTime(end);
        periods.save(slot);
        return slot;
    }

    /** Persists a 30-minute Appointment fixture with the requested status and follow-up flag. */
    private Appointment saveAppointment(Doctor doctor, String code, LocalDateTime start,
                                        AppointmentStatus status, boolean actionRequired) {
        Appointment appointment = new Appointment();
        appointment.setDoctor(doctor);
        appointment.setCode(code);
        appointment.setStartTime(start);
        appointment.setEndTime(start.plusMinutes(30));
        appointment.setPatientName("Workflow Patient");
        appointment.setPatientPhone("+21620000000");
        appointment.setStatus(status);
        appointment.setCreatedAt(NOW);
        appointment.setReceptionActionRequired(actionRequired);
        appointments.save(appointment);
        return appointment;
    }

    /** Persists a unique active RECEPTION User in the test transaction so FK createdBy/cancelledBy succeed. */
    private User persistReception() {
        User receptionist = new User();
        receptionist.setEmail("reception-" + java.util.UUID.randomUUID() + "@test.invalid");
        receptionist.setPasswordHash("test-hash");
        receptionist.setFullName("Reception Workflow Test");
        receptionist.setRole(Role.RECEPTION);
        receptionist.setActive(true);
        entityManager.persist(receptionist);
        entityManager.flush();
        return receptionist;
    }

    /** Returns total Appointment rows persisted for the given doctor regardless of status. */
    private long appointmentCount(Long doctorId) {
        return entityManager.createQuery(
                        "SELECT COUNT(a) FROM Appointment a WHERE a.doctor.id = :doctorId", Long.class)
                .setParameter("doctorId", doctorId)
                .getSingleResult();
    }

    /** Creates a synthetic RECEPTION actor for authorization checks. */
    private static Actor reception() {
        return new Actor(40L, "reception@example.test", Role.RECEPTION);
    }

    /** Returns start bound of the default morning availability fixture. */
    private static LocalDateTime originalPeriodStart() {
        return APPOINTMENT_START.minusMinutes(30);
    }

    /** Returns end bound of the default morning availability fixture. */
    private static LocalDateTime originalPeriodEnd() {
        return APPOINTMENT_START.plusHours(1);
    }

    /** Reflective field injector for wiring repositories and configs on service instances. */
    private static void inject(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
