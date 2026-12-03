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
import tn.clinic.security.InputValidation;
import tn.clinic.security.PasswordHasher;
import tn.clinic.service.exception.ForbiddenOperationException;
import tn.clinic.service.exception.ResourceNotFoundException;
import tn.clinic.service.exception.UserConflictException;

import java.util.List;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Reception-only staff account administration and live session validation service. Creates
 * Doctor ({@link User} + {@link Doctor} profile) and Reception ({@link User}) accounts with
 * BCrypt passwords, updates staff metadata, validates active session actors, enforces safety
 * invariants (blocking self-deactivation and deactivation of the last active receptionist under
 * {@code PESSIMISTIC_WRITE} locks), and triggers {@link AvailabilityService} future-appointment
 * reconciliation whenever a doctor account is activated or deactivated.
 *
 * Lifecycle:
 *   {@code @ApplicationScoped} CDI bean whose public methods run inside {@code @Transactional}
 *   JTA boundaries with automatic rollback on {@link tn.clinic.service.exception.BusinessException}
 *   ({@code @ApplicationException(rollback = true)}) and {@link RuntimeException}.
 *
 * Collaborators:
 *   - Repositories: {@link UserRepository} ({@code PESSIMISTIC_WRITE} on active receptionists),
 *     {@link DoctorRepository} ({@code PESSIMISTIC_WRITE} on doctor row), {@link SpecialtyRepository}
 *   - Services & Security: {@link AuthorizationService}, {@link AvailabilityService},
 *     {@link ClinicConfig}, {@link Actor}, {@link InputValidation}, {@link PasswordHasher}
 *   - Models, Domain & Exceptions: {@link User}, {@link Doctor}, {@link Specialty}, {@link Role},
 *     {@link StaffUserSummary}, {@link ForbiddenOperationException},
 *     {@link ResourceNotFoundException}, {@link UserConflictException}
 *   - Callers (Filters & Servlets): {@link tn.clinic.web.filter.SecurityFilter},
 *     {@link tn.clinic.web.filter.RestSecurityFilter}, {@link tn.clinic.web.servlet.LoginServlet},
 *     {@link tn.clinic.web.servlet.ReceptionHomeServlet},
 *     {@link tn.clinic.web.servlet.UserAdminServlet}
 */
@ApplicationScoped
public class UserService {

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

    /**
     * Lists all staff accounts ordered by role and full name inside a {@code @Transactional}
     * boundary, projecting onto {@link StaffUserSummary} without exposing {@code passwordHash}.
     *
     * @param actor authenticated staff actor (must hold {@link Role#RECEPTION})
     * @return list of staff summaries
     */
    @Transactional
    public List<StaffUserSummary> listStaff(Actor actor) {
        // Restrict staff account directory listing strictly to Reception
        authorizationService.requireRole(actor, Role.RECEPTION);
        // Load all staff accounts and project onto password-free DTOs
        return userRepository.findAll().stream().map(this::toSummary).toList();
    }

    /**
     * Loads all medical specialties inside a {@code @Transactional} boundary for Reception staff
     * account creation/editing forms.
     *
     * @param actor authenticated staff actor (must hold {@link Role#RECEPTION})
     * @return sorted list of {@link Specialty} entities
     */
    @Transactional
    public List<Specialty> listSpecialties(Actor actor) {
        // Restrict administrative specialty catalog query to Reception
        authorizationService.requireRole(actor, Role.RECEPTION);
        return specialtyRepository.findAll();
    }

    /**
     * Verifies inside a {@code @Transactional} lookup that an {@link Actor} cached in an HTTP
     * session still maps to an existing, active {@link User} with an unchanged {@link Role}.
     *
     * @param actor session-stored {@link Actor}, or {@code null}
     * @return {@code true} when the account remains active with matching role
     */
    @Transactional
    public boolean isActiveActor(Actor actor) {
        // Reject null session principals immediately
        if (actor == null) {
            return false;
        }
        // Reload account state from DB so deactivated or role-changed users lose access immediately
        User user = userRepository.findById(actor.userId());
        return user != null && user.isActive() && user.getRole() == actor.role();
    }

