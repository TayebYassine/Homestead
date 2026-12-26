package me.tayebyassine.homestead.utility.java;

import me.tayebyassine.homestead.logs.Logger;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;

/* Helpers for lists. */
public final class ListUtility {
    private static final Random RANDOM = new Random();

    private ListUtility() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Removes the duplications. */
    public static <T> List<T> removeDuplications(List<T> list) {
        return new ArrayList<>(new LinkedHashSet<>(list));
    }

    /* Removes the null elements. */
    public static <T> List<T> removeNullElements(List<T> list) {
        final List<T> newList = new ArrayList<>();

        for (T element : list) {
            if (element != null) {
                newList.add(element);
            }
        }

        return newList;
    }

    /* Get a random element from a list. */
    public static <T> T getRandomElement(List<T> list) {
        if (list == null || list.isEmpty()) {
            return null;
        }

        return list.get(RANDOM.nextInt(list.size()));
    }

    /* Prints a table to the console. */
    public static void printTable(String[] headers, Object[][] data) {
        final int[] widths = new int[headers.length];

        for (int i = 0; i < headers.length; i++) {
            widths[i] = headers[i].length();

            for (Object[] row : data) {
                widths[i] = Math.max(widths[i], row[i].toString().length());
            }
        }

        StringBuilder output = new StringBuilder();

        for (int i = 0; i < headers.length; i++) {
            output.append(String.format("%-" + (widths[i] + 2) + "s", headers[i]));
        }

        Logger.info(output.toString());

        output = new StringBuilder();

        for (int width : widths) {
            output.append(String.format("%-" + (width + 2) + "s", "").replace(' ', '-'));
        }

        Logger.info(output.toString());

        for (Object[] row : data) {
            output = new StringBuilder();

            for (int i = 0; i < row.length; i++) {
                output.append(String.format("%-" + (widths[i] + 2) + "s", row[i]));
            }

            Logger.info(output.toString());
        }
    }
}
