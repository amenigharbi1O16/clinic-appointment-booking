package tn.clinic.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * A valid half-open time interval [start, end), independent from JPA and HTTP.
 *
 * The domain object owns the overlap rule so booking, slot calculation, and
 * unit tests all use the same strict boundary comparisons.
 */
public record TimeRange(LocalDateTime start, LocalDateTime end) {

    /** Validates the interval once when the value object is created. */
    public TimeRange {
        Objects.requireNonNull(start, "start must be provided");
        Objects.requireNonNull(end, "end must be provided");
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("The interval start must be before its end.");
        }
    }

    /** Returns true only when the two intervals share at least one instant. */
    public boolean overlaps(TimeRange other) {
        Objects.requireNonNull(other, "other interval must be provided");
        return start.isBefore(other.end) && end.isAfter(other.start);
    }

    /** Returns true when this one interval fully contains the other interval. */
    public boolean contains(TimeRange other) {
        Objects.requireNonNull(other, "other interval must be provided");
        return !start.isAfter(other.start) && !end.isBefore(other.end);
    }

    /** Returns this interval's length, used to verify a doctor's consultation duration. */
    public Duration duration() {
        return Duration.between(start, end);
    }
}