    /**
     * Atomically creates an active {@link Role#DOCTOR} staff account and its linked {@link Doctor}
     * profile inside a single {@code @Transactional} unit of work (rolling back on validation,
     * duplicate email, or missing specialty failures).
     *
     * @param actor authenticated Reception actor
     * @param email unique Gmail staff email
     * @param password plaintext password meeting policy rules
     * @param fullName staff display name (max 120 chars)
     * @param specialtyId primary key of the assigned {@link Specialty}
     * @param consultationMinutes slot length in minutes (5..240)
     * @return primary key of the newly created {@link Doctor} profile
     */
    @Transactional
    public Long createDoctor(Actor actor, String email, String password, String fullName,
                             Long specialtyId, int consultationMinutes) {
        // Require Reception privileges to provision staff accounts
        authorizationService.requireRole(actor, Role.RECEPTION);
        // Validate email format/uniqueness, password complexity, and display name
        String normalizedEmail = validateNewAccount(email, password, fullName);
        // Enforce clinic bounds on doctor consultation slot duration
        if (consultationMinutes < 5 || consultationMinutes > 240) {
            throw new IllegalArgumentException("Consultation length must be between 5 and 240 minutes.");
        }
        // Build active DOCTOR user entity with BCrypt password hash
        User user = newStaffUser(normalizedEmail, password, fullName, Role.DOCTOR);
        // Verify selected medical specialty exists before persisting user/doctor rows
        Specialty specialty = specialtyRepository.findById(specialtyId);
        if (specialty == null) {
            throw new ResourceNotFoundException("Specialty");
        }
        // Persist staff account first, then linked Doctor profile in the same transaction
        userRepository.save(user);
        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setSpecialty(specialty);
        doctor.setConsultationMinutes(consultationMinutes);
        doctorRepository.save(doctor);
        return doctor.getId();
    }

    /**
     * Creates an active {@link Role#RECEPTION} staff account inside a {@code @Transactional}
     * boundary after verifying Reception privileges and account validation rules.
     *
     * @param actor authenticated Reception actor
     * @param email unique Gmail staff email
     * @param password plaintext password meeting policy rules
     * @param fullName staff display name (max 120 chars)
     * @return primary key of the created {@link User}
     */
    @Transactional
    public Long createReceptionist(Actor actor, String email, String password, String fullName) {
        // Require Reception privileges to create another Reception account
        authorizationService.requireRole(actor, Role.RECEPTION);
        // Validate email uniqueness, password strength, and display name
        String normalizedEmail = validateNewAccount(email, password, fullName);
        // Build and persist active RECEPTION user entity with BCrypt hash
        User user = newStaffUser(normalizedEmail, password, fullName, Role.RECEPTION);
        userRepository.save(user);
        return user.getId();
    }

    /**
     * Activates or deactivates a staff account inside a {@code @Transactional} boundary:
     *   - Rejects self-deactivation by the signed-in receptionist ({@link ForbiddenOperationException}).
     *   - Acquires {@code PESSIMISTIC_WRITE} lock on the {@link Doctor} row (when target is a doctor)
     *     so deactivation cannot race concurrent public/reception bookings, and triggers
     *     {@link AvailabilityService#refreshFutureFlagsForDoctor(Long)} to mark/heal future visits.
     *   - Acquires {@code PESSIMISTIC_WRITE} locks on all active receptionists in deterministic ID
     *     order when deactivating a receptionist to guarantee at least one active receptionist remains.
     *
     * @param actor authenticated Reception actor
     * @param targetUserId primary key of the staff user to toggle
     * @param active target activation state ({@code true} to activate, {@code false} to deactivate)
     */
    @Transactional
    public void setActive(Actor actor, Long targetUserId, boolean active) {
        // Restrict account activation toggling to Reception staff
        authorizationService.requireRole(actor, Role.RECEPTION);
        // Block Reception staff from deactivating their own active session account
        if (targetUserId != null && targetUserId.equals(actor.userId()) && !active) {
            throw new ForbiddenOperationException();
        }
        // Load target staff user and reject missing IDs
        User user = userRepository.findById(targetUserId);
        if (user == null) {
            throw new ResourceNotFoundException("Staff account");
        }
        // Resolve linked doctor profile when toggling a DOCTOR account
        Doctor doctor = user.getRole() == Role.DOCTOR
                ? doctorRepository.findByUserId(user.getId())
                : null;
        if (doctor != null) {
            // Acquire the same doctor-level PESSIMISTIC_WRITE lock used by booking to prevent races
            doctor = doctorRepository.findByIdForUpdate(
                    doctor.getId(), clinicConfig.doctorLockTimeoutMillis());
        }
        // Lock active receptionists in stable ID order before deactivating a receptionist
        if (user.getRole() == Role.RECEPTION && user.isActive() && !active) {
            List<User> activeReceptionists = userRepository.findActiveReceptionistsForUpdate();
            boolean targetIsStillActive = activeReceptionists.stream()
                    .anyMatch(candidate -> candidate.getId().equals(targetUserId));
            // Enforce clinic invariant that at least one active Reception account must remain
            if (targetIsStillActive && activeReceptionists.size() == 1) {
                throw new UserConflictException("At least one active reception account must remain.");
            }
        }
        // Apply activation state change
        user.setActive(active);
        // Reconcile future doctor appointments (BOOKED <-> RECEPTION_ACTION_REQUIRED) after toggle
        if (doctor != null) {
            availabilityService.refreshFutureFlagsForDoctor(doctor.getId());
        }
    }

