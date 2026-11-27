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
 * UserRepository gère uniquement l'accès aux User.
 *
 * Le login passe par :
 *
 * LoginServlet
 *      |
 *      v
 * AuthService
 *      |
 *      v
 * UserRepository
 *      |
 *      v
 * EntityManager
 *      |
 *      v
 * users
 */
@ApplicationScoped
public class UserRepository {

    /**
     * EntityManager fourni par Jakarta EE.
     */
    @PersistenceContext(unitName = "clinicPU")
    private EntityManager entityManager;

    /**
     * Enregistre un nouvel utilisateur.
     *
     * @param user utilisateur à enregistrer
     */
    public void save(User user) {
        entityManager.persist(user);
    }

    /** Returns a managed staff account by ID, or null when it does not exist. */
    public User findById(Long userId) {
        return userId == null ? null : entityManager.find(User.class, userId);
    }

    /** Returns staff accounts in display order for the reception account-management page. */
    public List<User> findAll() {
        return entityManager.createQuery(
                        "SELECT u FROM User u ORDER BY u.role, u.fullName",
                        User.class
                )
                .getResultList();
    }

    /** Locks active reception accounts in stable ID order while enforcing the last-account rule. */
    public List<User> findActiveReceptionistsForUpdate() {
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
     * Finds a staff account by its unique email address.
     *
     * @param email sign-in address
     * @return User trouvé ou null
     */
    public User findByEmail(String email) {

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

        return results.isEmpty()
                ? null
                : results.get(0);
    }
}
