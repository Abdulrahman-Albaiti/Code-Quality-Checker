package com.ccq.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

/**
 Reads settings from ccq.properties.
 1. Default values come from src/main/resources/ccq.properties (inside the jar).
 2. If a file named ccq.properties exists in the folder the tool is run from,
 its values override the defaults. So users can change thresholds without
 rebuilding the project.
 */
public class Config {

    public static final String FILE_NAME = "ccq.properties";

    private final Properties props = new Properties();

    private Config() {
    }

    public static Config load() {
        Config config = new Config();

        try (InputStream in = Config.class.getResourceAsStream("/" + FILE_NAME)) {
            if (in != null) {
                config.props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            } else {
                System.err.println("Warning: default " + FILE_NAME + " not found in resources.");
            }
        } catch (IOException e) {
            System.err.println("Warning: could not read default " + FILE_NAME + ": " + e.getMessage());
        }

        Path override = Path.of(FILE_NAME);
        if (Files.isRegularFile(override)) {
            try (Reader reader = Files.newBufferedReader(override, StandardCharsets.UTF_8)) {
                config.props.load(reader);
            } catch (IOException e) {
                System.err.println("Warning: could not read " + override + ": " + e.getMessage());
            }
        }
        return config;
    }


    public Severity getSeverity(String ruleId) {
        String value = props.getProperty("severity." + ruleId);
        if (value == null) {
            return Severity.MEDIUM;
        }
        try {
            return Severity.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            System.err.println("Warning: invalid severity '" + value + "' for " + ruleId + ", using MEDIUM.");
            return Severity.MEDIUM;
        }
    }


    public int getInt(String key, int defaultValue) {
        String value = props.getProperty(key);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            System.err.println("Warning: '" + key + "' is not a number, using " + defaultValue + ".");
            return defaultValue;
        }
    }


    public Set<String> getSet(String key) {
        String value = props.getProperty(key, "");
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    public String getString(String key, String defaultValue) {
        return props.getProperty(key, defaultValue);
    }
}
