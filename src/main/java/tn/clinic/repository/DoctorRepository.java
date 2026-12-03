package tn.clinic.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import tn.clinic.model.Doctor;

import java.util.List;
import java.util.Map;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Encapsulates all JPA/JPQL persistence and row-level pessimistic locking operations for
 * {@link Doctor} profiles. Services never interact with {@link EntityManager} directly; they
 * obtain managed profiles and serialization locks exclusively through this repository.
 *
 * Lifecycle:
 *   {@code @ApplicationScoped} CDI bean participating in the caller's JTA transaction via
 *   {@code @PersistenceContext(unitName = "clinicPU")}.
 *
 * Collaborators:
 *   - Services: {@link tn.clinic.service.AppointmentService},
 *     {@link tn.clinic.service.AvailabilityService}, {@link tn.clinic.service.DoctorService},
 *     {@link tn.clinic.service.SlotService}, {@link tn.clinic.service.UserService},
 *     {@link tn.clinic.service.DataSeeder}
 *   - Models: {@link Doctor}, {@link tn.clinic.model.User}, {@link tn.clinic.model.Specialty}
 */
@ApplicationScoped
public class DoctorRepository {

    /** Container-managed JPA EntityManager scoped to the caller's JTA transaction. */
    @PersistenceContext(unitName = "clinicPU")
    private EntityManager entityManager;

    /**
     * Persists a new {@link Doctor} profile inside the caller's JTA transaction.
     *
     * @param doctor doctor profile entity to persist
     */
    public void save(Doctor doctor) {
        // Persist new doctor profile entity into the active persistence context
        entityManager.persist(doctor);
    }

    /**
     * Loads a managed doctor profile by its database identifier without acquiring a write lock.
     *
     * @param doctorId primary key of the doctor, or {@code null}
     * @return managed {@link Doctor}, or {@code null} when absent
     */
    public Doctor findById(Long doctorId) {
        // Guard against null PK and look up the managed Doctor entity
        return doctorId == null ? null : entityManager.find(Doctor.class, doctorId);
    }

    /**
     * Finds a doctor profile by its unique linked staff {@link tn.clinic.model.User} identifier.
     *
     * @param userId staff user primary key
     * @return matching {@link Doctor}, or {@code null} when none exists
     */
    public Doctor findByUserId(Long userId) {
        // Query doctor profile linked to the specified staff user account
        List<Doctor> results = entityManager
                .createQuery(
                        "SELECT d FROM Doctor d WHERE d.user.id = :userId",
                        Doctor.class
                )
                .setParameter("userId", userId)
                .setMaxResults(1)
                .getResultList();
        // Return the single matching doctor profile or null
        return results.isEmpty() ? null : results.get(0);
    }

    /**
     * Finds a doctor profile with linked {@code user} and {@code specialty} associations eagerly
     * fetched for private doctor dashboard and profile rendering.
     *
     * @param userId staff user primary key, or {@code null}
     * @return eagerly fetched {@link Doctor}, or {@code null} when absent
     */
    public Doctor findByUserIdWithDetails(Long userId) {
        // Short-circuit when no user ID is supplied
        if (userId == null) {
            return null;
        }
        // Eagerly fetch linked staff account and specialty alongside the doctor profile
        List<Doctor> results = entityManager
                .createQuery(
                        """
                        SELECT d FROM Doctor d
                        JOIN FETCH d.user
                        JOIN FETCH d.specialty
                        WHERE d.user.id = :userId
                        """,
                        Doctor.class
                )
                .setParameter("userId", userId)
                .setMaxResults(1)
                .getResultList();
        // Return the single hydrated doctor profile or null
        return results.isEmpty() ? null : results.get(0);
    }

    /**
     * Counts doctor profiles whose linked staff accounts are currently active.
     *
     * @return count of active doctors
     */
    public long countActiveDoctors() {
        // Count doctor rows joined to active staff user accounts
        return entityManager
                .createQuery("SELECT COUNT(d) FROM Doctor d WHERE d.user.active = true", Long.class)
                .getSingleResult();
    }

    /**
     * Loads and pessimistically locks a doctor row with {@link LockModeType#PESSIMISTIC_WRITE}
     * to serialize concurrent bookings, cancellations, reschedules, availability edits, and
     * account activation toggles. Must be invoked inside an active JTA transaction; the lock
     * persists until commit or rollback.
     *
     * @param doctorId database identifier of the doctor
     * @param timeoutMillis provider/database lock wait timeout in milliseconds
     * @return locked managed {@link Doctor}, or {@code null} if no row exists
     */
    public Doctor findByIdForUpdate(Long doctorId, int timeoutMillis) {
        // Reject negative lock timeout settings early before invoking JPA
        if (timeoutMillis < 0) {
            throw new IllegalArgumentException("timeoutMillis cannot be negative");
        }
        // Acquire PESSIMISTIC_WRITE row lock with the configured timeout hint
        return entityManager.find(
                Doctor.class,
                doctorId,
                LockModeType.PESSIMISTIC_WRITE,
                Map.of("jakarta.persistence.lock.timeout", timeoutMillis)
        );
    }

    /**
     * Refreshes the linked staff {@link tn.clinic.model.User} via {@link EntityManager#refresh}
     * after locking a doctor row so concurrent activation state changes are immediately visible.
     *
     * @param doctor locked doctor whose linked user state should be refreshed
     */
    public void refreshLinkedUser(Doctor doctor) {
        // Refresh the linked User entity only when both doctor and user references exist
        if (doctor != null && doctor.getUser() != null) {
            entityManager.refresh(doctor.getUser());
        }
    }

    /**
     * Returns all doctors (both active and inactive) with {@code user} and {@code specialty}
     * eagerly fetched, sorted alphabetically by full name for Reception administration views.
     *
     * @return full list of {@link Doctor} profiles
     */
    public List<Doctor> findAll() {
        // Load all doctors with user and specialty associations ordered by full name
        return entityManager
                .createQuery(
                        """
                        SELECT d FROM Doctor d
                        JOIN FETCH d.user
                        JOIN FETCH d.specialty
                        ORDER BY d.user.fullName
                        """,
                        Doctor.class
                )
                .getResultList();
    }

    /**
     * Returns only active doctors for public directory and booking views, with {@code user} and
     * {@code specialty} associations eagerly loaded.
     *
     * @return sorted list of active {@link Doctor} profiles
     */
    public List<Doctor> findAllActive() {
        // Load active doctors ordered alphabetically by full name
        return entityManager.createQuery(
                        """
                        SELECT d FROM Doctor d
                        JOIN FETCH d.user
                        JOIN FETCH d.specialty
                        WHERE d.user.active = true
                        ORDER BY d.user.fullName
                        """,
                        Doctor.class
                )
                .getResultList();
    }

    /**
     * Returns active doctors belonging to one medical specialty with {@code user} and
     * {@code specialty} associations eagerly loaded.
     *
     * @param specialtyId primary key of the requested specialty
     * @return sorted list of active {@link Doctor} profiles in that specialty
     */
    public List<Doctor> findAllActiveBySpecialtyId(Long specialtyId) {
        // Load active doctors matching the requested specialty ID sorted by name
        return entityManager.createQuery(
                        """
                        SELECT d FROM Doctor d
                        JOIN FETCH d.user
                        JOIN FETCH d.specialty
                        WHERE d.user.active = true
                        AND d.specialty.id = :specialtyId
                        ORDER BY d.user.fullName
                        """,
                        Doctor.class
                )
                .setParameter("specialtyId", specialtyId)
                .getResultList();
    }
}
