package tn.clinic.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import tn.clinic.model.Appointment;
import tn.clinic.model.AppointmentStatus;

import java.time.LocalDateTime;
import java.util.List;

/** JPA queries for appointment records; business decisions belong in services. */
@ApplicationScoped
public class AppointmentRepository {

    @PersistenceContext(unitName = "clinicPU")
    private EntityManager entityManager;

    /** Persists a new appointment; the service owns the transaction and prior business checks. */
    public void save(Appointment appointment) {
        entityManager.persist(appointment);
    }

    /** Loads one managed appointment by its database key for an authorized update. */
    public Appointment findById(Long appointmentId) {
        return appointmentId == null ? null : entityManager.find(Appointment.class, appointmentId);
    }

    /** Returns the appointment identified by its unique cancellation code. */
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

    /**
     * Counts BOOKED appointments overlapping a requested interval.
     * receptionActionRequired does not change whether a booking blocks time.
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
     * Returns BOOKED appointments that overlap a doctor's day.
     * “Active” means BOOKED, including records flagged for reception follow-up.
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

    /** Loads all future BOOKED appointments for a doctor so an availability change can recalculate follow-up flags. */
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

    /** Loads future BOOKED appointments marked for reception, with doctor names ready for the dashboard. */
    public List<Appointment> findReceptionFollowUps(LocalDateTime now) {
        return entityManager.createQuery(
                        """
                        SELECT a FROM Appointment a
                        JOIN FETCH a.doctor
                        JOIN FETCH a.doctor.user
                        WHERE a.status = :status
                        AND a.receptionActionRequired = true
                        AND a.startTime > :now
                        ORDER BY a.startTime
                        """,
                        Appointment.class
                )
                .setParameter("status", AppointmentStatus.BOOKED)
                .setParameter("now", now)
                .getResultList();
    }
}
