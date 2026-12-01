package tn.clinic.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import tn.clinic.model.Appointment;
import tn.clinic.model.AppointmentStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Encapsulates all JPA/JPQL/Criteria persistence operations for Appointment records.
 * Business rules (overlap authorization, conflict transitions, rescheduling) live exclusively
 * in services; repositories own parameterized data access strictly via EntityManager.
 *
 * Flow:
 *   AppointmentService / AvailabilityService / SlotService -> AppointmentRepository -> EntityManager -> DB
 */
@ApplicationScoped
public class AppointmentRepository {

    @PersistenceContext(unitName = "clinicPU")
    private EntityManager entityManager;

    /** Persists a new appointment; the calling service owns the transaction and validation guards. */
    public void save(Appointment appointment) {
        entityManager.persist(appointment);
    }

    /** Loads one managed appointment by its primary key. */
    public Appointment findById(Long appointmentId) {
        return appointmentId == null ? null : entityManager.find(Appointment.class, appointmentId);
    }

    /** Loads the appointment identified by its unique public cancellation code. */
    public Appointment findByCode(String code) {
        List<Appointment> results = entityManager.createQuery(
                        "SELECT a FROM Appointment a WHERE a.code = :code",
                        Appointment.class
                )
                .setParameter("code", code)
                .setMaxResults(1)
                .getResultList();
        return results.isEmpty() ? null : results.get(0);
    }

    /** Refreshes a managed appointment from the database after its doctor lock is acquired. */
    public void refresh(Appointment appointment) {
        if (appointment != null) {
            entityManager.refresh(appointment);
        }
    }

    /**
     * Counts active BOOKED appointments overlapping [requestedStart, requestedEnd).
     * CANCELLED, RESCHEDULED, and RECEPTION_ACTION_REQUIRED appointments never count as BOOKED.
     */
    public long countOverlapping(
            Long doctorId,
            LocalDateTime requestedStart,
            LocalDateTime requestedEnd) {
        return entityManager.createQuery(
                        """
                        SELECT COUNT(a) FROM Appointment a
                        WHERE a.doctor.id = :doctorId
                        AND a.status = :status
                        AND a.startTime < :requestedEnd
                        AND a.endTime > :requestedStart
                        """,
                        Long.class
                )
                .setParameter("doctorId", doctorId)
                .setParameter("status", AppointmentStatus.BOOKED)
                .setParameter("requestedStart", requestedStart)
                .setParameter("requestedEnd", requestedEnd)
                .getSingleResult();
    }

    /**
     * Returns only active BOOKED appointments overlapping a doctor's day.
     * Cancelled, rescheduled, or conflict-flagged records are excluded from active schedules and slot blocking.
     */
    public List<Appointment> findActiveByDoctorAndDay(
            Long doctorId,
            LocalDateTime dayStart,
            LocalDateTime nextDayStart) {
        return entityManager.createQuery(
                        """
                        SELECT a FROM Appointment a
                        WHERE a.doctor.id = :doctorId
                        AND a.status = :status
                        AND a.startTime < :nextDayStart
                        AND a.endTime > :dayStart
                        ORDER BY a.startTime
                        """,
                        Appointment.class
                )
                .setParameter("doctorId", doctorId)
                .setParameter("status", AppointmentStatus.BOOKED)
                .setParameter("dayStart", dayStart)
                .setParameter("nextDayStart", nextDayStart)
                .getResultList();
    }

    /** Loads future BOOKED appointments for a doctor. */
    public List<Appointment> findFutureBookedByDoctor(Long doctorId, LocalDateTime now) {
        return entityManager.createQuery(
                        """
                        SELECT a FROM Appointment a
                        JOIN FETCH a.doctor
                        JOIN FETCH a.doctor.user
                        WHERE a.doctor.id = :doctorId
                        AND a.status = :status
                        AND a.startTime > :now
                        ORDER BY a.startTime
                        """,
                        Appointment.class
                )
                .setParameter("doctorId", doctorId)
                .setParameter("status", AppointmentStatus.BOOKED)
                .setParameter("now", now)
                .getResultList();
    }

    /**
     * Loads future BOOKED and RECEPTION_ACTION_REQUIRED appointments for a doctor so availability
     * updates can both detect newly created conflicts and heal conflicts if coverage is restored cleanly.
     */
    public List<Appointment> findFutureForAvailabilityCheck(Long doctorId, LocalDateTime now) {
        return entityManager.createQuery(
                        """
                        SELECT a FROM Appointment a
                        JOIN FETCH a.doctor
                        JOIN FETCH a.doctor.user
                        WHERE a.doctor.id = :doctorId
                        AND a.status IN :statuses
                        AND a.startTime > :now
                        ORDER BY a.startTime
                        """,
                        Appointment.class
                )
                .setParameter("doctorId", doctorId)
                .setParameter("statuses", List.of(
                        AppointmentStatus.BOOKED,
                        AppointmentStatus.RECEPTION_ACTION_REQUIRED))
                .setParameter("now", now)
                .getResultList();
    }

