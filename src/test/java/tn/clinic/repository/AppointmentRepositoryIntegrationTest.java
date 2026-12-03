package tn.clinic.repository;

import org.junit.jupiter.api.Test;
import jakarta.persistence.PersistenceException;
import tn.clinic.model.Appointment;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.model.Doctor;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * H2 JPA repository integration tests verifying {@link AppointmentRepository}
 * lookup by unique code, EnumType.STRING persistence, duplicate-code unique
 * constraint enforcement, active-only day queries, JPQL fetch joins, and
 * Criteria API dashboard/Reception filters.
 *
 * Verifies:
 *   - {@link tn.clinic.repository.AppointmentRepository}
 *   - {@link tn.clinic.model.Appointment} constraints and JPA mappings
 * ============================================================
 */
class AppointmentRepositoryIntegrationTest extends JpaRepositoryIntegrationTestSupport {

    private final AppointmentRepository repository = new AppointmentRepository();

    /** Verifies save, findByCode, EnumType.STRING storage in DB column, and missing-code null result. */
    @Test
    void savesAndFindsAppointmentByItsUniquePublicCode() {
        injectEntityManager(repository);
        Doctor doctor = persistDoctorGraph();
        String code = "cancel-" + UUID.randomUUID();
        Appointment appointment = appointment(
                doctor, code, time(10, 0), time(10, 30), AppointmentStatus.BOOKED, false);

        repository.save(appointment);
        entityManager.flush();
        entityManager.clear();

        Appointment found = repository.findByCode(code);
        assertNotNull(found);
        assertEquals(code, found.getCode());
        assertEquals(doctor.getId(), found.getDoctor().getId());
        assertEquals(AppointmentStatus.BOOKED, found.getStatus());
        assertEquals(LocalDateTime.of(2030, 4, 1, 12, 0), found.getCreatedAt());
        // Native query confirms AppointmentStatus persists as string name rather than integer ordinal.
        Object storedStatus = entityManager.createNativeQuery(
                        "SELECT status FROM appointment WHERE id = :appointmentId")
                .setParameter("appointmentId", found.getId())
                .getSingleResult();
        assertEquals("BOOKED", storedStatus.toString(),
                "EnumType.STRING must store the enum name, not its ordinal");
        assertNull(repository.findByCode("missing-" + UUID.randomUUID()));
    }

    /** Verifies the database unique constraint on appointment.code raises PersistenceException on duplicates. */
    @Test
    void databaseRejectsDuplicateAppointmentCodes() {
        injectEntityManager(repository);
        Doctor doctor = persistDoctorGraph();
        String duplicateCode = "duplicate-" + UUID.randomUUID();

        repository.save(appointment(
                doctor, duplicateCode, time(9, 0), time(9, 30),
                AppointmentStatus.BOOKED, false));
        entityManager.flush();

        assertThrows(PersistenceException.class, () -> {
            repository.save(appointment(
                    doctor, duplicateCode, time(10, 0), time(10, 30),
                    AppointmentStatus.BOOKED, false));
            entityManager.flush();
        });
    }

    /** Ensures findActiveByDoctorAndDay returns only BOOKED rows and excludes follow-up/rescheduled/cancelled rows. */
    @Test
    void activeDayQueryReturnsOnlyBookedRowsExcludingCancelledRescheduledAndConflicted() {
        injectEntityManager(repository);
        Doctor doctor = persistDoctorGraph();
        Appointment booked = appointment(
                doctor, "booked-" + UUID.randomUUID(), time(9, 0), time(9, 30),
                AppointmentStatus.BOOKED, false);
        Appointment conflict = appointment(
                doctor, "conflict-" + UUID.randomUUID(), time(9, 30), time(10, 0),
                AppointmentStatus.RECEPTION_ACTION_REQUIRED, true);
        Appointment rescheduled = appointment(
                doctor, "resched-" + UUID.randomUUID(), time(10, 0), time(10, 30),
                AppointmentStatus.RESCHEDULED, false);
        Appointment cancelled = appointment(
                doctor, "cancelled-" + UUID.randomUUID(), time(10, 30), time(11, 0),
                AppointmentStatus.CANCELLED, false);
        repository.save(booked);
        repository.save(conflict);
        repository.save(rescheduled);
        repository.save(cancelled);
        entityManager.flush();

        var active = repository.findActiveByDoctorAndDay(
                doctor.getId(), LocalDateTime.of(2030, 4, 3, 0, 0),
                LocalDateTime.of(2030, 4, 4, 0, 0));

        assertEquals(1, active.size());
        assertEquals(booked.getCode(), active.get(0).getCode());
    }

