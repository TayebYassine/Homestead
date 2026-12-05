package me.tayebyassine.homestead.util.java;

import me.tayebyassine.homestead.util.minecraft.chat.ColorTranslator;

import java.util.ArrayList;
import java.util.List;

public final class StringUtils {
    public static String[] splitWithLimit(String input, String delimiter, int limit, boolean trim, boolean skipEmpty) {
        String[] parts = input.split(delimiter, limit);
        List<String> result = new ArrayList<>();

        for (String part : parts) {
            String processed = trim ? part.trim() : part;
            if (!skipEmpty || !processed.isEmpty()) {
                result.add(processed);
            }
        }

        return result.toArray(new String[0]);
    }

    public static String[] splitWithLimit(String input, String delimiter, int limit) {
        String trimmed = input.trim();

        String[] parts = trimmed.split(delimiter, limit);

        for (int i = 0; i < parts.length; i++) {
            parts[i] = parts[i].trim();
        }

        return parts;
    }

    public static boolean isValidRegionName(String name) {
        if (name.length() < 2 || name.length() > 32) {
            return false;
        }

        String regex = "^[a-zA-Z0-9-_]+$";

        return name.matches(regex);
    }

    public static boolean isValidRegionDisplayName(String name) {
        int length = ColorTranslator.lengthWithoutColorCodes(name);

        return length >= 2 && length <= 96;
    }

    public static boolean isValidSubAreaName(String name) {
        if (name.length() < 2 || name.length() > 16) {
            return false;
        }

        String regex = "^[a-zA-Z0-9-_]+$";

        return name.matches(regex);
    }

    public static boolean isValidRegionDescription(String description) {
        int length = ColorTranslator.lengthWithoutColorCodes(description);

        return length >= 6 && length <= 256;
    }
}
