package me.tayebyassine.homestead.utility.java;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Helper for string similarity.
 */
public final class StringSimilarity {
    private StringSimilarity() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Finds the closest string in the list. */
    public static List<String> find(@NotNull List<String> list, @NotNull String comparison) {
        if (list.size() <= 3) {
            return new ArrayList<>(list);
        }

        final List<StringScore> scoredStrings = new ArrayList<>();
        for (String str : list) {
            final double score = similarity(str, comparison);
            scoredStrings.add(new StringScore(str, score));
        }

        scoredStrings.sort((o1, o2) -> Double.compare(o2.score, o1.score));

        final List<String> result = new ArrayList<>();
        for (int i = 0; i < Math.min(3, scoredStrings.size()); i++) {
            result.add(scoredStrings.get(i).string());
        }

        return result;
    }

    /* Returns the similarity score. */
    private static double similarity(String s1, String s2) {
        if (s1 == null || s2 == null) {
            return 0;
        }

        final String longer = s1.length() > s2.length() ? s1 : s2;
        final String shorter = s1.length() > s2.length() ? s2 : s1;

        if (longer.isEmpty()) {
            return 1.0;
        }

        final double distance = levenshteinDistance(longer, shorter);
        return 1.0 - (distance / longer.length());
    }

    /* Calculates the Levenshtein distance between two strings. */
    private static int levenshteinDistance(String s1, String s2) {
        s1 = s1.toLowerCase();
        s2 = s2.toLowerCase();

        final int[] costs = new int[s2.length() + 1];
        for (int i = 0; i <= s1.length(); i++) {
            int lastValue = i;
            for (int j = 0; j <= s2.length(); j++) {
                if (i == 0) {
                    costs[j] = j;
                } else {
                    if (j > 0) {
                        int newValue = costs[j - 1];
                        if (s1.charAt(i - 1) != s2.charAt(j - 1)) {
                            newValue = Math.min(Math.min(newValue, lastValue), costs[j]) + 1;
                        }
                        costs[j - 1] = lastValue;
                        lastValue = newValue;
                    }
                }
            }
            if (i > 0) {
                costs[s2.length()] = lastValue;
            }
        }
        return costs[s2.length()];
    }

    /* String with its match score. */
    public record StringScore(String string, double score) {
    }
}
