package me.tayebyassine.homestead.util.java;

import java.text.NumberFormat;
import java.util.Locale;

/* Helpers for numbers. */
public final class NumberUtils {
    /* Truncates the number to two decimals. */
    public static double truncate(double number) {
        return Math.floor(number * 100) / 100;
    }

    /* Converts the number to a short balance text. */
    public static String convertToBalance(double number) {
        NumberFormat formatter = NumberFormat.getCompactNumberInstance(
                Locale.US, NumberFormat.Style.SHORT);

        formatter.setMaximumFractionDigits(2);

        return formatter.format(number);
    }

    /* Converts the number to a short balance text. */
    public static String convertToBalance(long number) {
        NumberFormat formatter = NumberFormat.getCompactNumberInstance(
                Locale.US, NumberFormat.Style.SHORT);

        formatter.setMaximumFractionDigits(2);

        return formatter.format(number);
    }

    /* Checks whether the text is a valid double. */
    public static boolean isValidDouble(String string) {
        try {
            double d = Double.parseDouble(string);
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
