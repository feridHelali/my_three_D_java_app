package com.threedjava.app;

import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

/** Localization scaffold. `java.util.ResourceBundle`. */
public final class Localization {

    public static final String BUNDLE = "messages";
    private Locale locale = Locale.getDefault();

    public void setLocale(Locale locale) { this.locale = locale; }
    public Locale locale() { return locale; }

    public String get(String key, String fallback) {
        try {
            ResourceBundle b = ResourceBundle.getBundle(BUNDLE, locale);
            return b.containsKey(key) ? b.getString(key) : fallback;
        } catch (Exception e) { return fallback; }
    }

    /** Minimal in-memory. */
    public String get(Map<String, String> strings, String key, String fallback) { return strings.getOrDefault(key, fallback); }
}
