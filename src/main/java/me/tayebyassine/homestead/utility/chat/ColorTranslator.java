package me.tayebyassine.homestead.utility.chat;

import org.bukkit.ChatColor;

import java.util.Map;
import java.util.regex.Pattern;
import org.jetbrains.annotations.Nullable;

/* Translates color codes in text. */
public final class ColorTranslator {
    private static final String STANDARD_CODES = "0123456789AaBbCcDdEeFfKkLlMmNnOoRr";
    private static final Pattern MINIMESSAGE_TAG_PATTERN = Pattern.compile(
            "<\\/?[a-zA-Z_][a-zA-Z0-9_]*(?::[^>]*?|\\s+[a-zA-Z_][a-zA-Z0-9_]*=\"[^\"]*\")*?>"
    );

    private static final Map<Character, String> LEGACY_TO_MM_TAG = Map.ofEntries(
            Map.entry('0', "black"),
            Map.entry('1', "dark_blue"),
            Map.entry('2', "dark_green"),
            Map.entry('3', "dark_aqua"),
            Map.entry('4', "dark_red"),
            Map.entry('5', "dark_purple"),
            Map.entry('6', "gold"),
            Map.entry('7', "gray"),
            Map.entry('8', "dark_gray"),
            Map.entry('9', "blue"),
            Map.entry('a', "green"),
            Map.entry('b', "aqua"),
            Map.entry('c', "red"),
            Map.entry('d', "light_purple"),
            Map.entry('e', "yellow"),
            Map.entry('f', "white"),
            Map.entry('k', "obfuscated"),
            Map.entry('l', "bold"),
            Map.entry('m', "strikethrough"),
            Map.entry('n', "underlined"),
            Map.entry('o', "italic"),
            Map.entry('r', "reset")
    );

    private ColorTranslator() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Converts legacy color codes to MiniMessage. */
    public static String legacyToMiniMessage(String input) {
        if (input == null || input.isEmpty()) return input;

        final StringBuilder out = new StringBuilder();
        int i = 0;

        while (i < input.length()) {
            final char c = input.charAt(i);

            // Skip over existing MiniMessage tags untouched
            if (c == '<') {
                final int close = input.indexOf('>', i);
                if (close != -1) {
                    out.append(input, i, close + 1);
                    i = close + 1;
                    continue;
                }
            }

            if (c == '&' && i + 1 < input.length()) {
                final char next = input.charAt(i + 1);

                // &#RRGGBB hex
                if (next == '#') {
                    final String hex6 = safeSubstring(input, i + 2, i + 8);
                    if (hex6 != null && hex6.matches("[0-9A-Fa-f]{6}")) {
                        out.append("<color:#").append(hex6).append('>');
                        i += 8;
                        continue;
                    }

                    // &#RGB
                    final String hex3 = safeSubstring(input, i + 2, i + 5);
                    if (hex3 != null && hex3.matches("[0-9A-Fa-f]{3}")) {
                        out.append("<color:#").append(expandHex(hex3)).append('>');
                        i += 5;
                        continue;
                    }
                }

                // Standard &X code
                final String tag = LEGACY_TO_MM_TAG.get(Character.toLowerCase(next));
                if (tag != null) {
                    out.append('<').append(tag).append('>');
                    i += 2;
                    continue;
                }
            }

            out.append(c);
            i++;
        }

        return out.toString();
    }

    /* Translates color codes between formats. */
    public static String translate(String input) {
        if (input == null || input.isEmpty()) return input;

        final StringBuilder out = new StringBuilder();
        int i = 0;

        while (i < input.length()) {
            final char c = input.charAt(i);

            if (c == '&' && i + 1 < input.length()) {
                final char next = input.charAt(i + 1);

                if (next == '#') {
                    if (i + 7 < input.length() + 1) {
                        final String hex6 = safeSubstring(input, i + 2, i + 8);
                        if (hex6 != null && hex6.matches("[0-9A-Fa-f]{6}")) {
                            out.append(net.md_5.bungee.api.ChatColor.of('#' + hex6));
                            i += 8;
                            continue;
                        }
                    }

                    if (i + 4 < input.length() + 1) {
                        final String hex3 = safeSubstring(input, i + 2, i + 5);
                        if (hex3 != null && hex3.matches("[0-9A-Fa-f]{3}")) {
                            out.append(net.md_5.bungee.api.ChatColor.of('#' + expandHex(hex3)));
                            i += 5;
                            continue;
                        }
                    }
                }

                if (STANDARD_CODES.indexOf(next) >= 0) {
                    out.append(ChatColor.getByChar(Character.toLowerCase(next)));
                    i += 2;
                    continue;
                }
            }

            out.append(c);
            i++;
        }

        return out.toString();
    }

    /**
     * Returns the length of the input, ignoring legacy color codes.
     *
     * @param input Input string.
     * @return Length of the input, ignoring legacy color codes.
     */
    public static int lengthWithoutColorCodes(String input) {
        if (input == null) return 0;

        final String stripped = input
                .replaceAll("[&§]x([&§][0-9A-Fa-f]){6}", "")
                .replaceAll("[&§]#[0-9A-Fa-f]{6}", "")
                .replaceAll("[&§]#[0-9A-Fa-f]{3}", "")
                .replaceAll("[&§][0-9A-Fa-fK-ORk-or]", "");


        return stripped.length();
    }

    /* Keeps the protected parts intact. */
    @Nullable
    public static String preserve(String string) {
        if (string == null) return null;

        string = string.replaceAll("&?[&§]#[0-9A-Fa-f]{6}", "");
        string = string.replaceAll("&?[&§]#[0-9A-Fa-f]{3}", "");
        string = string.replaceAll("[&§][0-9A-Fa-f k-orK-OR]", "");

        return string;
    }

    /**
     * Converts section-sign colour codes ({@code §c}, {@code §x§r§r§g§g§b§b}, {@code §#rrggbb}) into the
     * {@code &} form understood by {@link #translate(String)} and {@link #legacyToMiniMessage(String)}.
     *
     * @param input Input string.
     * @return String with section-sign colour codes converted to the {@code &} form.
     */
    public static String sectionToAmpersand(String input) {
        if (input == null || input.indexOf('§') == -1) return input;

        input = input.replaceAll(
                "§[xX]§([0-9A-Fa-f])§([0-9A-Fa-f])§([0-9A-Fa-f])§([0-9A-Fa-f])§([0-9A-Fa-f])§([0-9A-Fa-f])",
                "&#$1$2$3$4$5$6"
        );

        return input.replace('§', '&');
    }

    /* Removes color codes for console output. */
    @Nullable
    public static String stripForConsole(String input) {
        if (input == null) return null;
        input = input.replaceAll("<[^>]+>", "");
        return preserve(input);
    }

    /**
     * Checks if the input string contains any MiniMessage tag.
     *
     * @param input Input string.
     * @return Whether the input string contains any MiniMessage tag.
     */
    @Nullable
    public static boolean containsMiniMessageTag(String input) {
        if (input == null || input.isEmpty()) {
            return false;
        }

        return MINIMESSAGE_TAG_PATTERN.matcher(input).find();
    }

    /* Expands the hex. */
    private static String expandHex(String hex3) {
        return "" + hex3.charAt(0) + hex3.charAt(0)
                + hex3.charAt(1) + hex3.charAt(1)
                + hex3.charAt(2) + hex3.charAt(2);
    }

    /* Returns a substring without cutting a color code. */
    @Nullable
    private static String safeSubstring(String s, int start, int end) {
        if (start < 0 || end > s.length()) return null;
        return s.substring(start, end);
    }
}