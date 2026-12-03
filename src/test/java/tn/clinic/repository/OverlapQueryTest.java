package tn.clinic.repository;

import org.junit.jupiter.api.Test;
import tn.clinic.model.Appointment;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.model.Doctor;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Real-query H2 JPA integration test verifying {@link AppointmentRepository#countOverlapping}
 * half-open boundary semantics and strict {@link AppointmentStatus#BOOKED} filtering.
 *
 * Verifies:
 *   - {@link tn.clinic.repository.AppointmentRepository#countOverlapping}
 * ============================================================
 */
class OverlapQueryTest extends JpaRepositoryIntegrationTestSupport {

    /** Ensures only BOOKED appointments block overlaps while adjacent/follow-up/rescheduled/cancelled rows are ignored. */
    @Test
    void countsOnlyBookedOverlapsUsingHalfOpenBoundaries() {
        // Arrange: persist one appointment of each lifecycle status in adjacent intervals.
        AppointmentRepository repository = injectEntityManager(new AppointmentRepository());
        Doctor doctor = persistDoctorGraph();

        repository.save(appointment(
                doctor, "booked-" + UUID.randomUUID(), time(9, 0), time(10, 0),
                AppointmentStatus.BOOKED, false));
        repository.save(appointment(
                doctor, "conflict-" + UUID.randomUUID(), time(10, 0), time(10, 30),
                AppointmentStatus.RECEPTION_ACTION_REQUIRED, true));
        repository.save(appointment(
                doctor, "resched-" + UUID.randomUUID(), time(10, 30), time(11, 0),
                AppointmentStatus.RESCHEDULED, false));
        repository.save(appointment(
                doctor, "cancelled-" + UUID.randomUUID(), time(11, 0), time(11, 30),
                AppointmentStatus.CANCELLED, false));
        entityManager.flush();

        // Assert: partial overlap with BOOKED counts 1; adjacent bounds and non-BOOKED statuses count 0.
        assertEquals(1, repository.countOverlapping(doctor.getId(), time(9, 30), time(10, 30)),
                "Active BOOKED intervals block overlapping bookings");
        assertEquals(0, repository.countOverlapping(doctor.getId(), time(10, 0), time(11, 30)),
                "Adjacent BOOKED bounds, RECEPTION_ACTION_REQUIRED, RESCHEDULED, and CANCELLED do not remain booked");
        assertEquals(0, repository.countOverlapping(doctor.getId(), time(8, 0), time(9, 0)),
                "An interval ending at the appointment start is adjacent, not overlapping");
    }

    /** Fixture builder creating an Appointment entity with specified interval, status, and follow-up flag. */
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
        appointment.setStatus(status);
        appointment.setReceptionActionRequired(receptionActionRequired);
        return appointment;
    }

    /** Helper constructing a LocalDateTime on fixed date 2030-04-03. */
    private LocalDateTime time(int hour, int minute) {
        return LocalDateTime.of(2030, 4, 3, hour, minute);
    }
}
