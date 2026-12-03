package tn.clinic.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import tn.clinic.model.Specialty;

import java.util.List;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Encapsulates all JPA/JPQL persistence operations for {@link Specialty} catalog entities.
 * Services delegate all database reads and writes here rather than manipulating
 * {@link EntityManager} directly.
 *
 * Lifecycle:
 *   {@code @ApplicationScoped} CDI bean participating in the caller's JTA transaction via
 *   {@code @PersistenceContext(unitName = "clinicPU")}.
 *
 * Collaborators:
 *   - Services: {@link tn.clinic.service.UserService}, {@link tn.clinic.service.DataSeeder}
 *   - Models: {@link Specialty}
 */
@ApplicationScoped
public class SpecialtyRepository {

    /** Container-managed JPA EntityManager scoped to the caller's JTA transaction. */
    @PersistenceContext(unitName = "clinicPU")
    private EntityManager entityManager;

    /**
     * Persists a new {@link Specialty} entity inside the caller's active transaction.
     *
     * @param specialty specialty entity to persist
     */
    public void save(Specialty specialty) {
        // Persist new medical specialty into the current persistence context
        entityManager.persist(specialty);
    }

    /**
     * Loads a managed {@link Specialty} by its primary key for staff account provisioning,
     * returning {@code null} when absent or when {@code specialtyId} is {@code null}.
     *
     * @param specialtyId primary key of the specialty, or {@code null}
     * @return managed {@link Specialty}, or {@code null}
     */
    public Specialty findById(Long specialtyId) {
        // Return null when ID is null; otherwise load specialty by primary key
        return specialtyId == null ? null : entityManager.find(Specialty.class, specialtyId);
    }

    /**
     * Lists all medical specialties sorted alphabetically by name.
     *
     * @return sorted list of all {@link Specialty} records
     */
    public List<Specialty> findAll() {
        // Query all medical specialties ordered alphabetically by name
        return entityManager
                .createQuery(
                        "SELECT s FROM Specialty s ORDER BY s.name",
                        Specialty.class
                )
                .getResultList();
    }

    /**
     * Finds a medical specialty by its exact unique name using a parameterized JPQL query.
     *
     * @param name exact specialty name
     * @return matching {@link Specialty}, or {@code null} if not found
     */
    public Specialty findByName(String name) {
        // Execute parameterized lookup bounded to one result by exact specialty name
        List<Specialty> results =
                entityManager
                        .createQuery(
                        """
                        SELECT s FROM Specialty s
                        WHERE s.name = :name
                        """,
                                Specialty.class
                        )
                        .setParameter("name", name)
                        .setMaxResults(1)
                        .getResultList();

        // Return the matched specialty or null if absent
        return results.isEmpty()
                ? null
                : results.get(0);
    }
}
