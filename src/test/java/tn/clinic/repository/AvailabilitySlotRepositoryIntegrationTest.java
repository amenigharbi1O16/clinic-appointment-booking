package tn.clinic.repository;

import org.junit.jupiter.api.Test;
import tn.clinic.model.AvailabilitySlot;
import tn.clinic.model.Doctor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AvailabilitySlotRepositoryIntegrationTest extends JpaRepositoryIntegrationTestSupport {

    @Test
    void queriesPersistedAvailabilityByOverlapCoverageAndExactRange() {
        AvailabilitySlotRepository repository = injectEntityManager(
                new AvailabilitySlotRepository());
        Doctor doctor = persistDoctorGraph();
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setDoctor(doctor);
        slot.setStartTime(time(9, 0));
        slot.setEndTime(time(12, 0));
        repository.save(slot);
        entityManager.flush();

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

    private LocalDateTime time(int hour, int minute) {
        return LocalDateTime.of(2030, 4, 3, hour, minute);
    }
}
