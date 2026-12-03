package tn.clinic.domain;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Reception doctor directory row pairing a doctor's private profile
 * summary with today's live availability, booked appointment, and open
 * slot counters.
 *
 * Collaborators:
 * - Produced by: ReceptionDoctorsServlet (aggregating DoctorService,
 *                AvailabilityService, SlotService, and AppointmentService)
 * - Consumed by: reception/doctors.jsp
 */
public record ReceptionDoctorOverview(
        DoctorProfileSummary profile,
        int todayAvailabilityCount,
        long todayAppointmentsCount,
        int todayOpenSlotsCount) {
    /** Returns the doctor's profile summary. */
    public DoctorProfileSummary getProfile() { return profile; }
    /** Returns the number of availability periods declared for today. */
    public int getTodayAvailabilityCount() { return todayAvailabilityCount; }
    /** Returns the count of active appointments scheduled for today. */
    public long getTodayAppointmentsCount() { return todayAppointmentsCount; }
    /** Returns the count of currently open bookable slots remaining today. */
    public int getTodayOpenSlotsCount() { return todayOpenSlotsCount; }
}
