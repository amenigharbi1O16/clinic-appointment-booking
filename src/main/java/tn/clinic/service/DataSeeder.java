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
 * Development-only startup database initializer gated by {@code clinic.seed.enabled=true} in
 * {@code clinic.properties} (enabled in dev profile, disabled in prod). Idempotently ensures
 * medical specialties, demo Doctor/Reception staff accounts with BCrypt passwords, doctor
 * profiles, and starter next-day availability windows exist without seeding fake appointments or
 * static KPI fixtures.
 *
 * Lifecycle:
 *   {@code @Singleton} {@code @Startup} EJB executing {@link #seed()} in {@code @PostConstruct}
 *   under {@link TransactionAttributeType#REQUIRED} JTA transaction semantics.
 *
 * Collaborators:
 *   - Repositories: {@link SpecialtyRepository}, {@link DoctorRepository},
 *     {@link AvailabilitySlotRepository}, {@link UserRepository}
 *   - Services & Security: {@link ClinicConfig}, {@link PasswordHasher}
 *   - Models & Config: {@link Specialty}, {@link User}, {@link Doctor}, {@link AvailabilitySlot},
 *     {@link Role}, {@code clinic.properties}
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

    /**
     * Runs once at container startup inside a {@code REQUIRED} JTA transaction to seed starter
     * specialties, staff accounts, doctor profiles, and next-day availability slots when
     * {@code clinic.seed.enabled=true}. Does nothing in production profiles.
     */
    @PostConstruct
    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public void seed() {
        // Exit immediately when the active Maven profile disables development seeding
        if (!isSeedingEnabled()) {
            return;
        }

        // Ensure baseline medical specialties are present in the catalog
        Specialty cardiology = ensureSpecialty("Cardiology");
        Specialty pediatrics = ensureSpecialty("Pediatrics");
        Specialty dermatology = ensureSpecialty("Dermatology");

        // Ensure demo Doctor and Reception staff login accounts exist
        User ahmedUser = ensureStaffUser(
                "ahmed.benali@gmail.com", "Doctor@123", "Dr. Ahmed Ben Ali", Role.DOCTOR);
        User saraUser = ensureStaffUser(
                "sara.trabelsi@gmail.com", "Doctor@123", "Dr. Sara Trabelsi", Role.DOCTOR);
        User youssefUser = ensureStaffUser(
                "youssef.gharbi@gmail.com", "Doctor@123", "Dr. Youssef Gharbi", Role.DOCTOR);
        ensureStaffUser(
                "reception.staff@gmail.com", "Recept@123", "Reception Staff", Role.RECEPTION);

        // Ensure each demo doctor account has a configured specialty and consultation length
        Doctor ahmed = ensureDoctorProfile(ahmedUser, cardiology, 30);
        Doctor sara = ensureDoctorProfile(saraUser, pediatrics, 20);
        Doctor youssef = ensureDoctorProfile(youssefUser, dermatology, 30);

        // Seed starter next-day working periods idempotently for immediate testing
        LocalDate nextDay = clinicConfig.now().toLocalDate().plusDays(1);
        seedSlot(ahmed, nextDay, LocalTime.of(9, 0), LocalTime.of(12, 0));
        seedSlot(ahmed, nextDay, LocalTime.of(13, 0), LocalTime.of(16, 0));
        seedSlot(sara, nextDay, LocalTime.of(9, 0), LocalTime.of(12, 0));
        seedSlot(sara, nextDay, LocalTime.of(13, 0), LocalTime.of(16, 0));
        seedSlot(youssef, nextDay, LocalTime.of(9, 0), LocalTime.of(13, 0));
    }

    /**
     * Loads an existing specialty by name or persists it if missing.
     *
     * @param name medical specialty name
     * @return managed {@link Specialty}
     */
    private Specialty ensureSpecialty(String name) {
        // Check whether the specialty already exists from an earlier startup
        Specialty specialty = specialtyRepository.findByName(name);
        // Persist the specialty only on first startup
        if (specialty == null) {
            specialty = new Specialty(name);
            specialtyRepository.save(specialty);
        }
        return specialty;
    }

    /**
     * Reuses an existing seeded staff account (verifying its role matches) or creates a new active
     * account with a BCrypt-hashed password.
     *
     * @param email unique staff login email
     * @param plainPassword plaintext seed password to BCrypt-hash on creation
     * @param fullName staff display name
     * @param role expected {@link Role}
     * @return managed {@link User}
     */
    private User ensureStaffUser(String email, String plainPassword, String fullName, Role role) {
        // Look up staff user by normalized seed email
        User user = userRepository.findByEmail(email);
        // Reuse existing seed user while guarding against unexpected role drift
        if (user != null) {
            if (user.getRole() != role) {
                throw new IllegalStateException("Seed account has an unexpected role: " + email);
            }
            return user;
        }

        // Create and persist new active staff account with BCrypt-hashed password
        user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordHasher.hash(plainPassword));
        user.setFullName(fullName);
        user.setRole(role);
        user.setActive(true);
        userRepository.save(user);
        return user;
    }

    /**
     * Creates a {@link Doctor} profile for a demo doctor account when one does not yet exist.
     *
     * @param user owning staff {@link User}
     * @param specialty assigned {@link Specialty}
     * @param consultationMinutes consultation slot length in minutes
     * @return managed {@link Doctor}
     */
    private Doctor ensureDoctorProfile(User user, Specialty specialty, int consultationMinutes) {
        // Check for an existing doctor profile linked to this user
        Doctor doctor = doctorRepository.findByUserId(user.getId());
        // Persist a new doctor profile only when missing
        if (doctor == null) {
            doctor = new Doctor();
            doctor.setUser(user);
            doctor.setSpecialty(specialty);
            doctor.setConsultationMinutes(consultationMinutes);
            doctorRepository.save(doctor);
        }
        return doctor;
    }

    /**
     * Persists a starter availability window unless an identical interval already exists for the
     * doctor.
     *
     * @param doctor owning doctor profile
     * @param day target date
     * @param start window start time
     * @param end window end time
     */
    private void seedSlot(Doctor doctor, LocalDate day, LocalTime start, LocalTime end) {
        // Build exact start/end timestamps on the target date
        LocalDateTime startTime = day.atTime(start);
        LocalDateTime endTime = day.atTime(end);
        // Insert starter availability period only if the exact boundaries are not yet stored
        if (!availabilitySlotRepository.existsExactForDoctor(doctor.getId(), startTime, endTime)) {
            AvailabilitySlot slot = new AvailabilitySlot();
            slot.setDoctor(doctor);
            slot.setStartTime(startTime);
            slot.setEndTime(endTime);
            availabilitySlotRepository.save(slot);
        }
    }

    /**
     * Reads {@code clinic.seed.enabled} from the Maven-filtered {@code clinic.properties} classpath
     * resource so demo accounts are seeded only in development builds.
     *
     * @return {@code true} if development seeding is enabled
     */
    private boolean isSeedingEnabled() {
        // Load Maven-filtered configuration properties from classpath
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader()
                .getResourceAsStream("clinic.properties")) {
            // Fail startup cleanly if the required properties file is missing from deployment
            if (input == null) {
                throw new IllegalStateException("clinic.properties is missing");
            }
            properties.load(input);
        } catch (IOException exception) {
            // Translate I/O error into explicit startup failure
            throw new IllegalStateException("Could not read clinic.properties", exception);
        }
        // Parse boolean flag defaulting safely to false
        return Boolean.parseBoolean(properties.getProperty("clinic.seed.enabled", "false"));
    }
}
