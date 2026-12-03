package tn.clinic.domain;

import java.time.LocalDateTime;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Read-only projection of a doctor's declared availability window
 * (database id and local start/end bounds), detached from JPA entities
 * for staff schedule and availability management views.
 *
 * Collaborators:
 * - Produced by: AvailabilityService.periodsFor, AvailabilityService.upcomingPeriodsFor
 * - Consumed by: AvailabilityServlet (doctor/availability.jsp),
 *                ScheduleServlet (doctor/schedule.jsp), ReceptionDoctorsServlet
 */
public record AvailabilityPeriod(Long id, LocalDateTime startTime, LocalDateTime endTime) {
    /** Returns the availability period database identifier. */
    public Long getId() { return id; }
    /** Returns the inclusive local start timestamp of the period. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns the exclusive local end timestamp of the period. */
    public LocalDateTime getEndTime() { return endTime; }
}