    /** Loads future conflicted (RECEPTION_ACTION_REQUIRED) appointments across all doctors for Reception action. */
    public List<Appointment> findReceptionFollowUps(LocalDateTime now) {
        return entityManager.createQuery(
                        """
                        SELECT a FROM Appointment a
                        JOIN FETCH a.doctor
                        JOIN FETCH a.doctor.user
                        JOIN FETCH a.doctor.specialty
                        WHERE a.status = :status
                        AND a.startTime > :now
                        ORDER BY a.startTime
                        """,
                        Appointment.class
                )
                .setParameter("status", AppointmentStatus.RECEPTION_ACTION_REQUIRED)
                .setParameter("now", now)
                .getResultList();
    }

    /** Loads one appointment with doctor, specialty, bookedBy, and optional rescheduled target for detail views. */
    public Appointment findByIdWithDetails(Long appointmentId) {
        if (appointmentId == null) {
            return null;
        }
        List<Appointment> results = entityManager.createQuery(
                        """
                        SELECT a FROM Appointment a
                        JOIN FETCH a.doctor
                        JOIN FETCH a.doctor.user
                        JOIN FETCH a.doctor.specialty
                        LEFT JOIN FETCH a.bookedBy
                        LEFT JOIN FETCH a.rescheduledTo
                        LEFT JOIN FETCH a.rescheduledTo.doctor
                        LEFT JOIN FETCH a.rescheduledTo.doctor.user
                        WHERE a.id = :appointmentId
                        """,
                        Appointment.class
                )
                .setParameter("appointmentId", appointmentId)
                .setMaxResults(1)
                .getResultList();
        return results.isEmpty() ? null : results.get(0);
    }

    /** Counts active BOOKED appointments for one doctor overlapping a window. */
    public long countBookedByDoctorAndRange(Long doctorId, LocalDateTime start, LocalDateTime end) {
        return entityManager.createQuery(
                        """
                        SELECT COUNT(a) FROM Appointment a
                        WHERE a.doctor.id = :doctorId
                        AND a.status = :status
                        AND a.startTime < :end
                        AND a.endTime > :start
                        """,
                        Long.class
                )
                .setParameter("doctorId", doctorId)
                .setParameter("status", AppointmentStatus.BOOKED)
                .setParameter("start", start)
                .setParameter("end", end)
                .getSingleResult();
    }

    /** Counts future active BOOKED appointments for one doctor. */
    public long countUpcomingBookedByDoctor(Long doctorId, LocalDateTime now) {
        return entityManager.createQuery(
                        """
                        SELECT COUNT(a) FROM Appointment a
                        WHERE a.doctor.id = :doctorId
                        AND a.status = :status
                        AND a.startTime > :now
                        """,
                        Long.class
                )
                .setParameter("doctorId", doctorId)
                .setParameter("status", AppointmentStatus.BOOKED)
                .setParameter("now", now)
                .getSingleResult();
    }

    /** Counts future conflicted (RECEPTION_ACTION_REQUIRED) appointments belonging to one doctor. */
    public long countConflictsByDoctorFrom(Long doctorId, LocalDateTime now) {
        return entityManager.createQuery(
                        """
                        SELECT COUNT(a) FROM Appointment a
                        WHERE a.doctor.id = :doctorId
                        AND a.status = :status
                        AND a.startTime > :now
                        """,
                        Long.class
                )
                .setParameter("doctorId", doctorId)
                .setParameter("status", AppointmentStatus.RECEPTION_ACTION_REQUIRED)
                .setParameter("now", now)
                .getSingleResult();
    }

    /** Loads the earliest future BOOKED appointment for a doctor, or null when none exists. */
    public Appointment findNextBookedByDoctor(Long doctorId, LocalDateTime now) {
        List<Appointment> results = entityManager.createQuery(
                        """
                        SELECT a FROM Appointment a
                        JOIN FETCH a.doctor
                        JOIN FETCH a.doctor.user
                        WHERE a.doctor.id = :doctorId
                        AND a.status = :status
                        AND a.startTime > :now
                        ORDER BY a.startTime
                        """,
                        Appointment.class
                )
                .setParameter("doctorId", doctorId)
                .setParameter("status", AppointmentStatus.BOOKED)
                .setParameter("now", now)
                .setMaxResults(1)
                .getResultList();
        return results.isEmpty() ? null : results.get(0);
    }

