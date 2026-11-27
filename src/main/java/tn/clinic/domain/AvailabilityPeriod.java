package tn.clinic.domain;

import java.time.LocalDateTime;

/** A declared availability period displayed to its doctor or reception. */
public record AvailabilityPeriod(Long id, LocalDateTime startTime, LocalDateTime endTime) {
    /** Exposes the database identifier to availability forms. */
    public Long getId() { return id; }
    /** Returns the start of the displayed period. */
    public LocalDateTime getStartTime() { return startTime; }
    /** Returns the end of the displayed period. */
    public LocalDateTime getEndTime() { return endTime; }
}
