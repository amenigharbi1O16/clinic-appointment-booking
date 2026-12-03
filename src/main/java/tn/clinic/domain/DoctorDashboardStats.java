package tn.clinic.domain;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Aggregated workload counters (today's booked visits, upcoming booked
 * visits, active upcoming availability windows, conflict count) and the
 * next upcoming BOOKED consultation displayed on the Doctor Portal dashboard.
 *
 * Collaborators:
 * - Produced by: AppointmentService.doctorDashboard
 * - Consumed by: DoctorDashboardServlet (doctor/dashboard.jsp)
 */
public record DoctorDashboardStats(
        long todayAppointmentsCount,
        long upcomingAppointmentsCount,
        long activeAvailabilityCount,
        long conflictAppointmentsCount,
        ScheduleEntry nextAppointment) {
    /** Returns the count of today's booked consultations for this doctor. */
    public long getTodayAppointmentsCount() { return todayAppointmentsCount; }
    /** Returns the count of future booked consultations from now onward. */
    public long getUpcomingAppointmentsCount() { return upcomingAppointmentsCount; }
    /** Returns the count of active or upcoming declared availability periods. */
    public long getActiveAvailabilityCount() { return activeAvailabilityCount; }
    /** Returns the count of future appointments flagged RECEPTION_ACTION_REQUIRED. */
    public long getConflictAppointmentsCount() { return conflictAppointmentsCount; }
    /** Returns the next upcoming BOOKED schedule entry, or null if none exist. */
    public ScheduleEntry getNextAppointment() { return nextAppointment; }
}
