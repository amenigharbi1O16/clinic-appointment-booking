package tn.clinic.domain;

/** Real backend metrics displayed on the Reception Portal dashboard. */
public record ReceptionDashboardStats(
        long todayAppointmentsCount,
        long upcomingAppointmentsCount,
        long cancelledAppointmentsCount,
        long rescheduledAppointmentsCount,
        long followUpsCount,
        long activeDoctorsCount) {
    public long getTodayAppointmentsCount() { return todayAppointmentsCount; }
    public long getUpcomingAppointmentsCount() { return upcomingAppointmentsCount; }
    public long getCancelledAppointmentsCount() { return cancelledAppointmentsCount; }
    public long getRescheduledAppointmentsCount() { return rescheduledAppointmentsCount; }
    public long getFollowUpsCount() { return followUpsCount; }
    public long getActiveDoctorsCount() { return activeDoctorsCount; }
}
