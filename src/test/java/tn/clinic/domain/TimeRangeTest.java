package tn.clinic.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ============================================================
 * MISSION
 * ============================================================
 * Pure unit tests verifying half-open {@link TimeRange} boundary semantics,
 * overlap detection, and constructor invariant validation.
 *
 * Verifies:
 *   - {@link tn.clinic.domain.TimeRange}
 * ============================================================
 */
class TimeRangeTest {
    /** Helper building a {@link LocalDateTime} on a fixed reference date (2026-05-12). */
    private static LocalDateTime at(int hour, int minute) { return LocalDateTime.of(2026, 5, 12, hour, minute); }

    /** Ensures back-to-back intervals meeting at 09:30 do not overlap. */
    @Test void adjacentRangesDoNotOverlap() { assertFalse(new TimeRange(at(9, 0), at(9, 30)).overlaps(new TimeRange(at(9, 30), at(10, 0)))); }
    /** Ensures overlap check is symmetric for reverse-ordered adjacent intervals. */
    @Test void reverseAdjacentRangesDoNotOverlap() { assertFalse(new TimeRange(at(9, 30), at(10, 0)).overlaps(new TimeRange(at(9, 0), at(9, 30)))); }
    /** Ensures identical intervals overlap. */
    @Test void identicalRangesOverlap() { assertTrue(new TimeRange(at(9, 0), at(10, 0)).overlaps(new TimeRange(at(9, 0), at(10, 0)))); }
    /** Ensures intervals sharing a start instant overlap. */
    @Test void sameStartDifferentEndOverlaps() { assertTrue(new TimeRange(at(9, 0), at(9, 30)).overlaps(new TimeRange(at(9, 0), at(10, 0)))); }
    /** Ensures an outer interval overlaps an inner contained interval. */
    @Test void containedRangeOverlaps() { assertTrue(new TimeRange(at(9, 0), at(10, 0)).overlaps(new TimeRange(at(9, 15), at(9, 45)))); }
    /** Ensures an inner interval overlaps an enclosing interval. */
    @Test void containingRangeOverlaps() { assertTrue(new TimeRange(at(9, 15), at(9, 45)).overlaps(new TimeRange(at(9, 0), at(10, 0)))); }
    /** Ensures partial overlap on the left side is detected. */
    @Test void leftPartialOverlapIsDetected() { assertTrue(new TimeRange(at(9, 0), at(9, 40)).overlaps(new TimeRange(at(9, 30), at(10, 0)))); }
    /** Ensures partial overlap on the right side is detected. */
    @Test void rightPartialOverlapIsDetected() { assertTrue(new TimeRange(at(9, 30), at(10, 0)).overlaps(new TimeRange(at(9, 0), at(9, 40)))); }
    /** Ensures disjoint intervals separated by a gap do not overlap. */
    @Test void gapDoesNotOverlap() { assertFalse(new TimeRange(at(9, 0), at(9, 20)).overlaps(new TimeRange(at(9, 30), at(10, 0)))); }
    /** Rejects degenerate zero-duration intervals where start equals end. */
    @Test void zeroLengthRangeIsRejected() { assertThrows(IllegalArgumentException.class, () -> new TimeRange(at(9, 0), at(9, 0))); }
    /** Rejects inverted intervals where start is after end. */
    @Test void reversedRangeIsRejected() { assertThrows(IllegalArgumentException.class, () -> new TimeRange(at(10, 0), at(9, 0))); }
}
