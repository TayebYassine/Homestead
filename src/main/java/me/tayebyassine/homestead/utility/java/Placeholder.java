package me.tayebyassine.homestead.utility.java;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Class holder for creating placeholders for a string.
 */
public final class Placeholder {
    private final Map<String, Object> placeholders = new HashMap<>();

    /**
     * Adds a replacement string to the list of placeholders.
     *
     * @param key   Placeholder key.
     * @param value Replacement value.
     * @return This instance.
     */
    public Placeholder add(String key, Object value) {
        placeholders.put(key, value);

        return this;
    }

    /**
     * Removes a replacement string from the list of placeholders.
     *
     * @param key Placeholder key.
     * @return This instance.
     */
    public Placeholder remove(String key) {
        placeholders.remove(key);

        return this;
    }

    /**
     * Convert the placeholder class to a {@code Map<String, String>}.
     *
     * @return Map of placeholder keys to values.
     */
    public Map<String, String> build() {
        final Map<String, String> result = new HashMap<>();

        for (Map.Entry<String, Object> entry : placeholders.entrySet()) {
            final Object value = entry.getValue();
            final String finalValue;

            if (value == null) {
                finalValue = "NULL";
            } else if (value instanceof List<?> list) {
                final List<String> finalList = new ArrayList<>();

                for (Object e : list) {
                    finalList.add(String.valueOf(e));
                }

                finalValue = String.join(", ", finalList);
            } else {
                finalValue = String.valueOf(value);
            }

            result.put(entry.getKey(), entry.getValue() == null ? "NULL" : finalValue);
        }

        return result;
    }
}