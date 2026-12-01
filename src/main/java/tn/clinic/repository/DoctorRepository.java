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
 * DoctorRepository est le seul composant responsable
 * de l'accès SQL/JPA aux Doctor.
 *
 * Le service appelle ce repository.
 */
@ApplicationScoped
public class DoctorRepository {

    /**
     * EntityManager géré par Jakarta EE.
     */
    @PersistenceContext(unitName = "clinicPU")
    private EntityManager entityManager;

    /**
     * Enregistre un médecin.
     *
     * @param doctor médecin à enregistrer
     */
    public void save(Doctor doctor) {
        entityManager.persist(doctor);
    }

    /** Returns a managed doctor profile by its database identifier, or null when absent. */
    public Doctor findById(Long doctorId) {
        return doctorId == null ? null : entityManager.find(Doctor.class, doctorId);
    }

    /** Finds a doctor profile by its unique staff account. */
    public Doctor findByUserId(Long userId) {
        List<Doctor> results = entityManager
                .createQuery(
                        "SELECT d FROM Doctor d WHERE d.user.id = :userId",
                        Doctor.class
                )
                .setParameter("userId", userId)
                .setMaxResults(1)
                .getResultList();
        return results.isEmpty() ? null : results.get(0);
    }

    /** Finds a doctor profile with user and specialty loaded for private profile rendering. */
    public Doctor findByUserIdWithDetails(Long userId) {
        if (userId == null) {
            return null;
        }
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
        return results.isEmpty() ? null : results.get(0);
    }

    /** Counts doctors whose linked staff accounts are active. */
    public long countActiveDoctors() {
        return entityManager
                .createQuery("SELECT COUNT(d) FROM Doctor d WHERE d.user.active = true", Long.class)
                .getSingleResult();
    }

    /**
     * Loads and pessimistically locks a doctor row for a later booking transaction.
     * The caller must already be in a transaction; the lock lasts until it ends.
     *
     * @param doctorId database identifier of the doctor
     * @param timeoutMillis provider/database lock wait timeout in milliseconds
     * @return managed doctor, or null if no row exists
     */
    public Doctor findByIdForUpdate(Long doctorId, int timeoutMillis) {
        if (timeoutMillis < 0) {
            throw new IllegalArgumentException("timeoutMillis cannot be negative");
        }
        return entityManager.find(
                Doctor.class,
                doctorId,
                LockModeType.PESSIMISTIC_WRITE,
                Map.of("jakarta.persistence.lock.timeout", timeoutMillis)
        );
    }

    /** Refreshes the linked account after locking a doctor when its active state controls an operation. */
    public void refreshLinkedUser(Doctor doctor) {
        if (doctor != null && doctor.getUser() != null) {
            entityManager.refresh(doctor.getUser());
        }
    }

    /**
     * Retourne tous les médecins.
     *
     * Les médecins sont triés par nom complet.
     *
     * @return liste des médecins
     */
    public List<Doctor> findAll() {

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

    /** Returns only active doctors for public browsing, with display associations loaded. */
    public List<Doctor> findAllActive() {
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

    /** Returns active doctors in one specialty with the public display associations loaded. */
    public List<Doctor> findAllActiveBySpecialtyId(Long specialtyId) {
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
