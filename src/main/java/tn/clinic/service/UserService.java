package tn.clinic.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import tn.clinic.domain.StaffUserSummary;
import tn.clinic.model.Doctor;
import tn.clinic.model.Role;
import tn.clinic.model.Specialty;
import tn.clinic.model.User;
import tn.clinic.repository.DoctorRepository;
import tn.clinic.repository.SpecialtyRepository;
import tn.clinic.repository.UserRepository;
import tn.clinic.security.Actor;
import tn.clinic.security.PasswordHasher;
import tn.clinic.service.exception.ForbiddenOperationException;
import tn.clinic.service.exception.ResourceNotFoundException;
import tn.clinic.service.exception.UserConflictException;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Reception-only staff account management service.
 * Creates separate Doctor (User + Doctor profile) and Receptionist (User) accounts,
 * updates staff metadata, validates active sessions, enforces safety invariants (blocks
 * self-deactivation and disabling the last active Receptionist), and triggers
 * AvailabilityService conflict reconciliation whenever a doctor account is toggled.
 *
 * Flow:
 *   SecurityFilter / UserAdminServlet -> UserService (@Transactional)
 *                                         -> UserRepository / DoctorRepository / SpecialtyRepository -> DB
 */
@ApplicationScoped
public class UserService {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    @Inject
    private UserRepository userRepository;

    @Inject
    private DoctorRepository doctorRepository;

    @Inject
    private SpecialtyRepository specialtyRepository;

    @Inject
    private PasswordHasher passwordHasher;

    @Inject
    private AuthorizationService authorizationService;

    @Inject
    private AvailabilityService availabilityService;

    @Inject
    private ClinicConfig clinicConfig;

    /** Lists staff accounts without returning password hashes to the web layer. */
    @Transactional
    public List<StaffUserSummary> listStaff(Actor actor) {
        authorizationService.requireRole(actor, Role.RECEPTION);
        return userRepository.findAll().stream().map(this::toSummary).toList();
    }

    /** Loads specialty choices for a receptionist account form after checking the caller's role. */
    @Transactional
    public List<Specialty> listSpecialties(Actor actor) {
        authorizationService.requireRole(actor, Role.RECEPTION);
        return specialtyRepository.findAll();
    }

    /** Checks that an identity stored in a session still belongs to an active account. */
    @Transactional
    public boolean isActiveActor(Actor actor) {
        if (actor == null) {
            return false;
        }
        User user = userRepository.findById(actor.userId());
        return user != null && user.isActive() && user.getRole() == actor.role();
    }

    /** Creates a doctor login and its profile as one transaction. */
    @Transactional
    public Long createDoctor(Actor actor, String email, String password, String fullName,
                             Long specialtyId, int consultationMinutes) {
        authorizationService.requireRole(actor, Role.RECEPTION);
        String normalizedEmail = validateNewAccount(email, password, fullName);
        if (consultationMinutes < 5 || consultationMinutes > 240) {
            throw new IllegalArgumentException("Consultation length must be between 5 and 240 minutes.");
        }
        User user = newStaffUser(normalizedEmail, password, fullName, Role.DOCTOR);
        Specialty specialty = specialtyRepository.findById(specialtyId);
        if (specialty == null) {
            throw new ResourceNotFoundException("Specialty");
        }
        userRepository.save(user);
        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setSpecialty(specialty);
        doctor.setConsultationMinutes(consultationMinutes);
        doctorRepository.save(doctor);
        return doctor.getId();
    }

    /** Creates an active reception account after checking the caller is reception. */
    @Transactional
    public Long createReceptionist(Actor actor, String email, String password, String fullName) {
        authorizationService.requireRole(actor, Role.RECEPTION);
        String normalizedEmail = validateNewAccount(email, password, fullName);
        User user = newStaffUser(normalizedEmail, password, fullName, Role.RECEPTION);
        userRepository.save(user);
        return user.getId();
    }

