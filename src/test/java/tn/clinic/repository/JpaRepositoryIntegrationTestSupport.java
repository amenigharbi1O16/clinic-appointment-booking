package tn.clinic.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.model.Specialty;
import tn.clinic.model.User;

import java.lang.reflect.Field;
import java.util.UUID;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Shared abstract JUnit 5 base harness for H2 JPA integration tests using the
 * {@code clinicTestPU} persistence unit. Manages EntityManagerFactory lifecycle,
 * per-test transaction start + automatic rollback isolation, reflective
 * EntityManager injection, and active Doctor graph fixtures.
 *
 * Collaborates with:
 *   - Persistence unit {@code clinicTestPU} (src/test/resources/META-INF/persistence.xml)
 *   - Subclasses in {@code tn.clinic.repository} and {@code tn.clinic.service}
 * ============================================================
 */
public abstract class JpaRepositoryIntegrationTestSupport {

    private static EntityManagerFactory entityManagerFactory;

    protected EntityManager entityManager;

    /** Creates an additional independent persistence context for concurrency scenarios. */
    protected EntityManager createIndependentEntityManager() {
        return entityManagerFactory.createEntityManager();
    }

    /** Boots the shared H2 EntityManagerFactory once before any subclass test runs. */
    @BeforeAll
    protected static void createTestPersistenceUnit() {
        entityManagerFactory = Persistence.createEntityManagerFactory("clinicTestPU");
    }

    /** Closes the shared EntityManagerFactory after all subclass tests complete. */
    @AfterAll
    protected static void closeTestPersistenceUnit() {
        if (entityManagerFactory != null) {
            entityManagerFactory.close();
        }
    }

    /** Opens a fresh EntityManager and begins an isolated local transaction before each test. */
    @BeforeEach
    protected void openEntityManagerAndTransaction() {
        entityManager = entityManagerFactory.createEntityManager();
        entityManager.getTransaction().begin();
    }

    /** Rolls back any active test transaction and closes the EntityManager to isolate test data. */
    @AfterEach
    protected void rollBackAndCloseEntityManager() {
        if (entityManager != null) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            entityManager.close();
        }
    }

    /** Reflectively injects the per-test EntityManager into a repository instance. */
    protected <T> T injectEntityManager(T repository) {
        try {
            Field field = repository.getClass().getDeclaredField("entityManager");
            field.setAccessible(true);
            field.set(repository, entityManager);
            return repository;
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not inject the test EntityManager", exception);
        }
    }

    /** Persists and flushes a unique active User, Specialty, and 30-min Doctor graph for tests. */
    protected Doctor persistDoctorGraph() {
        String token = UUID.randomUUID().toString();

        User user = new User();
        user.setEmail("doctor-" + token + "@test.invalid");
        user.setPasswordHash("test-hash");
        user.setFullName("Dr. Integration Test");
        user.setRole(Role.DOCTOR);
        user.setActive(true);
        entityManager.persist(user);

        Specialty specialty = new Specialty("Specialty " + token);
        entityManager.persist(specialty);

        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setSpecialty(specialty);
        doctor.setConsultationMinutes(30);
        entityManager.persist(doctor);
        entityManager.flush();
        return doctor;
    }
}
