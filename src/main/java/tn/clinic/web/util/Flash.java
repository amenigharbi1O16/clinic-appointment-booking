package tn.clinic.web.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Stores and consumes single-use session flash attributes across Post/Redirect/Get (PRG)
 * workflows so confirmation payloads and status notices survive exactly one redirect without
 * lingering on subsequent browser refreshes.
 *
 * Collaborators:
 *   - Public PRG Servlets: {@code BookingServlet} -> {@code BookingDoneServlet},
 *     {@code CancelServlet} -> {@code CancelDoneServlet}, {@code SlotListServlet}
 *   - Staff PRG Servlets: {@code AvailabilityServlet}, {@code ReceptionBookingServlet},
 *     {@code ReceptionRescheduleServlet}, {@code UserAdminServlet}
 */
public final class Flash {

    private static final String SESSION_ATTRIBUTE = "clinic.flash";

    /** Utility class; callers use the static {@code put} and {@code consume} methods. */
    private Flash() {
    }

    /**
     * Stores one flash attribute in the caller's HTTP session for the next redirected GET request.
     *
     * @param request current HTTP request
     * @param key     flash key later retrieved by {@link #consume}
     * @param value   attribute payload to carry across the redirect
     */
    public static void put(HttpServletRequest request, String key, Object value) {
        // Ensure a session exists so anonymous PRG flows (booking/cancellation) preserve notices.
        HttpSession session = request.getSession(true);
        Map<String, Object> values = values(session, true);
        values.put(key, value);
    }

    /**
     * Removes and returns a flash value so confirmation receipts or notices are shown once and
     * do not reappear on page refresh.
     *
     * @param request current HTTP request
     * @param key     flash key to consume
     * @return stored flash value, or {@code null} when absent
     */
    public static Object consume(HttpServletRequest request, String key) {
        // Inspect existing session only; do not create a session on an ordinary GET view.
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Map<String, Object> values = values(session, false);
        // Exit early when no flash map has been initialized on this session.
        if (values == null) {
            return null;
        }
        // Remove atomically on read so F5 refreshes cannot duplicate one-time confirmations.
        Object value = values.remove(key);
        if (values.isEmpty()) {
            session.removeAttribute(SESSION_ATTRIBUTE);
        }
        return value;
    }

    /**
     * Returns the session's private flash map, lazily allocating a {@link ConcurrentHashMap} only
     * during writes.
     *
     * @param session active HTTP session
     * @param create  {@code true} to allocate and bind a new map when absent
     * @return session flash map, or {@code null} when absent and {@code create} is {@code false}
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> values(HttpSession session, boolean create) {
        Object current = session.getAttribute(SESSION_ATTRIBUTE);
        if (current instanceof Map<?, ?>) {
            return (Map<String, Object>) current;
        }
        // Avoid allocating a session attribute during read-only lookups.
        if (!create) {
            return null;
        }
        // Use ConcurrentHashMap to keep concurrent tab requests on the same session safe.
        Map<String, Object> values = new ConcurrentHashMap<>();
        session.setAttribute(SESSION_ATTRIBUTE, values);
        return values;
    }
}
