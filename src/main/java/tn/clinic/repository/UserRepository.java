package tn.clinic.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import tn.clinic.model.User;
import tn.clinic.model.Role;

import java.util.List;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Encapsulates all JPA/JPQL persistence and locking operations for staff {@link User} accounts.
 * Isolates {@link EntityManager} access from authentication, booking attribution, and user
 * administration services.
 *
 * Lifecycle:
 *   {@code @ApplicationScoped} CDI bean participating in the caller's JTA transaction via
 *   {@code @PersistenceContext(unitName = "clinicPU")}.
 *
 * Collaborators:
 *   - Services: {@link tn.clinic.service.AuthService}, {@link tn.clinic.service.UserService},
 *     {@link tn.clinic.service.AppointmentService}, {@link tn.clinic.service.DataSeeder}
 *   - Models: {@link User}, {@link Role}
 */
@ApplicationScoped
public class UserRepository {

    /** Container-managed JPA EntityManager scoped to the caller's JTA transaction. */
    @PersistenceContext(unitName = "clinicPU")
    private EntityManager entityManager;

    /**
     * Persists a new staff {@link User} entity within the caller's JTA transaction.
     *
     * @param user staff account entity to persist
     */
    public void save(User user) {
        // Persist new staff user account into the current persistence context
        entityManager.persist(user);
    }

    /**
     * Loads a managed staff account by primary key, returning {@code null} if {@code userId}
     * is {@code null} or missing.
     *
     * @param userId primary key of the staff account
     * @return managed {@link User}, or {@code null}
     */
    public User findById(Long userId) {
        // Guard against null PK and look up the managed User entity
        return userId == null ? null : entityManager.find(User.class, userId);
    }

    /**
     * Returns all staff accounts ordered by {@code role} and {@code fullName} for Reception
     * staff management pages.
     *
     * @return sorted list of all {@link User} entities
     */
    public List<User> findAll() {
        // Query all staff users grouped by role and sorted alphabetically by full name
        return entityManager.createQuery(
                        "SELECT u FROM User u ORDER BY u.role, u.fullName",
                        User.class
                )
                .getResultList();
    }

    /**
     * Loads and pessimistically locks ({@link LockModeType#PESSIMISTIC_WRITE}) all active
     * {@link Role#RECEPTION} accounts in ascending primary-key order so concurrent deactivation
     * requests cannot violate the invariant that at least one active receptionist must remain.
     *
     * @return locked list of active reception {@link User} rows ordered by ID
     */
    public List<User> findActiveReceptionistsForUpdate() {
        // Acquire PESSIMISTIC_WRITE locks in deterministic ID order on active reception rows
        return entityManager.createQuery(
                        """
                        SELECT u FROM User u
                        WHERE u.role = :role AND u.active = true
                        ORDER BY u.id
                        """,
                        User.class
                )
                .setParameter("role", Role.RECEPTION)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
    }

    /**
     * Finds a staff account by its unique normalized email address.
     *
     * @param email normalized sign-in email address
     * @return matching {@link User}, or {@code null} when absent
     */
    public User findByEmail(String email) {
        // Execute parameterized JPQL lookup bounded to one result by unique email
        List<User> results =
                entityManager
                        .createQuery(
                                """
                                SELECT u FROM User u
                                WHERE u.email = :email
                                """,
                                User.class
                        )
                        .setParameter("email", email)
                        .setMaxResults(1)
                        .getResultList();

        // Return the matched staff user or null when no account uses this email
        return results.isEmpty()
                ? null
                : results.get(0);
    }
}
