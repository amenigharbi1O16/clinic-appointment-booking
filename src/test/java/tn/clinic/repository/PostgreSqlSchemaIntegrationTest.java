package tn.clinic.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tn.clinic.model.Appointment;
import tn.clinic.model.AppointmentStatus;
import tn.clinic.model.AvailabilitySlot;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.model.Specialty;
import tn.clinic.model.User;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Opt-in check against a real PostgreSQL database. Set CLINIC_PG_URL only after applying
 * src/main/resources/db/schema-postgres.sql to a disposable or dedicated test database.
 */
@EnabledIfEnvironmentVariable(named = "CLINIC_PG_URL", matches = "^jdbc:postgresql:.*$")
class PostgreSqlSchemaIntegrationTest {
    private static EntityManagerFactory entityManagerFactory;

    @BeforeAll
    static void openPostgreSqlPersistenceUnit() {
        Map<String, Object> settings = new HashMap<>();
        settings.put("jakarta.persistence.jdbc.driver", "org.postgresql.Driver");
        settings.put("jakarta.persistence.jdbc.url", System.getenv("CLINIC_PG_URL"));
        settings.put("jakarta.persistence.jdbc.user", System.getenv().getOrDefault("CLINIC_PG_USER", "clinic_test"));
        settings.put("jakarta.persistence.jdbc.password", System.getenv().getOrDefault("CLINIC_PG_PASSWORD", ""));
        // Validate the hand-applied SQL instead of allowing Hibernate to create a second schema.
        settings.put("hibernate.hbm2ddl.auto", "validate");
        settings.put("hibernate.jpa.compliance.query", "true");
        settings.put("hibernate.show_sql", "false");
        entityManagerFactory = Persistence.createEntityManagerFactory("clinicTestPU", settings);
    }

    @AfterAll
    static void closePostgreSqlPersistenceUnit() {
        if (entityManagerFactory != null) {
            entityManagerFactory.close();
        }
    }

    @Test
    void schemaValidatesAndRealJpaQueriesRespectIntervalBoundaries() throws Exception {
        String unique = UUID.randomUUID().toString();
        LocalDateTime dayStart = LocalDateTime.of(2035, 5, 13, 9, 0);
        EntityManager entityManager = entityManagerFactory.createEntityManager();
        try {
            entityManager.getTransaction().begin();
            User user = new User();
            user.setEmail("doctor-" + unique + "@test.invalid");
            user.setPasswordHash("test-hash");
            user.setFullName("Dr PostgreSQL Test");
            user.setRole(Role.DOCTOR);
            user.setActive(true);
            entityManager.persist(user);

            Specialty specialty = new Specialty("Specialty " + unique);
            entityManager.persist(specialty);

            Doctor doctor = new Doctor();
            doctor.setUser(user);
            doctor.setSpecialty(specialty);
            doctor.setConsultationMinutes(30);
            entityManager.persist(doctor);
            entityManager.flush();

            AvailabilitySlot period = new AvailabilitySlot();
            period.setDoctor(doctor);
            period.setStartTime(dayStart);
            period.setEndTime(dayStart.plusHours(2));
            entityManager.persist(period);

            Appointment appointment = new Appointment();
            appointment.setDoctor(doctor);
            appointment.setCode("pg-" + unique);
            appointment.setStartTime(dayStart.plusMinutes(30));
            appointment.setEndTime(dayStart.plusHours(1));
            appointment.setPatientName("PostgreSQL test patient");
            appointment.setStatus(AppointmentStatus.BOOKED);
            appointment.setCreatedAt(dayStart.minusDays(1));
            appointment.setReceptionActionRequired(false);
            entityManager.persist(appointment);
            entityManager.flush();

            AppointmentRepository appointments = injectEntityManager(new AppointmentRepository(), entityManager);
            AvailabilitySlotRepository availability =
                    injectEntityManager(new AvailabilitySlotRepository(), entityManager);
            assertTrue(availability.existsCoveringInterval(doctor.getId(), dayStart, dayStart.plusHours(2)));
            assertEquals(1L, appointments.countOverlapping(doctor.getId(),
                    dayStart.plusMinutes(45), dayStart.plusMinutes(75)));
            // Half-open intervals touch safely: 10:00 is not an overlap with an appointment ending at 10:00.
            assertEquals(0L, appointments.countOverlapping(doctor.getId(),
                    dayStart.plusHours(1), dayStart.plusMinutes(90)));

            entityManager.getTransaction().rollback();
        } finally {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            entityManager.close();
        }
    }

    private static <T> T injectEntityManager(T repository, EntityManager entityManager) throws Exception {
        Field field = repository.getClass().getDeclaredField("entityManager");
        field.setAccessible(true);
        field.set(repository, entityManager);
        return repository;
    }
}
