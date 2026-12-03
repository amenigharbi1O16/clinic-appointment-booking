package tn.clinic.web.util;

import java.io.IOException;
import java.util.Properties;

/**
 * ============================================================
 * MISSION
 * ============================================================
 *
 * Reads the Maven-filtered runtime configuration property ({@code clinic.demo.visible}) from
 * {@code clinic.properties} to control whether demo staff credentials appear on the login page.
 *
 * Collaborators:
 *   - Servlet & view: {@link tn.clinic.web.servlet.LoginServlet} ({@code /login}),
 *     {@code /WEB-INF/views/login.jsp}
 *   - Resource file: classpath {@code clinic.properties}
 */
public final class DemoSettings {

    /** Utility class; settings are loaded from the packaged runtime configuration. */
    private DemoSettings() {
    }

    /**
     * Returns {@code true} only when {@code clinic.properties} enables {@code clinic.demo.visible};
     * fails closed to {@code false} when the resource is absent or unreadable.
     *
     * @return whether demo credential hints should be rendered on the login view
     */
    public static boolean isDemoVisible() {
        Properties properties = new Properties();
        // Open Maven-filtered clinic.properties from the web app classloader.
        try (var stream = Thread.currentThread().getContextClassLoader()
                .getResourceAsStream("clinic.properties")) {
            // Fail closed if the configuration file is missing from the deployment artifact.
            if (stream == null) {
                return false;
            }
            properties.load(stream);
            return Boolean.parseBoolean(properties.getProperty("clinic.demo.visible", "false"));
        } catch (IOException exception) {
            // Fail closed on read error so demo credentials never leak unexpectedly.
            return false;
        }
    }
}
