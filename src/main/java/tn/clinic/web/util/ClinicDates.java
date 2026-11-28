package tn.clinic.web.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Shared date, horizontal date-strip, and greeting helpers for web servlets. */
public final class ClinicDates {

    private ClinicDates() {
    }

    /** Represents one clickable day chip in a horizontal date selector. */
    public record DayTab(
            LocalDate date,
            String weekday,
            String dayNumber,
            String monthShort,
            String iso,
            boolean selected) {
        public LocalDate getDate() { return date; }
        public String getWeekday() { return weekday; }
        public String getDayNumber() { return dayNumber; }
        public String getMonthShort() { return monthShort; }
        public String getIso() { return iso; }
        public boolean isSelected() { return selected; }
    }

    /** Generates a compact upcoming date selector strip starting from startDate. */
    public static List<DayTab> upcomingDays(LocalDate startDate, LocalDate selectedDate, int count) {
        List<DayTab> tabs = new ArrayList<>();
        LocalDate base = startDate == null ? LocalDate.now() : startDate;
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

    /** Parses an optional positive entity identifier query/form parameter. */
    public static Long parseOptionalId(String raw) {
        try {
            if (raw == null || raw.isBlank()) {
                return null;
            }
            long value = Long.parseLong(raw.trim());
            return value > 0 ? value : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /** Parses an optional ISO date parameter, returning null when blank or invalid. */
    public static LocalDate parseOptionalDate(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : LocalDate.parse(raw.trim());
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /** Parses an ISO date parameter or returns the supplied fallback when missing or malformed. */
    public static LocalDate parseDateOrDefault(String raw, LocalDate fallback) {
        LocalDate parsed = parseOptionalDate(raw);
        return parsed == null ? fallback : parsed;
    }

    /** Returns a calm clinic-local time-of-day greeting for staff headers. */
    public static String greetingPrefix(LocalDateTime now) {
        int hour = now == null ? 9 : now.getHour();
        if (hour < 12) {
            return "Good morning";
        }
        if (hour < 18) {
            return "Good afternoon";
        }
        return "Good evening";
    }
}
