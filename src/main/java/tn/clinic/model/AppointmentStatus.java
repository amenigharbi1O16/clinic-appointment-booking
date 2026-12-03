package tn.clinic.model;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Defines the strict persisted lifecycle states of an {@link Appointment}, governing slot-overlap
 * blocking, schedule visibility, self-cancellation eligibility, and reception follow-up queues.
 *
 * <p><b>Collaborators:</b> Stored on {@link Appointment}; filtered in {@code AppointmentRepository};
 * transitioned by {@code AppointmentService} and {@code AvailabilityService}; displayed by
 * {@code CancelServlet}, {@code DoctorAppointmentsServlet}, {@code ReceptionAppointmentsServlet},
 * {@code ReceptionHomeServlet}, and {@code ReceptionRescheduleServlet}.</p>
 */
public enum AppointmentStatus {
    /** Active confirmed visit covered by availability; blocks overlapping slots and shows on schedules. */
    BOOKED,
    /** Conflict state after availability removal/edit or doctor deactivation; awaits reception action. */
    RECEPTION_ACTION_REQUIRED,
    /** Historical record superseded when reception reschedules to a new BOOKED appointment; never blocks. */
    RESCHEDULED,
    /** Terminal cancelled visit (patient self-service or reception); immediately frees the interval. */
    CANCELLED
}
