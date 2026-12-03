package com.threedjava.app;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/** Simple key=value preferences persisted to a properties file. */
public final class Preferences {

    private final Map<String, String> values = new HashMap<>();

    public static Preferences load(Path file) {
        Preferences p = new Preferences();
        if (Files.exists(file)) {
            try {
                Properties props = new Properties();
                try (var r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { props.load(r); }
                for (String k : props.stringPropertyNames()) p.values.put(k, props.getProperty(k));
            } catch (IOException ignored) { }
        }
        return p;
    }

    public void save(Path file) throws IOException {
        Properties props = new Properties();
        props.putAll(values);
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        try (var w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) { props.store(w, "three_d_java preferences"); }
    }

    public String get(String key, String def) { return values.getOrDefault(key, def); }
    public void set(String key, String value) { values.put(key, value); }
    public int getInt(String key, int def) { try { return Integer.parseInt(get(key, Integer.toString(def))); } catch (NumberFormatException e) { return def; } }
    public boolean getBool(String key, boolean def) { return Boolean.parseBoolean(get(key, Boolean.toString(def))); }
}
