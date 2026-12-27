package me.tayebyassine.homestead.utility.java;

import java.text.NumberFormat;
import java.util.Locale;

/* Helpers for numbers. */
public final class NumberUtility {
    private NumberUtility() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Truncates the number to two decimals. */
    public static double truncate(double number) {
        return Math.floor(number * 100) / 100;
    }

    /* Converts the number to a short balance text (US format). */
    public static String convertToBalance(double number) {
        return convertToBalance(number, Locale.US);
    }

    /* Converts the number to a short balance text (US format). */
    public static String convertToBalance(long number) {
        return convertToBalance(number, Locale.US);
    }

    /* Converts the number to a short balance text with the given locale. */
    public static String convertToBalance(double number, Locale locale) {
        final NumberFormat formatter = NumberFormat.getCompactNumberInstance(locale, NumberFormat.Style.SHORT);

        formatter.setMaximumFractionDigits(2);

        return formatter.format(number);
    }

    /* Converts the number to a short balance text with the given locale. */
    public static String convertToBalance(long number, Locale locale) {
        final NumberFormat formatter = NumberFormat.getCompactNumberInstance(locale, NumberFormat.Style.SHORT);

        formatter.setMaximumFractionDigits(2);

        return formatter.format(number);
    }

    /* Converts a locale text, such as "US" or "en_US", to a locale. */
    public static Locale parseLocale(String text) {
        if (text == null || text.isBlank()) {
            return Locale.US;
        }

        final String trimmed = text.trim();

        if (trimmed.contains("_") || trimmed.contains("-")) {
            return Locale.forLanguageTag(trimmed.replace('_', '-'));
        }

        if (trimmed.length() == 2) {
            return new Locale("", trimmed.toUpperCase());
        }

        return Locale.forLanguageTag(trimmed);
    }

    /* Checks whether the text is a valid double. */
    public static boolean isValidDouble(String string) {
        try {
            final double d = Double.parseDouble(string);
            return Double.isFinite(d);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /* Checks whether the text is a valid integer. */
    public static boolean isValidInteger(String string) {
        try {
            Integer.parseInt(string);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /* Checks whether the text is a valid long. */
    public static boolean isValidLong(String string) {
        try {
            Long.parseLong(string);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
