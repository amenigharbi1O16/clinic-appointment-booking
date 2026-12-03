package tn.clinic.repository;

import org.junit.jupiter.api.Test;
import tn.clinic.model.AvailabilitySlot;
import tn.clinic.model.Doctor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * H2 JPA integration tests verifying {@link AvailabilitySlotRepository}
 * half-open interval overlap, containment coverage, and exact-window JPQL queries.
 *
 * Verifies:
 *   - {@link tn.clinic.repository.AvailabilitySlotRepository}
 * ============================================================
 */
class AvailabilitySlotRepositoryIntegrationTest extends JpaRepositoryIntegrationTestSupport {

    /** Exercises overlap, containment coverage, and exact-match queries against a persisted 09:00-12:00 slot. */
    @Test
    void queriesPersistedAvailabilityByOverlapCoverageAndExactRange() {
        // Arrange: persist a 09:00-12:00 availability window for the test doctor.
        AvailabilitySlotRepository repository = injectEntityManager(
                new AvailabilitySlotRepository());
        Doctor doctor = persistDoctorGraph();
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setDoctor(doctor);
        slot.setStartTime(time(9, 0));
        slot.setEndTime(time(12, 0));
        repository.save(slot);
        entityManager.flush();

        // Assert: overlapping window matches, adjacent [12:00,13:00) does not, coverage & exact match behave strictly.
        assertEquals(1, repository.findByDoctorAndInterval(
                doctor.getId(), time(11, 30), time(12, 30)).size());
        assertTrue(repository.findByDoctorAndInterval(
                doctor.getId(), time(12, 0), time(13, 0)).isEmpty(),
                "A query starting at the slot end is adjacent, not overlapping");
        assertTrue(repository.existsCoveringInterval(
                doctor.getId(), time(9, 30), time(11, 30)));
        assertFalse(repository.existsCoveringInterval(
                doctor.getId(), time(8, 30), time(9, 30)));
        assertTrue(repository.existsExactForDoctor(
                doctor.getId(), time(9, 0), time(12, 0)));
        assertFalse(repository.existsExactForDoctor(
                doctor.getId(), time(9, 0), time(11, 0)));
    }

    /** Helper constructing a LocalDateTime on fixed date 2030-04-03. */
    private LocalDateTime time(int hour, int minute) {
        return LocalDateTime.of(2030, 4, 3, hour, minute);
    }
}
