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

public abstract class JpaRepositoryIntegrationTestSupport {

    private static EntityManagerFactory entityManagerFactory;

    protected EntityManager entityManager;

    /** Creates an additional independent persistence context for concurrency scenarios. */
    protected EntityManager createIndependentEntityManager() {
        return entityManagerFactory.createEntityManager();
    }

    @BeforeAll
    protected static void createTestPersistenceUnit() {
        entityManagerFactory = Persistence.createEntityManagerFactory("clinicTestPU");
    }

    @AfterAll
    protected static void closeTestPersistenceUnit() {
        if (entityManagerFactory != null) {
            entityManagerFactory.close();
        }
    }

    @BeforeEach
    protected void openEntityManagerAndTransaction() {
        entityManager = entityManagerFactory.createEntityManager();
        entityManager.getTransaction().begin();
    }

    @AfterEach
    protected void rollBackAndCloseEntityManager() {
        if (entityManager != null) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            entityManager.close();
        }
    }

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
