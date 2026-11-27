package tn.clinic.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import tn.clinic.model.Specialty;

import java.util.List;

/**
 * ============================================================
 * MISSION DE LA CLASSE
 * ============================================================
 *
 * SpecialtyRepository est la couche d'accès aux données
 * de l'entité Specialty.
 *
 * C'est ici que l'EntityManager est utilisé.
 *
 * Le service ne manipule donc pas directement EntityManager.
 *
 * Architecture :
 *
 * Service
 *    |
 *    v
 * SpecialtyRepository
 *    |
 *    v
 * EntityManager
 *    |
 *    v
 * Database
 */
@ApplicationScoped
public class SpecialtyRepository {

    /**
     * EntityManager fourni par Jakarta Persistence.
     *
     * Il permet de :
     * - persister une entité ;
     * - rechercher une entité ;
     * - exécuter des requêtes JPQL.
     */
    @PersistenceContext(unitName = "clinicPU")
    private EntityManager entityManager;

    /**
     * Enregistre une nouvelle Specialty.
     *
     * @param specialty spécialité à enregistrer
     */
    public void save(Specialty specialty) {
        entityManager.persist(specialty);
    }

    /** Returns one specialty by ID for account creation, or null when absent. */
    public Specialty findById(Long specialtyId) {
        return specialtyId == null ? null : entityManager.find(Specialty.class, specialtyId);
    }

    /**
     * Recherche toutes les spécialités.
     *
     * @return liste des spécialités
     */
    public List<Specialty> findAll() {

        return entityManager
                .createQuery(
                        "SELECT s FROM Specialty s ORDER BY s.name",
                        Specialty.class
                )
                .getResultList();
    }

    /**
     * Recherche une spécialité par son nom.
     *
     * Le paramètre est nommé afin d'éviter
     * de concaténer directement une valeur dans le JPQL.
     *
     * @param name nom recherché
     * @return spécialité ou null
     */
    public Specialty findByName(String name) {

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

        return results.isEmpty()
                ? null
                : results.get(0);
    }
}
