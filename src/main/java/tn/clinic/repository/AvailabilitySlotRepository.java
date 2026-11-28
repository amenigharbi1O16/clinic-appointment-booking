package tn.clinic.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import tn.clinic.model.AvailabilitySlot;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository encapsulating all JPA queries for a doctor's declared availability windows.
 *
 * <p><b>MISSION:</b> Isolate {@link EntityManager} operations for {@link AvailabilitySlot} reads,
 * half-open interval coverage checks, overlap detection, and deletions.<br>
 * <b>Flow:</b> Called exclusively by {@link tn.clinic.service.AvailabilityService},
 * {@link tn.clinic.service.SlotService}, and {@link tn.clinic.service.AppointmentService}.</p>
 */
@ApplicationScoped
public class AvailabilitySlotRepository {

    @PersistenceContext(unitName = "clinicPU")
    private EntityManager entityManager;

    /** Persists a new availability period after the service has checked role, range, and overlap. */
    public void save(AvailabilitySlot slot) {
        entityManager.persist(slot);
    }

    /** Loads one availability period by ID inside the caller's transaction. */
    public AvailabilitySlot findById(Long slotId) {
        return slotId == null ? null : entityManager.find(AvailabilitySlot.class, slotId);
    }

    /** Removes a managed period after the service has checked ownership and recalculated affected bookings. */
    public void delete(AvailabilitySlot slot) {
        entityManager.remove(slot);
    }

    /**
     * Returns slots for a doctor that overlap the requested time range.
     * Both comparisons use half-open interval boundary semantics.
     */
    public List<AvailabilitySlot> findByDoctorAndInterval(
            Long doctorId,
            LocalDateTime intervalStart,
            LocalDateTime intervalEnd) {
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

    /** Whether one slot fully contains the requested interval. */
    public boolean existsCoveringInterval(
            Long doctorId,
            LocalDateTime requestedStart,
            LocalDateTime requestedEnd) {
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
        return count > 0;
    }

    /** Exact range check used by the development seed to avoid duplicates. */
    public boolean existsExactForDoctor(
            Long doctorId,
            LocalDateTime startTime,
            LocalDateTime endTime) {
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
        return count > 0;
    }

    /** Counts declared availability periods that end in the future for one doctor. */
    public long countActiveFrom(Long doctorId, LocalDateTime now) {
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

    /** Lists declared availability periods that end in the future, ordered chronologically. */
    public List<AvailabilitySlot> findUpcomingByDoctor(Long doctorId, LocalDateTime now) {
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
