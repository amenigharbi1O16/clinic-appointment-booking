package tn.clinic.web.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Stores one-request messages and confirmation data across Post/Redirect/Get. */
public final class Flash {

    private static final String SESSION_ATTRIBUTE = "clinic.flash";

    /** Utility class; callers use the static put and consume methods. */
    private Flash() {
    }

    /** Stores one value in the current session for the next redirected GET. */
    public static void put(HttpServletRequest request, String key, Object value) {
        HttpSession session = request.getSession(true);
        Map<String, Object> values = values(session, true);
        values.put(key, value);
    }

    /** Removes and returns a flash value so it cannot appear again on refresh. */
    public static Object consume(HttpServletRequest request, String key) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Map<String, Object> values = values(session, false);
        if (values == null) {
            return null;
        }
        Object value = values.remove(key);
        if (values.isEmpty()) {
            session.removeAttribute(SESSION_ATTRIBUTE);
        }
        return value;
    }

    /** Returns the session's private flash map, creating it only for a write. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> values(HttpSession session, boolean create) {
        Object current = session.getAttribute(SESSION_ATTRIBUTE);
        if (current instanceof Map<?, ?>) {
            return (Map<String, Object>) current;
        }
        if (!create) {
            return null;
        }
        Map<String, Object> values = new ConcurrentHashMap<>();
        session.setAttribute(SESSION_ATTRIBUTE, values);
        return values;
    }
}
