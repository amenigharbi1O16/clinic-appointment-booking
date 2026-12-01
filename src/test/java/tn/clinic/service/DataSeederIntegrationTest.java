package tn.clinic.service;

import org.junit.jupiter.api.Test;
import tn.clinic.model.Role;
import tn.clinic.model.User;
import tn.clinic.repository.AvailabilitySlotRepository;
import tn.clinic.repository.DoctorRepository;
import tn.clinic.repository.JpaRepositoryIntegrationTestSupport;
import tn.clinic.repository.SpecialtyRepository;
import tn.clinic.repository.UserRepository;
import tn.clinic.security.PasswordHasher;

import java.lang.reflect.Field;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataSeederIntegrationTest extends JpaRepositoryIntegrationTestSupport {

    @Test
    void seedsDevDataOnceAndHonorsTheSelectedMavenProfile() throws ReflectiveOperationException {
        SpecialtyRepository specialtyRepository = injectEntityManager(new SpecialtyRepository());
        DoctorRepository doctorRepository = injectEntityManager(new DoctorRepository());
        AvailabilitySlotRepository slotRepository = injectEntityManager(
                new AvailabilitySlotRepository());
        UserRepository userRepository = injectEntityManager(new UserRepository());
        PasswordHasher passwordHasher = new PasswordHasher();

        DataSeeder seeder = new DataSeeder();
        setField(seeder, "specialtyRepository", specialtyRepository);
        setField(seeder, "doctorRepository", doctorRepository);
        setField(seeder, "availabilitySlotRepository", slotRepository);
        setField(seeder, "userRepository", userRepository);
        setField(seeder, "passwordHasher", passwordHasher);
        setField(seeder, "clinicConfig", new ClinicConfig());

        boolean seedEnabled = isSeedEnabledForThisBuild();
        seeder.seed();
        seeder.seed();

        long userCount = entityManager.createQuery(
                        "SELECT COUNT(u) FROM User u", Long.class)
                .getSingleResult();
        long slotCount = entityManager.createQuery(
                        "SELECT COUNT(s) FROM AvailabilitySlot s", Long.class)
                .getSingleResult();

        if (!seedEnabled) {
            assertEquals(0, userCount);
            assertEquals(0, specialtyRepository.findAll().size());
            assertEquals(0, doctorRepository.findAll().size());
            assertEquals(0, slotCount);
            return;
        }

        assertEquals(4, userCount, "Three doctors and one receptionist are seeded");
        assertEquals(3, specialtyRepository.findAll().size());
        assertEquals(3, doctorRepository.findAll().size());
        assertEquals(5, slotCount, "The repeated seed call must not duplicate availability");

        User doctorAccount = userRepository.findByEmail("ahmed.benali@gmail.com");
        assertEquals(Role.DOCTOR, doctorAccount.getRole());
        assertTrue(doctorAccount.isActive());
        assertNotEquals("Doctor@123", doctorAccount.getPasswordHash());
        assertFalse(doctorAccount.getPasswordHash().contains("Doctor@123"));
        assertTrue(passwordHasher.matches("Doctor@123", doctorAccount.getPasswordHash()));

        User receptionAccount = userRepository.findByEmail("reception.staff@gmail.com");
        assertEquals(Role.RECEPTION, receptionAccount.getRole());
        assertTrue(passwordHasher.matches("Recept@123", receptionAccount.getPasswordHash()));
    }

    private boolean isSeedEnabledForThisBuild() {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader()
                .getResourceAsStream("clinic.properties")) {
            if (input == null) {
                throw new IllegalStateException("Filtered clinic.properties is missing");
            }
            properties.load(input);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read filtered clinic.properties", exception);
        }
        return Boolean.parseBoolean(properties.getProperty("clinic.seed.enabled", "false"));
    }

    private void setField(Object target, String name, Object value)
            throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
