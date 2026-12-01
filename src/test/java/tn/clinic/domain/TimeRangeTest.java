package tn.clinic.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** Boundary-focused tests for the pure half-open interval rule. */
class TimeRangeTest {
    private static LocalDateTime at(int hour, int minute) { return LocalDateTime.of(2026, 5, 12, hour, minute); }

    @Test void adjacentRangesDoNotOverlap() { assertFalse(new TimeRange(at(9, 0), at(9, 30)).overlaps(new TimeRange(at(9, 30), at(10, 0)))); }
    @Test void reverseAdjacentRangesDoNotOverlap() { assertFalse(new TimeRange(at(9, 30), at(10, 0)).overlaps(new TimeRange(at(9, 0), at(9, 30)))); }
    @Test void identicalRangesOverlap() { assertTrue(new TimeRange(at(9, 0), at(10, 0)).overlaps(new TimeRange(at(9, 0), at(10, 0)))); }
    @Test void sameStartDifferentEndOverlaps() { assertTrue(new TimeRange(at(9, 0), at(9, 30)).overlaps(new TimeRange(at(9, 0), at(10, 0)))); }
    @Test void containedRangeOverlaps() { assertTrue(new TimeRange(at(9, 0), at(10, 0)).overlaps(new TimeRange(at(9, 15), at(9, 45)))); }
    @Test void containingRangeOverlaps() { assertTrue(new TimeRange(at(9, 15), at(9, 45)).overlaps(new TimeRange(at(9, 0), at(10, 0)))); }
    @Test void leftPartialOverlapIsDetected() { assertTrue(new TimeRange(at(9, 0), at(9, 40)).overlaps(new TimeRange(at(9, 30), at(10, 0)))); }
    @Test void rightPartialOverlapIsDetected() { assertTrue(new TimeRange(at(9, 30), at(10, 0)).overlaps(new TimeRange(at(9, 0), at(9, 40)))); }
    @Test void gapDoesNotOverlap() { assertFalse(new TimeRange(at(9, 0), at(9, 20)).overlaps(new TimeRange(at(9, 30), at(10, 0)))); }
    @Test void zeroLengthRangeIsRejected() { assertThrows(IllegalArgumentException.class, () -> new TimeRange(at(9, 0), at(9, 0))); }
    @Test void reversedRangeIsRejected() { assertThrows(IllegalArgumentException.class, () -> new TimeRange(at(10, 0), at(9, 0))); }
}
