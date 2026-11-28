package tn.clinic.domain;

/** Reception directory row combining doctor profile data with today's real workload counters. */
public record ReceptionDoctorOverview(
        DoctorProfileSummary profile,
        int todayAvailabilityCount,
        long todayAppointmentsCount,
        int todayOpenSlotsCount) {
    public DoctorProfileSummary getProfile() { return profile; }
    public int getTodayAvailabilityCount() { return todayAvailabilityCount; }
    public long getTodayAppointmentsCount() { return todayAppointmentsCount; }
    public int getTodayOpenSlotsCount() { return todayOpenSlotsCount; }
}
