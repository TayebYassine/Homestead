package me.tayebyassine.homestead.util.java;

import java.util.HashMap;
import java.util.Map;

/**
 * Class holder for creating placeholders for a string.
 */
public final class Placeholder {
    private final Map<String, Object> placeholders = new HashMap<>();

    /**
     * Adds a replacement string to the list of placeholders.
     *
     * @param key Placeholder key.
     * @param value Replacement value.
     * @return This instance.
     */
    public Placeholder add(String key, Object value) {
        placeholders.put(key, value);

        return this;
    }

    /**
     * Convert the placeholder class to a {@code Map<String, String>}.
     *
     * @return Map of placeholder keys to values.
     */
    public Map<String, String> build() {
        Map<String, String> result = new HashMap<>();

        for (Map.Entry<String, Object> entry : placeholders.entrySet()) {
            result.put(entry.getKey(), entry.getValue() == null ? "NULL" : String.valueOf(entry.getValue()));
        }

        return result;
    }
}