package tn.clinic.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Immutable, valid half-open time interval [start, end) independent of
 * JPA persistence and HTTP layers. Centralizes strict interval validation,
 * overlap detection, containment checks, and duration calculation so
 * booking, rescheduling, availability validation, and slot generation
 * enforce identical boundary semantics.
 *
 * Collaborators:
 * - Consumed by: AppointmentService (book, rescheduleForReception, dailyTimeline, checkedRange),
 *                AvailabilityService (validateAvailabilityRange),
 *                SlotService (buildSlotBoard, findNextAvailableStart),
 *                TimeRangeTest (unit tests)
 */
public record TimeRange(LocalDateTime start, LocalDateTime end) {

    // ------------------------------------------------------------
    // Construction & Invariant Validation
    // ------------------------------------------------------------

    /**
     * Validates non-null bounds and strict positive ordering when creating
     * the half-open interval {@code [start, end)}.
     *
     * @throws NullPointerException if {@code start} or {@code end} is null
     * @throws IllegalArgumentException if {@code start} is not strictly before {@code end}
     */
    public TimeRange {
        // Guard against a missing lower bound before performing temporal ordering checks
        Objects.requireNonNull(start, "start must be provided");
        // Guard against a missing upper bound before performing temporal ordering checks
        Objects.requireNonNull(end, "end must be provided");
        // Reject zero-length or reversed ranges so every [start, end) covers positive time
        if (!start.isBefore(end)) {
            // Signal invalid range boundaries to calling services and tests
            throw new IllegalArgumentException("The interval start must be before its end.");
        }
    }

    // ------------------------------------------------------------
    // Interval Algebra (Overlap, Containment, Duration)
    // ------------------------------------------------------------

    /**
     * Checks whether this interval shares at least one instant with {@code other}.
     * Adjacent half-open intervals such as {@code [09:00, 09:30)} and {@code [09:30, 10:00)}
     * do not overlap.
     *
     * @param other non-null interval to compare against
     * @return {@code true} when both intervals intersect on at least one instant
     * @throws NullPointerException if {@code other} is null
     */
    public boolean overlaps(TimeRange other) {
        // Ensure the comparison target interval is provided
        Objects.requireNonNull(other, "other interval must be provided");
        // Half-open [start, end) ranges overlap iff each starts strictly before the other ends
        return start.isBefore(other.end) && end.isAfter(other.start);
    }

    /**
     * Checks whether this interval completely covers {@code other}, allowing
     * shared start and/or end boundaries.
     *
     * @param other non-null candidate inner interval
     * @return {@code true} when {@code start <= other.start} and {@code end >= other.end}
     * @throws NullPointerException if {@code other} is null
     */
    public boolean contains(TimeRange other) {
        // Ensure the candidate inner interval is provided
        Objects.requireNonNull(other, "other interval must be provided");
        // Containment holds iff this start is not after other.start and this end is not before other.end
        return !start.isAfter(other.start) && !end.isBefore(other.end);
    }

    /**
     * Computes the exact elapsed duration spanning {@code [start, end)}.
     *
     * @return positive {@link Duration} between {@code start} and {@code end}
     */
    public Duration duration() {
        // Measure the exact positive time span across the half-open bounds
        return Duration.between(start, end);
    }
}
