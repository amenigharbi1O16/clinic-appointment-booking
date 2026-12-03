package tn.clinic.domain;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Public specialty browsing card combining specialty identity, active
 * practitioner count, and concise clinical copy for patient discovery pages.
 *
 * Collaborators:
 * - Produced by: DoctorService.findPublicSpecialtyCards
 * - Consumed by: HomeServlet (home.jsp), SpecialtyListServlet (specialties.jsp)
 */
public record SpecialtyCard(
        Long id,
        String name,
        long doctorCount,
        String description) {
    /** Returns the specialty database identifier. */
    public Long getId() { return id; }
    /** Returns the clinical specialty display name. */
    public String getName() { return name; }
    /** Returns the number of active doctors in this specialty. */
    public long getDoctorCount() { return doctorCount; }
    /** Returns the concise public description for this specialty. */
    public String getDescription() { return description; }
}
