package com.gptbot;

import java.io.InputStream;
import java.util.Properties;

public class ConfigLoader {

    private static final Properties properties = new Properties();

    static {
        try (InputStream input = ConfigLoader.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (input == null) {
                System.out.println("Sorry, unable to find config.properties. Relying on environment variables.");
            } else {
                properties.load(input);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    public static String getProperty(String key) {
        // Convert property key format (e.g., bot.token) to env var format (e.g., BOT_TOKEN)
        String envVarKey = key.toUpperCase().replace('.', '_');
        String value = System.getenv(envVarKey);

        if (value != null && !value.isEmpty()) {
            return value;
        }

        return properties.getProperty(key);
    }
}
