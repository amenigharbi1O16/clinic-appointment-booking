package tn.clinic.repository;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import tn.clinic.domain.AppointmentRequest;
import tn.clinic.model.AvailabilitySlot;
import tn.clinic.model.Doctor;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.AuthorizationService;
import tn.clinic.service.ClinicConfig;
import tn.clinic.service.CodeGenerator;
import tn.clinic.service.exception.OverlapException;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Multi-threaded H2 JPA concurrency test verifying {@link AppointmentService}
 * serialization under {@code PESSIMISTIC_WRITE} doctor row locking: when two
 * concurrent transactions attempt to book the exact same doctor slot at the
 * same time, exactly one commits {@code BOOKED} and the second fails with {@link OverlapException}.
 *
 * Verifies:
 *   - {@link tn.clinic.service.AppointmentService#book}
 *   - {@link tn.clinic.repository.DoctorRepository#findByIdForUpdate}
 *   - {@link tn.clinic.repository.AppointmentRepository#countOverlapping}
 * ============================================================
 */
class ConcurrentBookingTest extends JpaRepositoryIntegrationTestSupport {

    private final CountDownLatch overlapReads = new CountDownLatch(2);

    /** Races two independent worker transactions for one doctor slot and verifies 1 BOOKED vs 1 OVERLAP. */
    @Test void exactlyOneConcurrentRequestBooksTheSameInterval() throws Exception {
        // Arrange: commit doctor + morning availability so both worker EntityManagers can see them.
        Doctor doctor = persistDoctorGraph();
        AvailabilitySlot slot = new AvailabilitySlot();
        slot.setDoctor(doctor);
        slot.setStartTime(LocalDateTime.of(2026, 5, 12, 9, 0));
        slot.setEndTime(LocalDateTime.of(2026, 5, 12, 11, 0));
        entityManager.persist(slot);
        entityManager.getTransaction().commit();

        // Synchronize two concurrent workers to launch simultaneously.
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            List<Future<String>> results = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                results.add(workers.submit(() -> attemptBooking(doctor.getId(), ready, start)));
            }
            assertTrue(ready.await(30, TimeUnit.SECONDS), "Both transactions should be ready before release.");
            start.countDown();
            List<String> outcomes = List.of(
                    results.get(0).get(15, TimeUnit.SECONDS),
                    results.get(1).get(15, TimeUnit.SECONDS));
            // Assert: serialization via PESSIMISTIC_WRITE yields 1 success and 1 OverlapException.
            assertEquals(1, outcomes.stream().filter("BOOKED"::equals).count(), outcomes.toString());
            assertEquals(1, outcomes.stream().filter("OVERLAP"::equals).count(), outcomes.toString());
        } finally {
            start.countDown();
            workers.shutdownNow();
            workers.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    /** Runs the full service algorithm inside a separate thread-owned JPA transaction. */
    private String attemptBooking(Long doctorId, CountDownLatch ready, CountDownLatch start) throws Exception {
        EntityManager manager = createIndependentEntityManager();
        try {
            // Wire isolated thread-local EntityManager and repositories before waiting at start barrier.
            manager.getTransaction().begin();
            AppointmentService service = new AppointmentService();
            DoctorRepository doctorRepository = injectEntityManager(new DoctorRepository());
            AppointmentRepository appointmentRepository = new CoordinatedAppointmentRepository(overlapReads);
            AvailabilitySlotRepository availabilityRepository = injectEntityManager(new AvailabilitySlotRepository());
            UserRepository userRepository = injectEntityManager(new UserRepository());
            setEntityManager(doctorRepository, manager);
            setEntityManager(appointmentRepository, manager);
            setEntityManager(availabilityRepository, manager);
            setEntityManager(userRepository, manager);
            setService(service, "doctorRepository", doctorRepository);
            setService(service, "appointmentRepository", appointmentRepository);
            setService(service, "availabilitySlotRepository", availabilityRepository);
            setService(service, "userRepository", userRepository);
            setService(service, "clinicConfig", new ClinicConfig(Clock.fixed(
                    Instant.parse("2026-05-12T07:00:00Z"), ZoneId.of("Africa/Tunis"))));
            setService(service, "codeGenerator", new CodeGenerator());
            setService(service, "authorizationService", new AuthorizationService());
            ready.countDown();
            start.await();
            // Execute booking under transaction and commit if uncontested.
            service.book(null, new AppointmentRequest(doctorId,
                    LocalDateTime.of(2026, 5, 12, 9, 30), "Concurrent patient", "+21620123456", "concurrent.patient@gmail.com"));
            manager.getTransaction().commit();
            return "BOOKED";
        } catch (OverlapException expected) {
            if (manager.getTransaction().isActive()) manager.getTransaction().rollback();
            return "OVERLAP";
        } catch (RuntimeException failure) {
            if (manager.getTransaction().isActive()) manager.getTransaction().rollback();
            throw failure;
        } finally {
            if (manager.getTransaction().isActive()) manager.getTransaction().rollback();
            manager.close();
        }
    }

    /** Replaces the repository's base-test manager with the worker's isolated context. */
    private void setEntityManager(Object repository, EntityManager manager) throws Exception {
        Class<?> type = repository.getClass();
        Field field = null;
        while (type != null && field == null) {
            try { field = type.getDeclaredField("entityManager"); }
            catch (NoSuchFieldException ignored) { type = type.getSuperclass(); }
        }
        if (field == null) throw new NoSuchFieldException("entityManager");
        field.setAccessible(true);
        field.set(repository, manager);
    }

    /** Injects one dependency into the un-managed service instance used by the integration test. */
    private void setService(AppointmentService service, String fieldName, Object value) throws Exception {
        Field field = AppointmentService.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(service, value);
    }

    /**
     * Gives both unlocked transactions time to finish the overlap read before either inserts.
     * With the doctor lock, the first reader times out here, commits, and the second sees its row.
     */
    private static final class CoordinatedAppointmentRepository extends AppointmentRepository {
        private final CountDownLatch bothOverlapReads;

        private CoordinatedAppointmentRepository(CountDownLatch bothOverlapReads) {
            this.bothOverlapReads = bothOverlapReads;
        }

        /** Counts overlap check and briefly pauses to prove lock-based serialization holds off the loser. */
        @Override
        public long countOverlapping(Long doctorId, LocalDateTime requestedStart, LocalDateTime requestedEnd) {
            long count = super.countOverlapping(doctorId, requestedStart, requestedEnd);
            bothOverlapReads.countDown();
            try {
                bothOverlapReads.await(500, TimeUnit.MILLISECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Concurrent booking test was interrupted.", exception);
            }
            return count;
        }
    }
}
