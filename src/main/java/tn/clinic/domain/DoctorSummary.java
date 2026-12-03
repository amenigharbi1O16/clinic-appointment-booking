package tn.clinic.domain;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Public-safe doctor summary containing only display identity, clinical
 * specialty, and consultation length; intentionally excludes user IDs,
 * sign-in email addresses, and password hashes.
 *
 * Collaborators:
 * - Produced by: DoctorService (findPublicDoctors, findPublicDoctor),
 *                SlotService.findDirectoryDoctors (via DoctorDirectoryItem)
 * - Consumed by: DoctorDto.from (DoctorResource), HomeServlet (home.jsp),
 *                DoctorListServlet (doctors.jsp), DoctorProfileServlet (doctor-profile.jsp),
 *                SlotListServlet (slots.jsp), BookingServlet (book.jsp),
 *                BookingDoneServlet (book-done.jsp), ReceptionBookingServlet (reception/book.jsp),
 *                ReceptionRescheduleServlet (reception/reschedule.jsp),
 *                AvailabilityServlet (doctor/availability.jsp), ScheduleServlet (doctor/schedule.jsp)
 */
public record DoctorSummary(
        Long id,
        String fullName,
        String specialty,
        int consultationMinutes) {
    /** Returns the doctor profile identifier. */
    public Long getId() { return id; }
    /** Returns the public doctor display name. */
    public String getFullName() { return fullName; }
    /** Returns the public specialty label. */
    public String getSpecialty() { return specialty; }
    /** Returns the fixed consultation length in minutes. */
    public int getConsultationMinutes() { return consultationMinutes; }
}
