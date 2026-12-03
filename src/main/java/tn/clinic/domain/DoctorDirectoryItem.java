package tn.clinic.domain;

import java.time.LocalDateTime;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Enriched public doctor directory card pairing a public-safe DoctorSummary
 * with clinical specialty copy, open slot count on the selected date,
 * earliest upcoming slot timestamp, and today availability indicator.
 *
 * Collaborators:
 * - Produced by: SlotService.findDirectoryDoctors
 * - Consumed by: HomeServlet (home.jsp), DoctorListServlet (doctors.jsp)
 */
public record DoctorDirectoryItem(
        DoctorSummary doctor,
        String description,
        int openSlotCountOnDate,
        LocalDateTime nextAvailableTime,
        boolean availableToday) {
    /** Returns the underlying public-safe doctor summary. */
    public DoctorSummary getDoctor() { return doctor; }
    /** Returns the concise clinical description for the doctor's specialty. */
    public String getDescription() { return description; }
    /** Returns the number of currently bookable slots on the queried date. */
    public int getOpenSlotCountOnDate() { return openSlotCountOnDate; }
    /** Returns the earliest open slot start within the 7-day horizon, or null if none. */
    public LocalDateTime getNextAvailableTime() { return nextAvailableTime; }
    /** Reports whether the doctor has at least one open slot later today. */
    public boolean isAvailableToday() { return availableToday; }
}
