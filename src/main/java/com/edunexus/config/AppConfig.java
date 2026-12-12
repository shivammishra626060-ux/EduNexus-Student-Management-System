package com.edunexus.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/** Reads settings from db.properties (inside src/main/resources). */
public final class AppConfig {
    private static final Properties PROPS = new Properties();

    static {
        try (InputStream in = AppConfig.class.getResourceAsStream("/db.properties")) {
            if (in != null) {
                PROPS.load(in);
            }
        } catch (IOException e) {
            System.err.println("Could not read db.properties: " + e.getMessage());
        }
    }

    private AppConfig() { }

    public static String get(String key, String defaultValue) {
        String systemValue = System.getProperty(key);
        return systemValue == null ? PROPS.getProperty(key, defaultValue) : systemValue;
    }
}
