package tn.clinic.web.util;

import java.io.IOException;
import java.util.Properties;

/** Reads the filtered runtime setting that controls whether demo credentials appear on login. */
public final class DemoSettings {

    /** Utility class; settings are loaded from the packaged runtime configuration. */
    private DemoSettings() {
    }

    /** Returns true only for a WAR built with the development Maven profile. */
    public static boolean isDemoVisible() {
        Properties properties = new Properties();
        try (var stream = Thread.currentThread().getContextClassLoader()
                .getResourceAsStream("clinic.properties")) {
            if (stream == null) {
                return false;
            }
            properties.load(stream);
            return Boolean.parseBoolean(properties.getProperty("clinic.demo.visible", "false"));
        } catch (IOException exception) {
            return false;
        }
    }
}