    /** Activates or deactivates a staff account and refreshes follow-up flags for a doctor's bookings. */
    @Transactional
    public void setActive(Actor actor, Long targetUserId, boolean active) {
        authorizationService.requireRole(actor, Role.RECEPTION);
        if (targetUserId != null && targetUserId.equals(actor.userId()) && !active) {
            throw new ForbiddenOperationException();
        }
        User user = userRepository.findById(targetUserId);
        if (user == null) {
            throw new ResourceNotFoundException("Staff account");
        }
        Doctor doctor = user.getRole() == Role.DOCTOR
                ? doctorRepository.findByUserId(user.getId())
                : null;
        if (doctor != null) {
            // Use the same doctor lock as booking, so deactivation cannot race a new booking.
            doctor = doctorRepository.findByIdForUpdate(
                    doctor.getId(), clinicConfig.doctorLockTimeoutMillis());
        }
        if (user.getRole() == Role.RECEPTION && user.isActive() && !active) {
            List<User> activeReceptionists = userRepository.findActiveReceptionistsForUpdate();
            boolean targetIsStillActive = activeReceptionists.stream()
                    .anyMatch(candidate -> candidate.getId().equals(targetUserId));
            if (targetIsStillActive && activeReceptionists.size() == 1) {
                throw new UserConflictException("At least one active reception account must remain.");
            }
        }
        user.setActive(active);
        if (doctor != null) {
            availabilityService.refreshFutureFlagsForDoctor(doctor.getId());
        }
    }

    /** Updates editable staff profile details (name and, for doctors, specialty/duration) as reception. */
    @Transactional
    public void updateStaff(
            Actor actor,
            Long targetUserId,
            String fullName,
            Long specialtyId,
            Integer consultationMinutes) {
        authorizationService.requireRole(actor, Role.RECEPTION);
        if (targetUserId == null) {
            throw new ResourceNotFoundException("Staff account");
        }
        if (fullName == null || fullName.isBlank() || fullName.trim().length() > 120) {
            throw new IllegalArgumentException("Enter a name of at most 120 characters.");
        }
        User user = userRepository.findById(targetUserId);
        if (user == null) {
            throw new ResourceNotFoundException("Staff account");
        }
        if (user.getRole() == Role.DOCTOR) {
            if (consultationMinutes == null || consultationMinutes < 5 || consultationMinutes > 240) {
                throw new IllegalArgumentException("Consultation length must be between 5 and 240 minutes.");
            }
            Specialty specialty = specialtyRepository.findById(specialtyId);
            if (specialty == null) {
                throw new ResourceNotFoundException("Specialty");
            }
            Doctor doctor = doctorRepository.findByUserId(user.getId());
            if (doctor == null) {
                throw new ResourceNotFoundException("Doctor profile");
            }
            doctor = doctorRepository.findByIdForUpdate(doctor.getId(), clinicConfig.doctorLockTimeoutMillis());
            user.setFullName(fullName.trim());
            doctor.setSpecialty(specialty);
            doctor.setConsultationMinutes(consultationMinutes);
        } else {
            user.setFullName(fullName.trim());
        }
    }

    /** Validates required account fields and prevents duplicate email addresses. */
    private String validateNewAccount(String email, String password, String fullName) {
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(normalizedEmail).matches() || normalizedEmail.length() > 254) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        if (password == null || password.length() < 10 || password.length() > 72) {
            throw new IllegalArgumentException("Password must contain 10 to 72 characters.");
        }
        if (fullName == null || fullName.isBlank() || fullName.trim().length() > 120) {
            throw new IllegalArgumentException("Enter a name of at most 120 characters.");
        }
        if (userRepository.findByEmail(normalizedEmail) != null) {
            throw new UserConflictException("An account with this email already exists.");
        }
        return normalizedEmail;
    }

    /** Creates a staff entity with a BCrypt hash and the supplied role. */
    private User newStaffUser(String email, String password, String fullName, Role role) {
        User user = new User();
        user.setEmail(email.trim().toLowerCase(Locale.ROOT));
        user.setPasswordHash(passwordHasher.hash(password));
        user.setFullName(fullName.trim());
        user.setRole(role);
        user.setActive(true);
        return user;
    }

    /** Maps a staff account to a view record that cannot expose its password hash. */
    private StaffUserSummary toSummary(User user) {
        Doctor doctor = user.getRole() == Role.DOCTOR ? doctorRepository.findByUserId(user.getId()) : null;
        return new StaffUserSummary(
                user.getId(), user.getEmail(), user.getFullName(), user.getRole(), user.isActive(),
                doctor == null ? null : doctor.getId(),
                doctor == null ? null : doctor.getSpecialty().getName());
    }
}
