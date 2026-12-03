package tn.clinic.domain;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Clinic-wide aggregated metrics displayed on the Reception Portal home
 * dashboard, covering today's visits, future bookings, cancelled/rescheduled
 * counts, pending conflict follow-ups, and active doctors.
 *
 * Collaborators:
 * - Produced by: AppointmentService.receptionDashboard
 * - Consumed by: ReceptionHomeServlet (reception/home.jsp)
 */
public record ReceptionDashboardStats(
        long todayAppointmentsCount,
        long upcomingAppointmentsCount,
        long cancelledAppointmentsCount,
        long rescheduledAppointmentsCount,
        long followUpsCount,
        long activeDoctorsCount) {
    /** Returns the count of today's booked clinic appointments. */
    public long getTodayAppointmentsCount() { return todayAppointmentsCount; }
    /** Returns the count of upcoming booked clinic appointments from now onward. */
    public long getUpcomingAppointmentsCount() { return upcomingAppointmentsCount; }
    /** Returns the total count of cancelled appointments. */
    public long getCancelledAppointmentsCount() { return cancelledAppointmentsCount; }
    /** Returns the total count of rescheduled appointments. */
    public long getRescheduledAppointmentsCount() { return rescheduledAppointmentsCount; }
    /** Returns the count of future appointments awaiting Reception conflict resolution. */
    public long getFollowUpsCount() { return followUpsCount; }
    /** Returns the count of currently active doctors in the clinic. */
    public long getActiveDoctorsCount() { return activeDoctorsCount; }
}
