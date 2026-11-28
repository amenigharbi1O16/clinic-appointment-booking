package tn.clinic.domain;

/** Real backend metrics displayed on the authenticated Doctor Portal dashboard. */
public record DoctorDashboardStats(
        long todayAppointmentsCount,
        long upcomingAppointmentsCount,
        long activeAvailabilityCount,
        long conflictAppointmentsCount,
        ScheduleEntry nextAppointment) {
    public long getTodayAppointmentsCount() { return todayAppointmentsCount; }
    public long getUpcomingAppointmentsCount() { return upcomingAppointmentsCount; }
    public long getActiveAvailabilityCount() { return activeAvailabilityCount; }
    public long getConflictAppointmentsCount() { return conflictAppointmentsCount; }
    public ScheduleEntry getNextAppointment() { return nextAppointment; }
}
