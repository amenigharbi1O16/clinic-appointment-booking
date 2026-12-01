package tn.clinic.service;

import jakarta.annotation.PostConstruct;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import tn.clinic.model.AvailabilitySlot;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.model.Specialty;
import tn.clinic.model.User;
import tn.clinic.repository.AvailabilitySlotRepository;
import tn.clinic.repository.DoctorRepository;
import tn.clinic.repository.SpecialtyRepository;
import tn.clinic.repository.UserRepository;
import tn.clinic.security.PasswordHasher;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Properties;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Development-only startup initializer (clinic.seed.enabled=true in dev profile; disabled in prod).
 * Ensures only test staff login emails/accounts, medical specialties, and starter availability
 * windows exist so QA and automated testing can sign in immediately without hardcoded patient
 * appointments or static dashboard fixtures.
 *
 * Flow:
 *   Container Startup -> DataSeeder (@Singleton @Startup)
 *                          -> SpecialtyRepository / UserRepository / DoctorRepository / AvailabilitySlotRepository -> DB
 */
@Singleton
@Startup
public class DataSeeder {

    @Inject
    private SpecialtyRepository specialtyRepository;

    @Inject
    private DoctorRepository doctorRepository;

    @Inject
    private AvailabilitySlotRepository availabilitySlotRepository;

    @Inject
    private UserRepository userRepository;

    @Inject
    private PasswordHasher passwordHasher;

    @Inject
    private ClinicConfig clinicConfig;

    /** Creates the development sample graph once, or does nothing when the profile disables seeding. */
    @PostConstruct
    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public void seed() {
        if (!isSeedingEnabled()) {
            return;
        }

        Specialty cardiology = ensureSpecialty("Cardiology");
        Specialty pediatrics = ensureSpecialty("Pediatrics");
        Specialty dermatology = ensureSpecialty("Dermatology");

        User ahmedUser = ensureStaffUser(
                "ahmed.benali@gmail.com", "Doctor@123", "Dr. Ahmed Ben Ali", Role.DOCTOR);
        User saraUser = ensureStaffUser(
                "sara.trabelsi@gmail.com", "Doctor@123", "Dr. Sara Trabelsi", Role.DOCTOR);
        User youssefUser = ensureStaffUser(
                "youssef.gharbi@gmail.com", "Doctor@123", "Dr. Youssef Gharbi", Role.DOCTOR);
        ensureStaffUser(
                "reception.staff@gmail.com", "Recept@123", "Reception Staff", Role.RECEPTION);

        Doctor ahmed = ensureDoctorProfile(ahmedUser, cardiology, 30);
        Doctor sara = ensureDoctorProfile(saraUser, pediatrics, 20);
        Doctor youssef = ensureDoctorProfile(youssefUser, dermatology, 30);

        LocalDate nextDay = clinicConfig.now().toLocalDate().plusDays(1);
        seedSlot(ahmed, nextDay, LocalTime.of(9, 0), LocalTime.of(12, 0));
        seedSlot(ahmed, nextDay, LocalTime.of(13, 0), LocalTime.of(16, 0));
        seedSlot(sara, nextDay, LocalTime.of(9, 0), LocalTime.of(12, 0));
        seedSlot(sara, nextDay, LocalTime.of(13, 0), LocalTime.of(16, 0));
        seedSlot(youssef, nextDay, LocalTime.of(9, 0), LocalTime.of(13, 0));
    }

    /** Reuses a specialty from an earlier seed run, or creates it once. */
    private Specialty ensureSpecialty(String name) {
        Specialty specialty = specialtyRepository.findByName(name);
        if (specialty == null) {
            specialty = new Specialty(name);
            specialtyRepository.save(specialty);
        }
        return specialty;
    }

    /** Reuses a demo staff account or creates it with a BCrypt hash and the requested role. */
    private User ensureStaffUser(String email, String plainPassword, String fullName, Role role) {
        User user = userRepository.findByEmail(email);
        if (user != null) {
            if (user.getRole() != role) {
                throw new IllegalStateException("Seed account has an unexpected role: " + email);
            }
            return user;
        }

        user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordHasher.hash(plainPassword));
        user.setFullName(fullName);
        user.setRole(role);
        user.setActive(true);
        userRepository.save(user);
        return user;
    }

    /** Creates a doctor's profile only when the demo account does not already have one. */
    private Doctor ensureDoctorProfile(User user, Specialty specialty, int consultationMinutes) {
        Doctor doctor = doctorRepository.findByUserId(user.getId());
        if (doctor == null) {
            doctor = new Doctor();
            doctor.setUser(user);
            doctor.setSpecialty(specialty);
            doctor.setConsultationMinutes(consultationMinutes);
            doctorRepository.save(doctor);
        }
        return doctor;
    }

    /** Creates one example availability period unless the exact period already exists. */
    private void seedSlot(Doctor doctor, LocalDate day, LocalTime start, LocalTime end) {
        LocalDateTime startTime = day.atTime(start);
        LocalDateTime endTime = day.atTime(end);
        if (!availabilitySlotRepository.existsExactForDoctor(doctor.getId(), startTime, endTime)) {
            AvailabilitySlot slot = new AvailabilitySlot();
            slot.setDoctor(doctor);
            slot.setStartTime(startTime);
            slot.setEndTime(endTime);
            availabilitySlotRepository.save(slot);
        }
    }

    /** Reads the Maven-filtered switch that keeps demo accounts in dev only. */
    private boolean isSeedingEnabled() {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader()
                .getResourceAsStream("clinic.properties")) {
            if (input == null) {
                throw new IllegalStateException("clinic.properties is missing");
            }
            properties.load(input);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read clinic.properties", exception);
        }
        return Boolean.parseBoolean(properties.getProperty("clinic.seed.enabled", "false"));
    }
}
