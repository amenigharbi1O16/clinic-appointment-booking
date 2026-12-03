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
 * Encapsulates all JPA/JPQL and typed Criteria persistence operations for {@link Appointment}
 * records. Business rules (overlap checks, conflict transitions, and rescheduling) reside strictly
 * in the service layer; this repository owns parameterized data access via {@link EntityManager}.
 *
 * Lifecycle:
 *   {@code @ApplicationScoped} CDI bean participating in the caller's active JTA transaction via
 *   {@code @PersistenceContext(unitName = "clinicPU")}.
 *
 * Collaborators:
 *   - Services: {@link tn.clinic.service.AppointmentService},
 *     {@link tn.clinic.service.AvailabilityService}, {@link tn.clinic.service.SlotService}
 *   - Models: {@link Appointment}, {@link AppointmentStatus}, {@link tn.clinic.model.Doctor},
 *     {@link tn.clinic.model.User}, {@link tn.clinic.model.Specialty}
 */
@ApplicationScoped
public class AppointmentRepository {

    /** Container-managed JPA EntityManager scoped to the caller's JTA transaction. */
    @PersistenceContext(unitName = "clinicPU")
    private EntityManager entityManager;

    /**
     * Persists a newly created appointment within the caller's JTA transaction.
     * The calling service owns validation, doctor locking, and transaction boundaries.
     *
     * @param appointment new appointment entity to persist
     */
    public void save(Appointment appointment) {
        // Persist new appointment entity into the current persistence context
        entityManager.persist(appointment);
    }

    /**
     * Loads a managed appointment by its primary key inside the active persistence context.
     *
     * @param appointmentId primary key of the appointment, or {@code null}
     * @return managed {@link Appointment}, or {@code null} if the ID is null or missing
     */
    public Appointment findById(Long appointmentId) {
        // Return null for a null ID; otherwise load the managed entity by primary key
        return appointmentId == null ? null : entityManager.find(Appointment.class, appointmentId);
    }

    /**
     * Loads the appointment matching its unique high-entropy public cancellation code.
     *
     * @param code bearer cancellation code
     * @return matching {@link Appointment}, or {@code null} when none exists
     */
    public Appointment findByCode(String code) {
        // Execute parameterized JPQL lookup bounded to one result by unique code
        List<Appointment> results = entityManager.createQuery(
                        "SELECT a FROM Appointment a WHERE a.code = :code",
                        Appointment.class
                )
                .setParameter("code", code)
                .setMaxResults(1)
                .getResultList();
        // Return the single matched appointment or null if absent
        return results.isEmpty() ? null : results.get(0);
    }

    /**
     * Refreshes a managed appointment entity from the database after acquiring its doctor's
     * {@code PESSIMISTIC_WRITE} lock so concurrent state transitions are observed cleanly.
     *
     * @param appointment managed appointment entity to refresh (ignored if {@code null})
     */
    public void refresh(Appointment appointment) {
        // Reload entity state from the database only when a non-null instance is provided
        if (appointment != null) {
            entityManager.refresh(appointment);
        }
    }