    /** Verifies future availability check and Reception follow-up queries hydrate doctor/user graph via fetch joins. */
    @Test
    void futureAndReceptionQueriesUseJpqlCompliantFetchJoins() {
        injectEntityManager(repository);
        Doctor doctor = persistDoctorGraph();
        Appointment followUp = appointment(
                doctor, "follow-up-" + UUID.randomUUID(), time(9, 0), time(9, 30),
                AppointmentStatus.RECEPTION_ACTION_REQUIRED, true);
        repository.save(followUp);
        entityManager.flush();
        entityManager.clear();

        LocalDateTime beforeAppointments = LocalDateTime.of(2030, 4, 2, 0, 0);
        var availabilityCheck = repository.findFutureForAvailabilityCheck(doctor.getId(), beforeAppointments);
        var receptionFollowUps = repository.findReceptionFollowUps(beforeAppointments);

        assertEquals(1, availabilityCheck.size());
        assertEquals(doctor.getId(), availabilityCheck.get(0).getDoctor().getId());
        assertEquals(1, receptionFollowUps.size());
        assertNotNull(receptionFollowUps.get(0).getDoctor().getUser().getFullName());
    }

    /** Verifies dashboard counters, detail fetch-join, doctor filter query, and Reception Criteria search. */
    @Test
    void criteriaFiltersAndDashboardCountersMatchPersistedData() {
        // Arrange: persist one appointment per AppointmentStatus with distinct patient names.
        injectEntityManager(repository);
        Doctor doctor = persistDoctorGraph();
        Appointment bookedMorning = appointment(
                doctor, "morning-" + UUID.randomUUID(), time(9, 0), time(9, 30),
                AppointmentStatus.BOOKED, false);
        bookedMorning.setPatientName("Amira Ben Salem");
        Appointment conflictFlagged = appointment(
                doctor, "flagged-" + UUID.randomUUID(), time(11, 0), time(11, 30),
                AppointmentStatus.RECEPTION_ACTION_REQUIRED, true);
        conflictFlagged.setPatientName("Karim Trabelsi");
        Appointment rescheduled = appointment(
                doctor, "resched-" + UUID.randomUUID(), time(13, 0), time(13, 30),
                AppointmentStatus.RESCHEDULED, false);
        rescheduled.setPatientName("Nadia Gharbi");
        Appointment cancelled = appointment(
                doctor, "cancel-" + UUID.randomUUID(), time(14, 0), time(14, 30),
                AppointmentStatus.CANCELLED, false);
        cancelled.setPatientName("Sonia Khelifi");
        repository.save(bookedMorning);
        repository.save(conflictFlagged);
        repository.save(rescheduled);
        repository.save(cancelled);
        entityManager.flush();
        entityManager.clear();

        LocalDateTime dayStart = LocalDateTime.of(2030, 4, 3, 0, 0);
        LocalDateTime nextDayStart = dayStart.plusDays(1);
        LocalDateTime beforeMorning = LocalDateTime.of(2030, 4, 3, 8, 0);

        // Assert dashboard KPI counters and next-appointment lookup.
        assertEquals(1L, repository.countBookedByDoctorAndRange(doctor.getId(), dayStart, nextDayStart));
        assertEquals(1L, repository.countUpcomingBookedByDoctor(doctor.getId(), beforeMorning));
        assertEquals(1L, repository.countConflictsByDoctorFrom(doctor.getId(), beforeMorning));
        assertEquals(bookedMorning.getCode(), repository.findNextBookedByDoctor(doctor.getId(), beforeMorning).getCode());
        assertEquals(1L, repository.countByStatus(AppointmentStatus.CANCELLED));
        assertEquals(1L, repository.countByStatus(AppointmentStatus.RESCHEDULED));
        assertEquals(1L, repository.countReceptionFollowUps(beforeMorning));

        // Assert detail hydration and Criteria API filters for Doctor and Reception search views.
        var detail = repository.findByIdWithDetails(conflictFlagged.getId());
        assertNotNull(detail);
        assertEquals(doctor.getSpecialty().getName(), detail.getDoctor().getSpecialty().getName());

        var doctorBooked = repository.findByDoctorWithFilters(
                doctor.getId(), dayStart, nextDayStart, AppointmentStatus.BOOKED);
        assertEquals(1, doctorBooked.size());

        var followUpSearch = repository.findForReception(
                null, null, null, null, true, "karim");
        assertEquals(1, followUpSearch.size());
        assertEquals(conflictFlagged.getCode(), followUpSearch.get(0).getCode());
    }

    /** Fixture builder creating an Appointment with patient contact metadata and status. */
    private Appointment appointment(
            Doctor doctor,
            String code,
            LocalDateTime start,
            LocalDateTime end,
            AppointmentStatus status,
            boolean receptionActionRequired) {
        Appointment appointment = new Appointment();
        appointment.setDoctor(doctor);
        appointment.setCode(code);
        appointment.setStartTime(start);
        appointment.setEndTime(end);
        appointment.setCreatedAt(LocalDateTime.of(2030, 4, 1, 12, 0));
        appointment.setPatientName("Test Patient");
        appointment.setPatientPhone("+21600000000");
        appointment.setPatientEmail("patient@test.invalid");
        appointment.setStatus(status);
        appointment.setReceptionActionRequired(receptionActionRequired);
        return appointment;
    }

    /** Helper constructing a LocalDateTime on fixed date 2030-04-03. */
    private LocalDateTime time(int hour, int minute) {
        return LocalDateTime.of(2030, 4, 3, hour, minute);
    }
}
