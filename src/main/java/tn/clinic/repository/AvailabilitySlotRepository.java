package tn.clinic.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import tn.clinic.model.AvailabilitySlot;

import java.time.LocalDateTime;
import java.util.List;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Encapsulates all JPA/JPQL persistence operations for {@link AvailabilitySlot} records
 * representing a doctor's declared working periods. Business rules (overlap authorization,
 * same-day guards, and appointment conflict reconciliation) belong strictly to services.
 *
 * Lifecycle:
 *   {@code @ApplicationScoped} CDI bean participating in the caller's JTA transaction via
 *   {@code @PersistenceContext(unitName = "clinicPU")}.
 *
 * Collaborators:
 *   - Services: {@link tn.clinic.service.AvailabilityService}, {@link tn.clinic.service.SlotService},
 *     {@link tn.clinic.service.AppointmentService}, {@link tn.clinic.service.DataSeeder}
 *   - Models: {@link AvailabilitySlot}, {@link tn.clinic.model.Doctor}
 */
@ApplicationScoped
public class AvailabilitySlotRepository {

    /** Container-managed JPA EntityManager scoped to the caller's JTA transaction. */
    @PersistenceContext(unitName = "clinicPU")
    private EntityManager entityManager;

    /**
     * Persists a new availability period after the calling service validates role, range,
     * and non-overlapping boundaries.
     *
     * @param slot declared availability period to persist
     */
    public void save(AvailabilitySlot slot) {
        // Persist new availability slot into the current JPA context
        entityManager.persist(slot);
    }

    /**
     * Loads one declared availability period by primary key inside the caller's transaction.
     *
     * @param slotId primary key of the slot, or {@code null}
     * @return managed {@link AvailabilitySlot}, or {@code null} when missing
     */
    public AvailabilitySlot findById(Long slotId) {
        // Return null when ID is null; otherwise load managed slot entity by PK
        return slotId == null ? null : entityManager.find(AvailabilitySlot.class, slotId);
    }

    /**
     * Removes a managed availability period after the calling service verifies ownership and
     * reconciles affected future appointments.
     *
     * @param slot managed {@link AvailabilitySlot} entity to remove
     */
    public void delete(AvailabilitySlot slot) {
        // Remove managed availability period from the database
        entityManager.remove(slot);
    }

    /**
     * Returns availability periods for a doctor overlapping the half-open interval
     * {@code [intervalStart, intervalEnd)}, ordered chronologically.
     *
     * @param doctorId doctor primary key
     * @param intervalStart inclusive interval start
     * @param intervalEnd exclusive interval end
     * @return overlapping {@link AvailabilitySlot} list ordered by start time
     */
    public List<AvailabilitySlot> findByDoctorAndInterval(
            Long doctorId,
            LocalDateTime intervalStart,
            LocalDateTime intervalEnd) {
        // Query declared periods overlapping [intervalStart, intervalEnd) via half-open boundary checks
        return entityManager.createQuery(
                        """
                        SELECT s FROM AvailabilitySlot s
                        WHERE s.doctor.id = :doctorId
                        AND s.startTime < :intervalEnd
                        AND s.endTime > :intervalStart
                        ORDER BY s.startTime
                        """,
                        AvailabilitySlot.class
                )
                .setParameter("doctorId", doctorId)
                .setParameter("intervalStart", intervalStart)
                .setParameter("intervalEnd", intervalEnd)
                .getResultList();
    }

    /**
     * Checks whether a single declared availability period completely contains the requested
     * appointment interval {@code [requestedStart, requestedEnd]}.
     *
     * @param doctorId doctor primary key
     * @param requestedStart appointment interval start
     * @param requestedEnd appointment interval end
     * @return {@code true} if at least one declared slot fully covers the interval
     */
    public boolean existsCoveringInterval(
            Long doctorId,
            LocalDateTime requestedStart,
            LocalDateTime requestedEnd) {
        // Count declared periods whose [startTime, endTime] fully encloses [requestedStart, requestedEnd]
        Long count = entityManager.createQuery(
                        """
                        SELECT COUNT(s) FROM AvailabilitySlot s
                        WHERE s.doctor.id = :doctorId
                        AND s.startTime <= :requestedStart
                        AND s.endTime >= :requestedEnd
                        """,
                        Long.class
                )
                .setParameter("doctorId", doctorId)
                .setParameter("requestedStart", requestedStart)
                .setParameter("requestedEnd", requestedEnd)
                .getSingleResult();
        // Indicate coverage when one or more enclosing slots exist
        return count > 0;
    }

    /**
     * Checks whether an exact availability range already exists for a doctor, used by
     * {@link tn.clinic.service.DataSeeder} to keep startup seeding idempotent.
     *
     * @param doctorId doctor primary key
     * @param startTime exact slot start timestamp
     * @param endTime exact slot end timestamp
     * @return {@code true} if an identical slot already exists
     */
    public boolean existsExactForDoctor(
            Long doctorId,
            LocalDateTime startTime,
            LocalDateTime endTime) {
        // Count slots matching the exact doctor and timestamp boundaries
        Long count = entityManager.createQuery(
                        """
                        SELECT COUNT(s) FROM AvailabilitySlot s
                        WHERE s.doctor.id = :doctorId
                        AND s.startTime = :startTime
                        AND s.endTime = :endTime
                        """,
                        Long.class
                )
                .setParameter("doctorId", doctorId)
                .setParameter("startTime", startTime)
                .setParameter("endTime", endTime)
                .getSingleResult();
        // Return true when a duplicate starter slot is already stored
        return count > 0;
    }

    /**
     * Counts declared availability periods ending strictly in the future for one doctor.
     *
     * @param doctorId doctor primary key
     * @param now clinic-local reference timestamp
     * @return count of active or upcoming availability periods
     */
    public long countActiveFrom(Long doctorId, LocalDateTime now) {
        // Count availability windows whose end time has not yet passed
        return entityManager.createQuery(
                        """
                        SELECT COUNT(s) FROM AvailabilitySlot s
                        WHERE s.doctor.id = :doctorId
                        AND s.endTime > :now
                        """,
                        Long.class
                )
                .setParameter("doctorId", doctorId)
                .setParameter("now", now)
                .getSingleResult();
    }

    /**
     * Lists declared availability periods ending in the future for one doctor, ordered chronologically.
     *
     * @param doctorId doctor primary key
     * @param now clinic-local reference timestamp
     * @return chronological list of active or upcoming {@link AvailabilitySlot} rows
     */
    public List<AvailabilitySlot> findUpcomingByDoctor(Long doctorId, LocalDateTime now) {
        // Query upcoming availability periods sorted chronologically by start time
        return entityManager.createQuery(
                        """
                        SELECT s FROM AvailabilitySlot s
                        WHERE s.doctor.id = :doctorId
                        AND s.endTime > :now
                        ORDER BY s.startTime
                        """,
                        AvailabilitySlot.class
                )
                .setParameter("doctorId", doctorId)
                .setParameter("now", now)
                .getResultList();
    }
}