    /**
     * Updates editable staff profile metadata inside a {@code @Transactional} boundary: full name
     * for all roles, plus specialty and consultation duration under {@code PESSIMISTIC_WRITE}
     * doctor row lock for {@link Role#DOCTOR} accounts.
     *
     * @param actor authenticated Reception actor
     * @param targetUserId primary key of the target staff account
     * @param fullName updated display name (1..120 non-blank characters)
     * @param specialtyId updated specialty ID (required when target is a doctor)
     * @param consultationMinutes updated slot duration in minutes (5..240 when target is a doctor)
     */
    @Transactional
    public void updateStaff(
            Actor actor,
            Long targetUserId,
            String fullName,
            Long specialtyId,
            Integer consultationMinutes) {
        // Restrict staff profile editing to Reception
        authorizationService.requireRole(actor, Role.RECEPTION);
        // Require a valid target user ID
        if (targetUserId == null) {
            throw new ResourceNotFoundException("Staff account");
        }
        // Validate updated display name length and non-blank content
        if (fullName == null || fullName.isBlank() || fullName.trim().length() > 120) {
            throw new IllegalArgumentException("Enter a name of at most 120 characters.");
        }
        // Load target staff account
        User user = userRepository.findById(targetUserId);
        if (user == null) {
            throw new ResourceNotFoundException("Staff account");
        }
        // Update clinical profile fields under doctor PESSIMISTIC_WRITE lock for doctors
        if (user.getRole() == Role.DOCTOR) {
            // Validate consultation duration bounds for doctor accounts
            if (consultationMinutes == null || consultationMinutes < 5 || consultationMinutes > 240) {
                throw new IllegalArgumentException("Consultation length must be between 5 and 240 minutes.");
            }
            // Verify requested medical specialty exists
            Specialty specialty = specialtyRepository.findById(specialtyId);
            if (specialty == null) {
                throw new ResourceNotFoundException("Specialty");
            }
            // Load doctor profile and acquire PESSIMISTIC_WRITE lock to serialize against booking/slots
            Doctor doctor = doctorRepository.findByUserId(user.getId());
            if (doctor == null) {
                throw new ResourceNotFoundException("Doctor profile");
            }
            doctor = doctorRepository.findByIdForUpdate(doctor.getId(), clinicConfig.doctorLockTimeoutMillis());
            user.setFullName(fullName.trim());
            doctor.setSpecialty(specialty);
            doctor.setConsultationMinutes(consultationMinutes);
        } else {
            // Update display name only for non-doctor (Reception) staff accounts
            user.setFullName(fullName.trim());
        }
    }

    /**
     * Validates normalized Gmail address, password strength, display name, and uniqueness for
     * newly created staff accounts.
     *
     * @param email raw email address input
     * @param password plaintext password input
     * @param fullName staff display name input
     * @return normalized lowercase email address ready for persistence
     */
    private String validateNewAccount(String email, String password, String fullName) {
        // Normalize email before format and uniqueness checks
        String normalizedEmail = InputValidation.normalizeEmail(email);
        if (normalizedEmail.isEmpty()) {
            throw new IllegalArgumentException("Email is required.");
        }
        // Enforce clinic Gmail address rule
        if (!InputValidation.isValidGmail(normalizedEmail)) {
            throw new IllegalArgumentException(InputValidation.GMAIL_MESSAGE);
        }
        // Enforce staff password complexity policy
        if (!InputValidation.isValidPassword(password)) {
            throw new IllegalArgumentException(InputValidation.PASSWORD_MESSAGE);
        }
        // Enforce non-blank display name within column bounds
        if (fullName == null || fullName.isBlank() || fullName.trim().length() > 120) {
            throw new IllegalArgumentException("Enter a name of at most 120 characters.");
        }
        // Reject duplicate staff email addresses with conflict exception
        if (userRepository.findByEmail(normalizedEmail) != null) {
            throw new UserConflictException("An account with this email already exists.");
        }
        return normalizedEmail;
    }

    /** Builds a new active {@link User} entity with a BCrypt-hashed password and assigned {@link Role}. */
    private User newStaffUser(String email, String password, String fullName, Role role) {
        // Populate normalized staff attributes and hash password via BCrypt
        User user = new User();
        user.setEmail(InputValidation.normalizeEmail(email));
        user.setPasswordHash(passwordHasher.hash(password));
        user.setFullName(fullName.trim());
        user.setRole(role);
        user.setActive(true);
        return user;
    }

    /** Projects a {@link User} onto a password-hash-free {@link StaffUserSummary} view record. */
    private StaffUserSummary toSummary(User user) {
        // Resolve linked doctor metadata only when the staff account is a Doctor
        Doctor doctor = user.getRole() == Role.DOCTOR ? doctorRepository.findByUserId(user.getId()) : null;
        return new StaffUserSummary(
                user.getId(), user.getEmail(), user.getFullName(), user.getRole(), user.isActive(),
                doctor == null ? null : doctor.getId(),
                doctor == null ? null : doctor.getSpecialty().getName());
    }
}
