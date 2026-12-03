package tn.clinic.web.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Shared clinic-local date parsing, horizontal 7-day strip generation, and greeting helpers
 * consumed across public and staff web Servlets.
 *
 * Key responsibilities:
 *   - Build {@link DayTab} chips for JSP date-picker bars (highlighted active date, ISO query key).
 *   - Safely parse optional entity IDs and ISO {@link LocalDate} parameters without leaking exceptions.
 *   - Compute morning/afternoon/evening staff header greeting prefixes from {@link tn.clinic.service.ClinicConfig#now()}.
 *
 * Collaborators:
 *   - Public Servlets: {@code DoctorListServlet}, {@code DoctorProfileServlet}, {@code SlotListServlet}
 *   - Staff Servlets: {@code DoctorDashboardServlet}, {@code DoctorAppointmentsServlet}, {@code ScheduleServlet},
 *     {@code AvailabilityServlet}, {@code ReceptionHomeServlet}, {@code ReceptionAppointmentsServlet},
 *     {@code ReceptionBookingServlet}, {@code ReceptionDoctorsServlet}, {@code ReceptionRescheduleServlet}
 */
public final class ClinicDates {

    /** Prevents instantiation; all helpers are stateless static methods. */
    private ClinicDates() {
    }

    /**
     * Immutable view item representing one clickable day chip in a horizontal date selector strip.
     *
     * @param date       clinic-local date represented by this tab
     * @param weekday    short English weekday label (e.g., {@code Mon})
     * @param dayNumber  zero-padded day of month (e.g., {@code 04})
     * @param monthShort short English month abbreviation (e.g., {@code May})
     * @param iso        ISO-8601 date string used in query parameters ({@code YYYY-MM-DD})
     * @param selected   {@code true} when this tab matches the active view date
     */
    public record DayTab(
            LocalDate date,
            String weekday,
            String dayNumber,
            String monthShort,
            String iso,
            boolean selected) {
        /** Returns the underlying {@link LocalDate}. */
        public LocalDate getDate() { return date; }
        /** Returns the short English weekday label for EL views. */
        public String getWeekday() { return weekday; }
        /** Returns the zero-padded day-of-month string for EL views. */
        public String getDayNumber() { return dayNumber; }
        /** Returns the short English month label for EL views. */
        public String getMonthShort() { return monthShort; }
        /** Returns the ISO-8601 query parameter string for EL links. */
        public String getIso() { return iso; }
        /** Returns whether this date chip is currently selected. */
        public boolean isSelected() { return selected; }
    }

    /**
     * Generates a compact upcoming date selector strip starting from {@code startDate}.
     *
     * @param startDate    first date in the strip (defaults to {@link LocalDate#now()} if null)
     * @param selectedDate date highlighted as active
     * @param count        number of consecutive days to produce
     * @return ordered list of {@link DayTab} items for JSP rendering
     */
    public static List<DayTab> upcomingDays(LocalDate startDate, LocalDate selectedDate, int count) {
        List<DayTab> tabs = new ArrayList<>();
        LocalDate base = startDate == null ? LocalDate.now() : startDate;
        // Build one formatted chip per consecutive day starting at base.
        for (int i = 0; i < count; i++) {
            LocalDate current = base.plusDays(i);
            String weekday = current.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            String month = current.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            tabs.add(new DayTab(
                    current,
                    weekday,
                    String.format("%02d", current.getDayOfMonth()),
                    month,
                    current.toString(),
                    current.equals(selectedDate)));
        }
        return tabs;
    }

    /**
     * Parses an optional positive entity identifier query/form parameter.
     *
     * @param raw raw string parameter from the request
     * @return positive {@link Long} identifier, or {@code null} when missing, non-numeric, or {@code <= 0}
     */
    public static Long parseOptionalId(String raw) {
        try {
            // Treat missing or whitespace-only parameters as absent.
            if (raw == null || raw.isBlank()) {
                return null;
            }
            long value = Long.parseLong(raw.trim());
            // Reject zero or negative IDs as invalid database identifiers.
            return value > 0 ? value : null;
        } catch (NumberFormatException exception) {
            // Return null instead of propagating parsing failures for optional query filters.
            return null;
        }
    }

    /**
     * Parses an optional ISO-8601 date parameter, returning {@code null} when blank or malformed.
     *
     * @param raw raw string date parameter
     * @return parsed {@link LocalDate}, or {@code null} when blank or invalid
     */
    public static LocalDate parseOptionalDate(String raw) {
        try {
            // Parse trimmed ISO date text only when non-blank.
            return raw == null || raw.isBlank() ? null : LocalDate.parse(raw.trim());
        } catch (RuntimeException exception) {
            // Return null so callers can fall back or attach a controlled field validation error.
            return null;
        }
    }

    /**
     * Parses an ISO date parameter or returns {@code fallback} when missing or malformed.
     *
     * @param raw      raw string date parameter
     * @param fallback clinic-local default date used when {@code raw} cannot be parsed
     * @return parsed {@link LocalDate} or {@code fallback}
     */
    public static LocalDate parseDateOrDefault(String raw, LocalDate fallback) {
        LocalDate parsed = parseOptionalDate(raw);
        // Fall back to the caller's default clinic date when omitted or invalid.
        return parsed == null ? fallback : parsed;
    }

    /**
     * Returns a calm clinic-local time-of-day greeting for staff portal headers.
     *
     * @param now current clinic-local date-time (typically from {@link tn.clinic.service.ClinicConfig#now()})
     * @return {@code "Good morning"}, {@code "Good afternoon"}, or {@code "Good evening"}
     */
    public static String greetingPrefix(LocalDateTime now) {
        int hour = now == null ? 9 : now.getHour();
        // Morning window: 00:00 through 11:59.
        if (hour < 12) {
            return "Good morning";
        }
        // Afternoon window: 12:00 through 17:59.
        if (hour < 18) {
            return "Good afternoon";
        }
        // Evening window: 18:00 onward.
        return "Good evening";
    }
}
