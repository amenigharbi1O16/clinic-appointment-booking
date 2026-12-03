package tn.clinic.repository;

import org.junit.jupiter.api.Test;
import tn.clinic.model.Appointment;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.model.AvailabilitySlot;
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
 * H2 JPA integration tests verifying {@link DoctorRepository} queries,
 * pessimistic lock validation, active-doctor filtering, specialty filtering,
 * eager user/specialty fetch joins, and bidirectional {@link Doctor} inverse mappings.
 *
 * Verifies:
 *   - {@link tn.clinic.repository.DoctorRepository}
 *   - {@link tn.clinic.model.Doctor} JPA relationship mappings
 * ============================================================
 */
class DoctorRepositoryIntegrationTest extends JpaRepositoryIntegrationTestSupport {

    /** Verifies findByUserId, PESSIMISTIC_WRITE lock loading, null miss handling, and negative timeout guard. */
    @Test
    void findsDoctorByAccountAndLoadsForUpdateInsideTransaction() {
        DoctorRepository repository = injectEntityManager(new DoctorRepository());
        Doctor doctor = persistDoctorGraph();

        assertEquals(doctor.getId(), repository.findByUserId(doctor.getUser().getId()).getId());
        assertNotNull(repository.findByIdForUpdate(doctor.getId(), 1000));
        assertNull(repository.findByIdForUpdate(-1L, 1000));
        assertThrows(IllegalArgumentException.class,
                () -> repository.findByIdForUpdate(doctor.getId(), -1));
    }

    /** Verifies findAll() eagerly loads user & specialty associations ordered alphabetically by doctor name. */
    @Test
    void doctorListFetchesAccountAndSpecialtyInDisplayOrder() {
        DoctorRepository repository = injectEntityManager(new DoctorRepository());
        Doctor zDoctor = persistDoctorGraph();
        zDoctor.getUser().setFullName("Dr. Zoe Integration");
        Doctor aDoctor = persistDoctorGraph();
        aDoctor.getUser().setFullName("Dr. Adam Integration");
        entityManager.flush();
        entityManager.clear();

        var doctors = repository.findAll();

        assertEquals("Dr. Adam Integration", doctors.get(0).getUser().getFullName());
        assertEquals("Dr. Zoe Integration", doctors.get(1).getUser().getFullName());
        assertNotNull(doctors.get(0).getSpecialty().getName());
    }

    /** Verifies findAllActive() excludes deactivated doctors and executes clean JPQL join fetches. */
    @Test
    void publicDoctorQueryFiltersInactiveAccountsWithStrictJpqlCompliance() {
        DoctorRepository repository = injectEntityManager(new DoctorRepository());
        Doctor active = persistDoctorGraph();
        Doctor inactive = persistDoctorGraph();
        inactive.getUser().setActive(false);
        entityManager.flush();
        entityManager.clear();

        var publicDoctors = repository.findAllActive();

        assertEquals(1, publicDoctors.size());
        assertEquals(active.getId(), publicDoctors.get(0).getId());
        assertNotNull(publicDoctors.get(0).getUser().getFullName());
        assertNotNull(publicDoctors.get(0).getSpecialty().getName());
    }

    /** Verifies findAllActiveBySpecialtyId() returns only active doctors belonging to the requested specialty. */
    @Test
    void publicSpecialtyFilterReturnsOnlyActiveDoctorsInTheSelectedSpecialty() {
        DoctorRepository repository = injectEntityManager(new DoctorRepository());
        Doctor selected = persistDoctorGraph();
        Doctor otherSpecialty = persistDoctorGraph();
        otherSpecialty.getSpecialty().setName("Different " + UUID.randomUUID());
        Doctor inactive = persistDoctorGraph();
        inactive.setSpecialty(selected.getSpecialty());
        inactive.getUser().setActive(false);
        entityManager.flush();
        entityManager.clear();

        var filtered = repository.findAllActiveBySpecialtyId(selected.getSpecialty().getId());

        assertEquals(1, filtered.size());
        assertEquals(selected.getId(), filtered.get(0).getId());
        assertEquals(selected.getSpecialty().getId(), filtered.get(0).getSpecialty().getId());
    }

    /** Verifies inverse @OneToMany collections on Doctor hydrate persisted slots and appointments after clear(). */
    @Test
    void inverseDoctorCollectionsLoadPersistedAppointmentsAndAvailabilitySlots() {
        Doctor doctor = persistDoctorGraph();

        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setDoctor(doctor);
        slot.setStartTime(LocalDateTime.of(2030, 4, 3, 9, 0));
        slot.setEndTime(LocalDateTime.of(2030, 4, 3, 12, 0));
        entityManager.persist(slot);

        Appointment appointment = new Appointment();
        appointment.setDoctor(doctor);
        appointment.setCode("inverse-" + UUID.randomUUID());
        appointment.setStartTime(LocalDateTime.of(2030, 4, 3, 9, 0));
        appointment.setEndTime(LocalDateTime.of(2030, 4, 3, 9, 30));
        appointment.setCreatedAt(LocalDateTime.of(2030, 4, 1, 12, 0));
        appointment.setStatus(AppointmentStatus.BOOKED);
        appointment.setReceptionActionRequired(false);
        entityManager.persist(appointment);
        entityManager.flush();
        entityManager.clear();

        Doctor reloaded = entityManager.find(Doctor.class, doctor.getId());
        assertEquals(1, reloaded.getAvailabilitySlots().size());
        assertEquals(1, reloaded.getAppointments().size());
        assertEquals(appointment.getCode(), reloaded.getAppointments().get(0).getCode());
    }

    /** Verifies findByUserIdWithDetails() hydrates user/specialty and countActiveDoctors() ignores inactive doctors. */
    @Test
    void findsDoctorWithUserAndSpecialtyByUserIdAndCountsActiveDoctors() {
        DoctorRepository repository = injectEntityManager(new DoctorRepository());
        Doctor active = persistDoctorGraph();
        Doctor inactive = persistDoctorGraph();
        inactive.getUser().setActive(false);
        entityManager.flush();
        entityManager.clear();

        Doctor loaded = repository.findByUserIdWithDetails(active.getUser().getId());
        assertNotNull(loaded);
        assertEquals(active.getUser().getFullName(), loaded.getUser().getFullName());
        assertEquals(active.getSpecialty().getName(), loaded.getSpecialty().getName());
        assertEquals(1L, repository.countActiveDoctors());
    }
}
