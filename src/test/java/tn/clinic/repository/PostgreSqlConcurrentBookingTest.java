package tn.clinic.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tn.clinic.domain.AppointmentRequest;
import tn.clinic.model.Appointment;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.model.AvailabilitySlot;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.model.Specialty;
import tn.clinic.model.User;
import tn.clinic.service.AppointmentService;
import tn.clinic.service.AvailabilityService;
import tn.clinic.service.AuthorizationService;
import tn.clinic.service.ClinicConfig;
import tn.clinic.service.CodeGenerator;
import tn.clinic.service.exception.OverlapException;
import tn.clinic.security.Actor;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Opt-in PostgreSQL multi-threaded concurrency tests (enabled when {@code CLINIC_PG_URL} is set)
 * proving real {@code PESSIMISTIC_WRITE} doctor-row locking serializes competing transactions:
 *   - Simultaneous booking attempts for the same slot yield 1 BOOKED + 1 OverlapException
 *   - Reception cancellation and availability restoration serialize cleanly regardless of arrival order
 *
 * Verifies:
 *   - {@link tn.clinic.service.AppointmentService}
 *   - {@link tn.clinic.service.AvailabilityService}
 *   - {@link tn.clinic.repository.DoctorRepository#findByIdForUpdate}
 * ============================================================
 */
@EnabledIfEnvironmentVariable(named = "CLINIC_PG_URL", matches = "^jdbc:postgresql:.*$")
class PostgreSqlConcurrentBookingTest {
    private static final ZoneId CLINIC_ZONE = ZoneId.of("Africa/Tunis");
    private static EntityManagerFactory entityManagerFactory;

    /** Uses the supplied disposable PostgreSQL schema and refuses to create or update it. */
    @BeforeAll
    static void openPostgreSqlPersistenceUnit() {
        Map<String, Object> settings = new HashMap<>();
        settings.put("jakarta.persistence.jdbc.driver", "org.postgresql.Driver");
        settings.put("jakarta.persistence.jdbc.url", System.getenv("CLINIC_PG_URL"));
        settings.put("jakarta.persistence.jdbc.user", System.getenv().getOrDefault("CLINIC_PG_USER", "clinic_test"));
        settings.put("jakarta.persistence.jdbc.password", System.getenv().getOrDefault("CLINIC_PG_PASSWORD", ""));
        settings.put("hibernate.hbm2ddl.auto", "validate");
        settings.put("hibernate.jpa.compliance.query", "true");
        settings.put("hibernate.show_sql", "false");
        entityManagerFactory = Persistence.createEntityManagerFactory("clinicTestPU", settings);
    }

    /** Releases the provider connection pool after the opt-in test completes. */
    @AfterAll
    static void closePostgreSqlPersistenceUnit() {
        if (entityManagerFactory != null) {
            entityManagerFactory.close();
        }
    }

    /**
     * Starts two independent transactions together and proves PostgreSQL serializes their
     * doctor-row lock/check/insert algorithm: exactly one booking succeeds and one overlaps.
     */
    @Test
    void exactlyOneConcurrentRequestBooksTheSameIntervalOnPostgreSql() throws Exception {
        String token = UUID.randomUUID().toString();
        LocalDateTime dayStart = LocalDateTime.of(2035, 5, 13, 9, 0);
        Long[] ids = persistDoctorAndAvailability(token, dayStart);
        CountDownLatch overlapReads = new CountDownLatch(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            List<Future<String>> results = new ArrayList<>();
            for (int index = 0; index < 2; index++) {
                results.add(workers.submit(() -> attemptBooking(ids[0], overlapReads, ready, start, dayStart)));
            }
            assertTrue(ready.await(30, TimeUnit.SECONDS), "Both PostgreSQL transactions should be ready before release.");
            start.countDown();
            List<String> outcomes = List.of(
                    results.get(0).get(15, TimeUnit.SECONDS),
                    results.get(1).get(15, TimeUnit.SECONDS));
            assertEquals(1, outcomes.stream().filter("BOOKED"::equals).count(), outcomes.toString());
            assertEquals(1, outcomes.stream().filter("OVERLAP"::equals).count(), outcomes.toString());
        } finally {
            start.countDown();
            workers.shutdownNow();
            workers.awaitTermination(5, TimeUnit.SECONDS);
            deleteDoctorGraph(ids[0], ids[1], ids[2]);
        }
    }

    /** Races Reception cancellation against availability restoration when cancellation acquires the doctor lock first. */
    @Test
    void confirmedCancellationWinsAgainstConcurrentAvailabilityRestorationOnPostgreSql() throws Exception {
        // Arrange: persist follow-up appointment with no covering availability window.
        String token = UUID.randomUUID().toString();
        LocalDateTime appointmentStart = LocalDateTime.of(2035, 5, 13, 10, 0);
        String code = "cancel-restore-" + token;
        Long[] ids = persistDoctorAndFollowUp(token, appointmentStart, code);
        CountDownLatch cancellationOwnsDoctorLock = new CountDownLatch(1);
        CountDownLatch releaseCancellation = new CountDownLatch(1);
        CountDownLatch restorationRequestedLock = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            // Worker 1 acquires the doctor write lock and pauses before committing cancellation.
            Future<?> cancellation = workers.submit(() -> recordReceptionCancellation(
                    ids[0], code, true, cancellationOwnsDoctorLock, releaseCancellation));
            assertTrue(cancellationOwnsDoctorLock.await(10, TimeUnit.SECONDS),
                    "Reception cancellation should acquire the doctor write lock.");

            // Worker 2 requests the same doctor lock to restore availability and must block while Worker 1 holds it.
            Future<?> restoration = workers.submit(() -> restoreAvailability(
                    ids[0], appointmentStart, false, restorationRequestedLock, new CountDownLatch(0)));
            assertTrue(restorationRequestedLock.await(10, TimeUnit.SECONDS),
                    "Availability restoration should request the same doctor lock.");
            assertThrows(TimeoutException.class, () -> restoration.get(250, TimeUnit.MILLISECONDS),
                    "Restoration must wait while Reception holds the doctor lock.");

            // Release cancellation commit and verify restoration respects final CANCELLED state.
            releaseCancellation.countDown();
            cancellation.get(10, TimeUnit.SECONDS);
            restoration.get(10, TimeUnit.SECONDS);
            assertEquals(AppointmentStatus.CANCELLED, readStatus(ids[0]));
        } finally {
            releaseCancellation.countDown();
            workers.shutdownNow();
            workers.awaitTermination(5, TimeUnit.SECONDS);
            deleteDoctorGraph(ids[0], ids[1], ids[2]);
        }
    }

    /** Races availability restoration first against Reception cancellation so cancellation refreshes stale pre-lock state. */
    @Test
    void cancellationReloadsAfterWaitingForAvailabilityRestorationOnPostgreSql() throws Exception {
        // Arrange: persist follow-up appointment with no covering availability window.
        String token = UUID.randomUUID().toString();
        LocalDateTime appointmentStart = LocalDateTime.of(2035, 5, 13, 10, 0);
        String code = "restore-first-" + token;
        Long[] ids = persistDoctorAndFollowUp(token, appointmentStart, code);
        CountDownLatch restorationOwnsDoctorLock = new CountDownLatch(1);
        CountDownLatch releaseRestoration = new CountDownLatch(1);
        CountDownLatch cancellationRequestedLock = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            // Worker 1 holds doctor lock during restoration before committing.
            Future<?> restoration = workers.submit(() -> restoreAvailability(
                    ids[0], appointmentStart, true, restorationOwnsDoctorLock, releaseRestoration));
            assertTrue(restorationOwnsDoctorLock.await(10, TimeUnit.SECONDS),
                    "Availability restoration should acquire the doctor write lock.");

            // Worker 2 loads appointment pre-lock then blocks waiting for doctor lock.
            Future<?> cancellation = workers.submit(() -> recordReceptionCancellation(
                    ids[0], code, false, cancellationRequestedLock, new CountDownLatch(0)));
            assertTrue(cancellationRequestedLock.await(10, TimeUnit.SECONDS),
                    "Reception cancellation should request the same doctor lock.");
            assertThrows(TimeoutException.class, () -> cancellation.get(250, TimeUnit.MILLISECONDS),
                    "Cancellation must wait while availability restoration holds the doctor lock.");

            // Release restoration first, then confirm cancellation refreshes and commits CANCELLED.
            releaseRestoration.countDown();
            restoration.get(10, TimeUnit.SECONDS);
            cancellation.get(10, TimeUnit.SECONDS);
            assertEquals(AppointmentStatus.CANCELLED, readStatus(ids[0]));
        } finally {
            releaseRestoration.countDown();
            workers.shutdownNow();
            workers.awaitTermination(5, TimeUnit.SECONDS);
            deleteDoctorGraph(ids[0], ids[1], ids[2]);
        }
    }

    /** Persists a unique graph and commits it so both worker transactions can see it. */
    private Long[] persistDoctorAndAvailability(String token, LocalDateTime dayStart) {
        EntityManager manager = entityManagerFactory.createEntityManager();
        try {
            manager.getTransaction().begin();
            User user = new User();
            user.setEmail("doctor-" + token + "@test.invalid");
            user.setPasswordHash("test-hash");
            user.setFullName("Dr PostgreSQL Concurrent Test");
            user.setRole(Role.DOCTOR);
            user.setActive(true);
            manager.persist(user);

            Specialty specialty = new Specialty("Specialty " + token);
            manager.persist(specialty);

            Doctor doctor = new Doctor();
            doctor.setUser(user);
            doctor.setSpecialty(specialty);
            doctor.setConsultationMinutes(30);
            manager.persist(doctor);
            manager.flush();

            AvailabilitySlot availability = new AvailabilitySlot();
            availability.setDoctor(doctor);
            availability.setStartTime(dayStart);
            availability.setEndTime(dayStart.plusHours(2));
            manager.persist(availability);
            manager.flush();
            Long[] ids = {doctor.getId(), user.getId(), specialty.getId()};
            manager.getTransaction().commit();
            return ids;
        } catch (RuntimeException failure) {
            if (manager.getTransaction().isActive()) manager.getTransaction().rollback();
            throw failure;
        } finally {
            manager.close();
        }
    }

    /** Persists one Reception follow-up appointment with no currently available period. */
    private Long[] persistDoctorAndFollowUp(String token, LocalDateTime start, String code) {
        EntityManager manager = entityManagerFactory.createEntityManager();
        try {
            manager.getTransaction().begin();
            User user = new User();
            user.setEmail("doctor-follow-up-" + token + "@test.invalid");
            user.setPasswordHash("test-hash");
            user.setFullName("Dr PostgreSQL Follow-up Test");
            user.setRole(Role.DOCTOR);
            user.setActive(true);
            manager.persist(user);

            Specialty specialty = new Specialty("Follow-up Specialty " + token);
            manager.persist(specialty);

            Doctor doctor = new Doctor();
            doctor.setUser(user);
            doctor.setSpecialty(specialty);
            doctor.setConsultationMinutes(30);
            manager.persist(doctor);
            manager.flush();

            Appointment appointment = new Appointment();
            appointment.setDoctor(doctor);
            appointment.setCode(code);
            appointment.setStartTime(start);
            appointment.setEndTime(start.plusMinutes(30));
            appointment.setPatientName("Concurrent cancellation patient");
            appointment.setStatus(AppointmentStatus.RECEPTION_ACTION_REQUIRED);
            appointment.setReceptionActionRequired(true);
            appointment.setCreatedAt(start.minusHours(2));
            manager.persist(appointment);
            manager.flush();

            Long[] ids = {doctor.getId(), user.getId(), specialty.getId()};
            manager.getTransaction().commit();
            return ids;
        } catch (RuntimeException failure) {
            if (manager.getTransaction().isActive()) manager.getTransaction().rollback();
            throw failure;
        } finally {
            manager.close();
        }
    }

    /** Executes AppointmentService.cancelForReception inside a thread-owned PostgreSQL transaction. */
    private void recordReceptionCancellation(Long doctorId, String code, boolean holdLock,
                                             CountDownLatch lockSignal,
                                             CountDownLatch continueOperation) {
        EntityManager manager = entityManagerFactory.createEntityManager();
        try {
            manager.getTransaction().begin();
            AppointmentService service = new AppointmentService();
            DoctorRepository lockRepository = holdLock
                    ? new HoldingDoctorRepository(lockSignal, continueOperation)
                    : new RequestingDoctorRepository(lockSignal);
            DoctorRepository doctors = injectEntityManager(lockRepository, manager);
            AppointmentRepository appointments = injectEntityManager(new AppointmentRepository(), manager);
            setService(service, "doctorRepository", doctors);
            setService(service, "appointmentRepository", appointments);
            setService(service, "clinicConfig", new ClinicConfig(
                    Clock.fixed(LocalDateTime.of(2035, 5, 13, 8, 0).atZone(CLINIC_ZONE).toInstant(), CLINIC_ZONE)));
            setService(service, "authorizationService", new AuthorizationService());
            service.cancelForReception(new Actor(40L, "reception@example.test", Role.RECEPTION), code);
            manager.getTransaction().commit();
        } catch (Exception failure) {
            if (manager.getTransaction().isActive()) manager.getTransaction().rollback();
            throw new IllegalStateException("PostgreSQL cancellation failed.", failure);
        } finally {
            if (manager.getTransaction().isActive()) manager.getTransaction().rollback();
            manager.close();
        }
    }

    /** Executes AvailabilityService.addPeriod inside a thread-owned PostgreSQL transaction. */
    private void restoreAvailability(Long doctorId, LocalDateTime appointmentStart, boolean holdLock,
                                     CountDownLatch lockSignal, CountDownLatch continueOperation) {
        EntityManager manager = entityManagerFactory.createEntityManager();
        try {
            manager.getTransaction().begin();
            AvailabilityService service = new AvailabilityService();
            DoctorRepository lockRepository = holdLock
                    ? new HoldingDoctorRepository(lockSignal, continueOperation)
                    : new RequestingDoctorRepository(lockSignal);
            DoctorRepository doctors = injectEntityManager(lockRepository, manager);
            AppointmentRepository appointments = injectEntityManager(new AppointmentRepository(), manager);
            AvailabilitySlotRepository availability = injectEntityManager(new AvailabilitySlotRepository(), manager);
            setService(service, "doctorRepository", doctors);
            setService(service, "appointmentRepository", appointments);
            setService(service, "availabilitySlotRepository", availability);
            setService(service, "clinicConfig", new ClinicConfig(
                    Clock.fixed(LocalDateTime.of(2035, 5, 13, 8, 0).atZone(CLINIC_ZONE).toInstant(), CLINIC_ZONE)));
            setService(service, "authorizationService", new AuthorizationService());
            service.addPeriod(new Actor(40L, "reception@example.test", Role.RECEPTION), doctorId,
                    appointmentStart.minusHours(1), appointmentStart.plusHours(1));
            manager.getTransaction().commit();
        } catch (Exception failure) {
            if (manager.getTransaction().isActive()) manager.getTransaction().rollback();
            throw new IllegalStateException("PostgreSQL availability restoration failed.", failure);
        } finally {
            if (manager.getTransaction().isActive()) manager.getTransaction().rollback();
            manager.close();
        }
    }

    /** Reads the persisted AppointmentStatus in a clean post-commit EntityManager. */
    private AppointmentStatus readStatus(Long doctorId) {
        EntityManager manager = entityManagerFactory.createEntityManager();
        try {
            return manager.createQuery(
                            "SELECT a.status FROM Appointment a WHERE a.doctor.id = :doctorId", AppointmentStatus.class)
                    .setParameter("doctorId", doctorId)
                    .getSingleResult();
        } finally {
            manager.close();
        }
    }

    /** Runs the production service algorithm using a worker-owned PostgreSQL transaction. */
    private String attemptBooking(Long doctorId, CountDownLatch overlapReads,
                                  CountDownLatch ready, CountDownLatch start,
                                  LocalDateTime dayStart) throws Exception {
        EntityManager manager = entityManagerFactory.createEntityManager();
        try {
            manager.getTransaction().begin();
            AppointmentService service = new AppointmentService();
            DoctorRepository doctors = injectEntityManager(new DoctorRepository(), manager);
            AppointmentRepository appointments = injectEntityManager(
                    new CoordinatedAppointmentRepository(overlapReads), manager);
            AvailabilitySlotRepository availability = injectEntityManager(new AvailabilitySlotRepository(), manager);
            UserRepository users = injectEntityManager(new UserRepository(), manager);
            setService(service, "doctorRepository", doctors);
            setService(service, "appointmentRepository", appointments);
            setService(service, "availabilitySlotRepository", availability);
            setService(service, "userRepository", users);
            setService(service, "clinicConfig", new ClinicConfig(
                    Clock.fixed(dayStart.minusHours(2).atZone(CLINIC_ZONE).toInstant(), CLINIC_ZONE)));
            setService(service, "codeGenerator", new CodeGenerator());
            setService(service, "authorizationService", new AuthorizationService());
            ready.countDown();
            start.await();
            service.book(null, new AppointmentRequest(
                    doctorId, dayStart.plusMinutes(30), "Concurrent PostgreSQL patient",
                    "+21620123456", "concurrent.pg@gmail.com"));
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

    /** Deletes only the rows created by this test, using their generated identifiers. */
    private void deleteDoctorGraph(Long doctorId, Long userId, Long specialtyId) {
        EntityManager manager = entityManagerFactory.createEntityManager();
        try {
            manager.getTransaction().begin();
            manager.createQuery("DELETE FROM Appointment a WHERE a.doctor.id = :doctorId")
                    .setParameter("doctorId", doctorId).executeUpdate();
            manager.createQuery("DELETE FROM AvailabilitySlot s WHERE s.doctor.id = :doctorId")
                    .setParameter("doctorId", doctorId).executeUpdate();
            manager.createQuery("DELETE FROM Doctor d WHERE d.id = :doctorId")
                    .setParameter("doctorId", doctorId).executeUpdate();
            manager.createQuery("DELETE FROM User u WHERE u.id = :userId")
                    .setParameter("userId", userId).executeUpdate();
            manager.createQuery("DELETE FROM Specialty s WHERE s.id = :specialtyId")
                    .setParameter("specialtyId", specialtyId).executeUpdate();
            manager.getTransaction().commit();
        } catch (RuntimeException failure) {
            if (manager.getTransaction().isActive()) manager.getTransaction().rollback();
            throw failure;
        } finally {
            manager.close();
        }
    }

    /** Injects a test EntityManager into a repository without booting a Jakarta EE container. */
    private static <T> T injectEntityManager(T repository, EntityManager manager) throws Exception {
        Class<?> type = repository.getClass();
        Field field = null;
        while (type != null && field == null) {
            try {
                field = type.getDeclaredField("entityManager");
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        if (field == null) throw new NoSuchFieldException("entityManager");
        field.setAccessible(true);
        field.set(repository, manager);
        return repository;
    }

    /** Injects a dependency into the directly instantiated service under test. */
    private static void setService(Object service, String fieldName, Object value) throws Exception {
        Field field = service.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(service, value);
    }

    /** Adds a bounded barrier after overlap reads so removing the row lock exposes a double booking. */
    private static final class CoordinatedAppointmentRepository extends AppointmentRepository {
        private final CountDownLatch bothOverlapReads;

        private CoordinatedAppointmentRepository(CountDownLatch bothOverlapReads) {
            this.bothOverlapReads = bothOverlapReads;
        }

        /** Counts overlap check and holds at a brief latch so unserialized locks would double-book. */
        @Override
        public long countOverlapping(Long doctorId, LocalDateTime requestedStart, LocalDateTime requestedEnd) {
            long count = super.countOverlapping(doctorId, requestedStart, requestedEnd);
            bothOverlapReads.countDown();
            try {
                bothOverlapReads.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("PostgreSQL concurrent booking test was interrupted.", exception);
            }
            return count;
        }
    }

    /** DoctorRepository spy that acquires the PESSIMISTIC_WRITE lock and pauses until released. */
    private static final class HoldingDoctorRepository extends DoctorRepository {
        private final CountDownLatch lockAcquired;
        private final CountDownLatch continueOperation;
        private final AtomicBoolean firstLock = new AtomicBoolean(true);

        private HoldingDoctorRepository(CountDownLatch lockAcquired, CountDownLatch continueOperation) {
            this.lockAcquired = lockAcquired;
            this.continueOperation = continueOperation;
        }

        /** Acquires the row lock and signals/waits on the first call so the competitor blocks deterministically. */
        @Override
        public Doctor findByIdForUpdate(Long doctorId, int timeoutMillis) {
            Doctor doctor = super.findByIdForUpdate(doctorId, timeoutMillis);
            if (firstLock.compareAndSet(true, false)) {
                lockAcquired.countDown();
                try {
                    if (!continueOperation.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timed out waiting to release the PostgreSQL doctor lock.");
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("PostgreSQL doctor lock holder was interrupted.", exception);
                }
            }
            return doctor;
        }
    }

    /** DoctorRepository spy signaling just before requesting the contending PESSIMISTIC_WRITE lock. */
    private static final class RequestingDoctorRepository extends DoctorRepository {
        private final CountDownLatch lockRequested;

        private RequestingDoctorRepository(CountDownLatch lockRequested) {
            this.lockRequested = lockRequested;
        }

        /** Signals lock attempt before blocking on PostgreSQL row lock acquisition. */
        @Override
        public Doctor findByIdForUpdate(Long doctorId, int timeoutMillis) {
            lockRequested.countDown();
            return super.findByIdForUpdate(doctorId, timeoutMillis);
        }
    }

}
