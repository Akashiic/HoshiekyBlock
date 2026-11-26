package com.akashic.hoshiekyblock.text;

import java.util.Map;

/**
 * Legacy chat formatting for 1.7.10 clients: {@code &} codes, placeholders and color waves. Pure: no Bukkit calls.
 */
public final class Text {

    /** The section sign that starts a formatting code on the wire. */
    public static final char SECTION = '§';

    private static final String CODES = "0123456789abcdefklmnorABCDEFKLMNOR";

    private Text() {}

    /** Turns {@code &x} into {@code §x} for every valid code; {@code &&} stays as a literal {@code &}. */
    public static String colorize(String input) {
        if (input == null || input.indexOf('&') < 0) {
            return input == null ? "" : input;
        }
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '&' && i + 1 < input.length()) {
                char next = input.charAt(i + 1);
                if (next == '&') {
                    out.append('&');
                    i++;
                    continue;
                }
                if (CODES.indexOf(next) >= 0) {
                    out.append(SECTION).append(Character.toLowerCase(next));
                    i++;
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }

    /** Removes every {@code §x} code. */
    public static String strip(String input) {
        if (input == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == SECTION && i + 1 < input.length()) {
                i++;
                continue;
            }
            out.append(c);
        }
        return out.toString();
    }

    /** Replaces each {@code {key}} by its value; unknown keys stay as they are. */
    public static String replace(String input, Map<String, String> placeholders) {
        if (input == null || placeholders.isEmpty() || input.indexOf('{') < 0) {
            return input == null ? "" : input;
        }
        StringBuilder out = new StringBuilder(input.length() + 16);
        int i = 0;
        while (i < input.length()) {
            char c = input.charAt(i);
            if (c == '{') {
                int end = input.indexOf('}', i + 1);
                if (end > i) {
                    String value = placeholders.get(input.substring(i + 1, end));
                    if (value != null) {
                        out.append(value);
                        i = end + 1;
                        continue;
                    }
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    /**
     * Spreads {@code colors} (legacy color characters, e.g. {@code "f7b3"}) over the visible characters of
     * {@code text}, in equal runs: character {@code i} of {@code n} gets color {@code floor(i * k / n)}. Spaces keep
     * the run going without spending a color. {@code style} (e.g. {@code "l"} for bold) is repeated after each color,
     * since a color code resets the style on the client.
     */
    public static String wave(String text, String colors, String style) {
        if (text.isEmpty() || colors.isEmpty()) {
            return text;
        }
        int visible = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) != ' ') {
                visible++;
            }
        }
        StringBuilder out = new StringBuilder(text.length() * 5);
        int k = colors.length();
        int seen = 0;
        int lastColor = -1;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != ' ') {
                int color = (int) ((long) seen * k / Math.max(1, visible));
                if (color != lastColor) {
                    out.append(SECTION).append(colors.charAt(color));
                    for (int s = 0; s < style.length(); s++) {
                        out.append(SECTION).append(style.charAt(s));
                    }
                    lastColor = color;
                }
                seen++;
            }
            out.append(c);
        }
        return out.toString();
    }

    /** {@code count} copies of {@code s}. */
    public static String repeat(String s, int count) {
        return count <= 0 ? "" : s.repeat(count);
    }
}
