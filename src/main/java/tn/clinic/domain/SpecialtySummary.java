package tn.clinic.domain;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Minimal, public-safe clinical specialty projection (id and name) used
 * to populate public and Reception specialty filter dropdowns without
 * exposing JPA entities.
 *
 * Collaborators:
 * - Produced by: DoctorService.findPublicSpecialties
 * - Consumed by: HomeServlet (home.jsp), DoctorListServlet (doctors.jsp),
 *                SlotListServlet (slots.jsp), ReceptionBookingServlet (reception/book.jsp),
 *                ReceptionRescheduleServlet (reception/reschedule.jsp)
 */
public record SpecialtySummary(Long id, String name) {
    /** Returns the specialty identifier for filter selection. */
    public Long getId() { return id; }
    /** Returns the public specialty display label. */
    public String getName() { return name; }
}