    /** Counts all clinic active BOOKED appointments overlapping a dashboard date window. */
    public long countBookedBetween(LocalDateTime start, LocalDateTime end) {
        return entityManager.createQuery(
                        """
                        SELECT COUNT(a) FROM Appointment a
                        WHERE a.status = :status
                        AND a.startTime < :end
                        AND a.endTime > :start
                        """,
                        Long.class
                )
                .setParameter("status", AppointmentStatus.BOOKED)
                .setParameter("start", start)
                .setParameter("end", end)
                .getSingleResult();
    }

    /** Counts all future active BOOKED appointments across the clinic. */
    public long countUpcomingBooked(LocalDateTime now) {
        return entityManager.createQuery(
                        """
                        SELECT COUNT(a) FROM Appointment a
                        WHERE a.status = :status
                        AND a.startTime > :now
                        """,
                        Long.class
                )
                .setParameter("status", AppointmentStatus.BOOKED)
                .setParameter("now", now)
                .getSingleResult();
    }

    /** Counts appointments by lifecycle status for Reception dashboard KPI cards. */
    public long countByStatus(AppointmentStatus status) {
        return entityManager.createQuery(
                        "SELECT COUNT(a) FROM Appointment a WHERE a.status = :status",
                        Long.class
                )
                .setParameter("status", status)
                .getSingleResult();
    }

    /** Counts future conflicted appointments requiring Reception cancellation or rescheduling. */
    public long countReceptionFollowUps(LocalDateTime now) {
        return entityManager.createQuery(
                        """
                        SELECT COUNT(a) FROM Appointment a
                        WHERE a.status = :status
                        AND a.startTime > :now
                        """,
                        Long.class
                )
                .setParameter("status", AppointmentStatus.RECEPTION_ACTION_REQUIRED)
                .setParameter("now", now)
                .getSingleResult();
    }

    /** Queries one doctor's appointments using typed Criteria predicates for optional date/status filters. */
    public List<Appointment> findByDoctorWithFilters(
            Long doctorId,
            LocalDateTime dayStartOrNull,
            LocalDateTime nextDayStartOrNull,
            AppointmentStatus statusOrNull) {
        return queryWithCriteria(doctorId, dayStartOrNull, nextDayStartOrNull, statusOrNull, false, null);
    }

    /** Queries clinic-wide appointments for Reception using typed Criteria predicates. */
    public List<Appointment> findForReception(
            Long doctorIdOrNull,
            LocalDateTime dayStartOrNull,
            LocalDateTime nextDayStartOrNull,
            AppointmentStatus statusOrNull,
            boolean followUpOnly,
            String searchOrNull) {
        return queryWithCriteria(doctorIdOrNull, dayStartOrNull, nextDayStartOrNull, statusOrNull, followUpOnly, searchOrNull);
    }

    /** Shared parameterized JPA Criteria query avoiding string concatenation and untyped null parameters. */
    private List<Appointment> queryWithCriteria(
            Long doctorIdOrNull,
            LocalDateTime dayStartOrNull,
            LocalDateTime nextDayStartOrNull,
            AppointmentStatus statusOrNull,
            boolean followUpOnly,
            String searchOrNull) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Appointment> query = cb.createQuery(Appointment.class);
        Root<Appointment> root = query.from(Appointment.class);
        root.fetch("doctor", JoinType.INNER).fetch("user", JoinType.INNER);

        List<Predicate> predicates = new ArrayList<>();
        if (doctorIdOrNull != null) {
            predicates.add(cb.equal(root.get("doctor").get("id"), doctorIdOrNull));
        }
        if (dayStartOrNull != null && nextDayStartOrNull != null) {
            predicates.add(cb.lessThan(root.get("startTime"), nextDayStartOrNull));
            predicates.add(cb.greaterThan(root.get("endTime"), dayStartOrNull));
        }
        if (statusOrNull != null) {
            predicates.add(cb.equal(root.get("status"), statusOrNull));
        }
        if (followUpOnly) {
            predicates.add(cb.equal(root.get("status"), AppointmentStatus.RECEPTION_ACTION_REQUIRED));
        }
        if (searchOrNull != null && !searchOrNull.isBlank()) {
            String pattern = "%" + searchOrNull.trim().toLowerCase(Locale.ROOT) + "%";
            predicates.add(cb.or(
                    cb.like(cb.lower(root.get("patientName")), pattern),
                    cb.like(cb.lower(cb.coalesce(root.get("patientEmail"), "")), pattern),
                    cb.like(cb.lower(cb.coalesce(root.get("patientPhone"), "")), pattern),
                    cb.like(cb.lower(root.get("code")), pattern)
            ));
        }
        if (!predicates.isEmpty()) {
            query.where(predicates.toArray(Predicate[]::new));
        }
        query.orderBy(cb.desc(root.get("startTime")));
        return entityManager.createQuery(query).getResultList();
    }
}