    /**
     * Counts active {@link AppointmentStatus#BOOKED} appointments overlapping the half-open
     * interval {@code [requestedStart, requestedEnd)}. {@code CANCELLED}, {@code RESCHEDULED}, and
     * {@code RECEPTION_ACTION_REQUIRED} records never block new bookings.
     *
     * @param doctorId doctor primary key
     * @param requestedStart candidate interval start (inclusive)
     * @param requestedEnd candidate interval end (exclusive)
     * @return count of overlapping active {@code BOOKED} appointments
     */
    public long countOverlapping(
            Long doctorId,
            LocalDateTime requestedStart,
            LocalDateTime requestedEnd) {
        // Query count of BOOKED intervals satisfying half-open overlap (a.start < requestedEnd && a.end > requestedStart)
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
     * Returns only active {@link AppointmentStatus#BOOKED} appointments overlapping a doctor's day
     * or range, ordered chronologically. Non-active statuses are excluded from schedules and slot blocking.
     *
     * @param doctorId doctor primary key
     * @param dayStart inclusive start of the query window
     * @param nextDayStart exclusive end of the query window
     * @return ordered list of active {@code BOOKED} appointments
     */
    public List<Appointment> findActiveByDoctorAndDay(
            Long doctorId,
            LocalDateTime dayStart,
            LocalDateTime nextDayStart) {
        // Load chronologically ordered BOOKED appointments overlapping [dayStart, nextDayStart)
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

    /**
     * Loads future {@link AppointmentStatus#BOOKED} appointments for one doctor with doctor and
     * staff user associations eagerly fetched.
     *
     * @param doctorId doctor primary key
     * @param now clinic-local reference timestamp
     * @return chronological list of future {@code BOOKED} appointments
     */
    public List<Appointment> findFutureBookedByDoctor(Long doctorId, LocalDateTime now) {
        // Fetch upcoming BOOKED appointments with doctor and linked user eagerly loaded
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
     * Loads future {@link AppointmentStatus#BOOKED} and {@link AppointmentStatus#RECEPTION_ACTION_REQUIRED}
     * appointments for a doctor so availability updates can detect newly uncovered bookings and
     * automatically heal conflict-flagged appointments when coverage is restored cleanly.
     *
     * @param doctorId doctor primary key
     * @param now clinic-local reference timestamp
     * @return chronological list of future non-terminal appointments requiring reconciliation
     */
    public List<Appointment> findFutureForAvailabilityCheck(Long doctorId, LocalDateTime now) {
        // Load future BOOKED and RECEPTION_ACTION_REQUIRED appointments for availability reconciliation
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

    /**
     * Loads all future {@link AppointmentStatus#RECEPTION_ACTION_REQUIRED} appointments across all
     * doctors so Reception can cancel or reschedule conflicted patient visits.
     *
     * @param now clinic-local reference timestamp
     * @return chronological list of upcoming appointments requiring reception action
     */
    public List<Appointment> findReceptionFollowUps(LocalDateTime now) {
        // Fetch upcoming conflicted appointments with doctor, user, and specialty metadata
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

    /**
     * Loads one appointment along with its doctor, specialty, optional {@code bookedBy} receptionist,
     * and optional {@code rescheduledTo} replacement target for staff detail and reschedule views.
     *
     * @param appointmentId primary key of the appointment, or {@code null}
     * @return eagerly hydrated {@link Appointment}, or {@code null} when absent
     */
    public Appointment findByIdWithDetails(Long appointmentId) {
        // Short-circuit when no appointment ID is provided
        if (appointmentId == null) {
            return null;
        }
        // Eagerly fetch doctor, specialty, creator staff, and optional replacement appointment graph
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
        // Return the matched entity or null if no row exists
        return results.isEmpty() ? null : results.get(0);
    }

    /**
     * Counts active {@link AppointmentStatus#BOOKED} appointments for one doctor overlapping
     * {@code [start, end)} (typically today's clinic window).
     *
     * @param doctorId doctor primary key
     * @param start inclusive window start
     * @param end exclusive window end
     * @return count of overlapping active {@code BOOKED} appointments
     */
    public long countBookedByDoctorAndRange(Long doctorId, LocalDateTime start, LocalDateTime end) {
        // Count active BOOKED appointments for the doctor within [start, end)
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

    /**
     * Counts future active {@link AppointmentStatus#BOOKED} appointments for one doctor.
     *
     * @param doctorId doctor primary key
     * @param now clinic-local reference timestamp
     * @return count of future {@code BOOKED} appointments
     */
    public long countUpcomingBookedByDoctor(Long doctorId, LocalDateTime now) {
        // Count future BOOKED visits starting strictly after now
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

    /**
     * Counts future conflicted ({@link AppointmentStatus#RECEPTION_ACTION_REQUIRED}) appointments
     * belonging to one doctor.
     *
     * @param doctorId doctor primary key
     * @param now clinic-local reference timestamp
     * @return count of upcoming conflict-flagged appointments for the doctor
     */
    public long countConflictsByDoctorFrom(Long doctorId, LocalDateTime now) {
        // Count future appointments flagged for reception action on this doctor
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

    /**
     * Loads the earliest future {@link AppointmentStatus#BOOKED} appointment for a doctor,
     * or {@code null} when no upcoming consultation exists.
     *
     * @param doctorId doctor primary key
     * @param now clinic-local reference timestamp
     * @return next upcoming {@code BOOKED} {@link Appointment}, or {@code null}
     */
    public Appointment findNextBookedByDoctor(Long doctorId, LocalDateTime now) {
        // Query the earliest future BOOKED appointment ordered chronologically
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
        // Return the earliest match or null when the doctor has no upcoming booked visit
        return results.isEmpty() ? null : results.get(0);
    }

    /**
     * Counts all clinic-wide active {@link AppointmentStatus#BOOKED} appointments overlapping
     * {@code [start, end)} for Reception dashboard metrics.
     *
     * @param start inclusive window start
     * @param end exclusive window end
     * @return total overlapping {@code BOOKED} appointments across all doctors
     */
    public long countBookedBetween(LocalDateTime start, LocalDateTime end) {
        // Count active BOOKED appointments clinic-wide overlapping [start, end)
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

    /**
     * Counts all future active {@link AppointmentStatus#BOOKED} appointments across the clinic.
     *
     * @param now clinic-local reference timestamp
     * @return clinic-wide count of upcoming {@code BOOKED} appointments
     */
    public long countUpcomingBooked(LocalDateTime now) {
        // Count future clinic-wide BOOKED appointments starting after now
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

    /**
     * Counts appointments by lifecycle status for Reception dashboard KPI cards.
     *
     * @param status target {@link AppointmentStatus}
     * @return count of appointments currently in the given status
     */
    public long countByStatus(AppointmentStatus status) {
        // Execute parameterized count filtered by exact appointment lifecycle status
        return entityManager.createQuery(
                        "SELECT COUNT(a) FROM Appointment a WHERE a.status = :status",
                        Long.class
                )
                .setParameter("status", status)
                .getSingleResult();
    }

    /**
     * Counts future conflicted appointments requiring Reception cancellation or rescheduling.
     *
     * @param now clinic-local reference timestamp
     * @return count of upcoming {@code RECEPTION_ACTION_REQUIRED} appointments
     */
    public long countReceptionFollowUps(LocalDateTime now) {
        // Count upcoming appointments flagged as RECEPTION_ACTION_REQUIRED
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

    /**
     * Queries one doctor's appointments using typed JPA Criteria predicates for optional date and
     * status filters.
     *
     * @param doctorId owning doctor's primary key
     * @param dayStartOrNull optional inclusive day start boundary
     * @param nextDayStartOrNull optional exclusive next-day start boundary
     * @param statusOrNull optional lifecycle status filter
     * @return matching appointments sorted descending by start time
     */
    public List<Appointment> findByDoctorWithFilters(
            Long doctorId,
            LocalDateTime dayStartOrNull,
            LocalDateTime nextDayStartOrNull,
            AppointmentStatus statusOrNull) {
        // Delegate to shared Criteria builder scoped to one doctor without search or follow-up override
        return queryWithCriteria(doctorId, dayStartOrNull, nextDayStartOrNull, statusOrNull, false, null);
    }

    /**
     * Queries clinic-wide appointments for Reception using typed JPA Criteria predicates for
     * optional doctor, date window, status, follow-up flag, and patient/code search filters.
     *
     * @param doctorIdOrNull optional doctor primary key filter
     * @param dayStartOrNull optional inclusive day start boundary
     * @param nextDayStartOrNull optional exclusive next-day start boundary
     * @param statusOrNull optional lifecycle status filter
     * @param followUpOnly when {@code true}, forces {@code RECEPTION_ACTION_REQUIRED} filter
     * @param searchOrNull optional case-insensitive substring matched against patient details or code
     * @return matching appointments sorted descending by start time
     */
    public List<Appointment> findForReception(
            Long doctorIdOrNull,
            LocalDateTime dayStartOrNull,
            LocalDateTime nextDayStartOrNull,
            AppointmentStatus statusOrNull,
            boolean followUpOnly,
            String searchOrNull) {
        // Delegate to shared typed Criteria query with all optional Reception filter parameters
        return queryWithCriteria(doctorIdOrNull, dayStartOrNull, nextDayStartOrNull, statusOrNull, followUpOnly, searchOrNull);
    }

    /**
     * Shared parameterized JPA Criteria query avoiding JPQL string concatenation and untyped null
     * parameter issues across optional doctor, date, status, conflict, and search predicates.
     *
     * @param doctorIdOrNull optional doctor ID predicate
     * @param dayStartOrNull optional inclusive window start
     * @param nextDayStartOrNull optional exclusive window end
     * @param statusOrNull optional lifecycle status predicate
     * @param followUpOnly whether to restrict strictly to {@code RECEPTION_ACTION_REQUIRED}
     * @param searchOrNull optional patient/code search string
     * @return matching {@link Appointment} list ordered descending by start time
     */
    private List<Appointment> queryWithCriteria(
            Long doctorIdOrNull,
            LocalDateTime dayStartOrNull,
            LocalDateTime nextDayStartOrNull,
            AppointmentStatus statusOrNull,
            boolean followUpOnly,
            String searchOrNull) {
        // Build typed CriteriaQuery and eagerly fetch doctor and staff user for view projection
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Appointment> query = cb.createQuery(Appointment.class);
        Root<Appointment> root = query.from(Appointment.class);
        root.fetch("doctor", JoinType.INNER).fetch("user", JoinType.INNER);

        // Accumulate optional predicates dynamically based on non-null filter inputs
        List<Predicate> predicates = new ArrayList<>();
        // Restrict to the selected doctor when a doctor ID filter is supplied
        if (doctorIdOrNull != null) {
            predicates.add(cb.equal(root.get("doctor").get("id"), doctorIdOrNull));
        }
        // Restrict to appointments overlapping the target day window [dayStartOrNull, nextDayStartOrNull)
        if (dayStartOrNull != null && nextDayStartOrNull != null) {
            predicates.add(cb.lessThan(root.get("startTime"), nextDayStartOrNull));
            predicates.add(cb.greaterThan(root.get("endTime"), dayStartOrNull));
        }
        // Filter by explicit lifecycle status when requested
        if (statusOrNull != null) {
            predicates.add(cb.equal(root.get("status"), statusOrNull));
        }
        // Restrict to conflict-flagged appointments when the follow-up toggle is enabled
        if (followUpOnly) {
            predicates.add(cb.equal(root.get("status"), AppointmentStatus.RECEPTION_ACTION_REQUIRED));
        }
        // Match case-insensitive LIKE pattern across patient name, email, phone, or cancellation code
        if (searchOrNull != null && !searchOrNull.isBlank()) {
            String pattern = "%" + searchOrNull.trim().toLowerCase(Locale.ROOT) + "%";
            predicates.add(cb.or(
                    cb.like(cb.lower(root.get("patientName")), pattern),
                    cb.like(cb.lower(cb.coalesce(root.get("patientEmail"), "")), pattern),
                    cb.like(cb.lower(cb.coalesce(root.get("patientPhone"), "")), pattern),
                    cb.like(cb.lower(root.get("code")), pattern)
            ));
        }
        // Apply accumulated WHERE predicates only when at least one filter is active
        if (!predicates.isEmpty()) {
            query.where(predicates.toArray(Predicate[]::new));
        }
        // Order most recent appointments first and execute the Criteria query
        query.orderBy(cb.desc(root.get("startTime")));
        return entityManager.createQuery(query).getResultList();
    }
}
