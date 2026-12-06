package com.akashic.hoshiekyblock.text;

import java.util.ArrayList;
import java.util.List;

/**
 * Lays text out in the 1.7.10 chat box, measured to the pixel: the 256 glyphs of the client's {@code ascii.png} and
 * the unicode symbols this plugin uses (widths from {@code glyph_sizes.bin}; the same table as the owner's
 * MirrorProgress, measured from the 1.7.10 client). Every width includes the 1 px gap after the glyph. The chat box is
 * 320 px wide at the default settings. Pure.
 */
public final class ChatCenter {

    /** Width of the chat at its default setting (Opções → Chat → Largura: 320px). */
    public static final int CHAT_WIDTH = 320;
    /** Usable width: the client keeps a small margin. */
    public static final int LIMIT = CHAT_WIDTH - 2;
    /** Middle of the usable width, in pixels from the left margin. */
    public static final int CHAT_CENTER = LIMIT / 2;
    /** A space advances 4 px (5 when bold). */
    private static final int SPACE = 4;

    private static final String CHARSET =
        "\u00c0\u00c1\u00c2\u00c8\u00ca\u00cb\u00cd\u00d3\u00d4\u00d5\u00da\u00df\u00e3\u00f5\u011f\u0130\u0131\u0152\u0153\u015e\u015f\u0174\u0175\u017e\u0207\u0000\u0000\u0000\u0000\u0000\u0000\u0000"
        + " !\"#$%&'()*+,-./0123456789:;<=>?"
        + "@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_"
        + "`abcdefghijklmnopqrstuvwxyz{|}~\u0000"
        + "\u00c7\u00fc\u00e9\u00e2\u00e4\u00e0\u00e5\u00e7\u00ea\u00eb\u00e8\u00ef\u00ee\u00ec\u00c4\u00c5\u00c9\u00e6\u00c6\u00f4\u00f6\u00f2\u00fb\u00f9\u00ff\u00d6\u00dc\u00f8\u00a3\u00d8\u00d7\u0192"
        + "\u00e1\u00ed\u00f3\u00fa\u00f1\u00d1\u00aa\u00ba\u00bf\u00ae\u00ac\u00bd\u00bc\u00a1\u00ab\u00bb\u2591\u2592\u2593\u2502\u2524\u2561\u2562\u2556\u2555\u2563\u2551\u2557\u255d\u255c\u255b\u2510"
        + "\u2514\u2534\u252c\u251c\u2500\u253c\u255e\u255f\u255a\u2554\u2569\u2566\u2560\u2550\u256c\u2567\u2568\u2564\u2565\u2559\u2558\u2552\u2553\u256b\u256a\u2518\u250c\u2588\u2584\u258c\u2590\u2580"
        + "\u03b1\u03b2\u0393\u03c0\u03a3\u03c3\u03bc\u03c4\u03a6\u0398\u03a9\u03b4\u221e\u2205\u2208\u2229\u2261\u00b1\u2265\u2264\u2320\u2321\u00f7\u2248\u00b0\u2219\u00b7\u221a\u207f\u00b2\u25a0\u0000";

    private static final byte[] WIDTHS = {
        6, 6, 6, 6, 6, 6, 4, 6, 6, 6, 6, 6, 6, 6, 6, 4, 4, 6, 7, 6, 6, 6, 6, 6, 6, 1, 1, 1, 1, 1, 1, 1,
        4, 2, 5, 6, 6, 6, 6, 3, 5, 5, 5, 6, 2, 6, 2, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 2, 2, 5, 6, 5, 6,
        7, 6, 6, 6, 6, 6, 6, 6, 6, 4, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 4, 6, 4, 6, 6,
        3, 6, 6, 6, 6, 6, 5, 6, 6, 2, 6, 5, 3, 6, 6, 6, 6, 6, 6, 6, 4, 6, 6, 6, 6, 6, 6, 5, 2, 5, 7, 6,
        6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 4, 6, 3, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 4, 6,
        6, 3, 6, 6, 6, 6, 6, 6, 6, 7, 6, 6, 6, 2, 6, 6, 8, 9, 9, 6, 6, 6, 8, 8, 6, 8, 8, 8, 8, 8, 6, 6,
        9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 6, 9, 9, 9, 5, 9, 9,
        8, 7, 7, 8, 7, 8, 8, 8, 7, 8, 8, 7, 9, 9, 6, 7, 7, 7, 7, 7, 9, 6, 7, 8, 7, 6, 6, 9, 7, 6, 7, 1,
    };

    /** Unicode symbols of this plugin and their widths, from the unicode pages. */
    private static final String SYMBOLS =
        "\u2726\u2714\u2716\u2727\u2756\u25cf\u25c6\u25b8\u2022\u2605\u26a0\u270e\u276f\u203a\u2039\u2192\u2190\u21b3";
    private static final byte[] SYMBOL_WIDTHS = {9, 9, 9, 9, 9, 4, 4, 3, 3, 4, 9, 9, 4, 2, 2, 4, 4, 3};

    /** Characters outside both tables (other alphabets) count wide, so a line never overflows. */
    private static final int UNKNOWN = 8;

    private ChatCenter() {}

    /** Width of one character, 1 px gap included. */
    public static int width(char c) {
        if (c == ' ') {
            return SPACE;
        }
        int symbol = SYMBOLS.indexOf(c);
        if (symbol >= 0) {
            return SYMBOL_WIDTHS[symbol];
        }
        int index = c == 0 ? -1 : CHARSET.indexOf(c);
        return index >= 0 ? WIDTHS[index] : UNKNOWN;
    }

    /** Pixel width of a legacy-formatted line (codes skipped, bold adding 1 px to each glyph). */
    public static int width(String legacy) {
        int total = 0;
        boolean bold = false;
        for (int i = 0; i < legacy.length(); i++) {
            char c = legacy.charAt(i);
            if (c == Text.SECTION && i + 1 < legacy.length()) {
                char code = Character.toLowerCase(legacy.charAt(++i));
                if (code == 'l') {
                    bold = true;
                } else if (code == 'r' || (code >= '0' && code <= '9') || (code >= 'a' && code <= 'f')) {
                    bold = false;
                }
                continue;
            }
            total += width(c) + (bold ? 1 : 0);
        }
        return total;
    }

    /** Whether the line shows on one row of the default chat. */
    public static boolean fits(String legacy) {
        return width(legacy) <= LIMIT;
    }

    /** The line with enough leading spaces to sit in the middle of the chat; unchanged when it is too wide. */
    public static String center(String legacy) {
        return " ".repeat(centerPadding(legacy)) + legacy;
    }

    /** How many spaces put the line in the middle of the chat (0 when it is too wide). */
    public static int centerPadding(String legacy) {
        int missing = CHAT_CENTER - width(legacy) / 2;
        return missing <= SPACE ? 0 : Math.round(missing / (float) SPACE);
    }

    /** Spaces that take a line of width {@code from} as close as possible to {@code column} pixels (at least one). */
    public static String padTo(int from, int column) {
        return " ".repeat(Math.max(1, Math.round((column - from) / (float) SPACE)));
    }

    /**
     * Joins the parts with the separator into as many rows as needed, each at most {@code max} pixels wide; every row
     * after the first starts with {@code indent}. A part wider than a row gets a row of its own.
     */
    public static List<String> wrap(List<String> parts, String separator, String indent, int max) {
        List<String> rows = new ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (String part : parts) {
            if (row.length() == 0) {
                row.append(rows.isEmpty() ? "" : indent).append(part);
            } else if (width(row + separator + part) <= max) {
                row.append(separator).append(part);
            } else {
                rows.add(row + separator.stripTrailing());
                row = new StringBuilder(indent).append(part);
            }
        }
        if (row.length() > 0) {
            rows.add(row.toString());
        }
        return rows;
    }

    /**
     * Breaks a legacy text between words into rows of at most {@code max} pixels. Each new row starts with the colour
     * and styles that were active where it was cut, so the text looks the same as on one row.
     */
    public static List<String> wrapWords(String legacy, int max) {
        return wrapWords(legacy, max, "");
    }

    /** As {@link #wrapWords(String, int)}, with every row after the first starting with {@code indent}. */
    public static List<String> wrapWords(String legacy, int max, String indent) {
        List<String> rows = new ArrayList<>();
        if (width(legacy) <= max) {
            rows.add(legacy);
            return rows;
        }
        StringBuilder row = new StringBuilder();
        String active = "";
        String rowStart = "";
        for (String word : legacy.split(" ", -1)) {
            String candidate = row.length() == 0 ? rowStart + word : row + " " + word;
            if (row.length() > 0 && width(candidate) > max) {
                rows.add(row.toString());
                rowStart = indent + active;
                row = new StringBuilder(rowStart).append(word);
            } else {
                row = new StringBuilder(candidate);
            }
            active = formatAfter(active, word);
        }
        if (row.length() > 0) {
            rows.add(row.toString());
        }
        return rows;
    }

    /** The colour and style codes in force after {@code text}, starting from {@code active}. */
    static String formatAfter(String active, String text) {
        StringBuilder codes = new StringBuilder(active);
        for (int i = 0; i + 1 < text.length(); i++) {
            if (text.charAt(i) == Text.SECTION) {
                char code = Character.toLowerCase(text.charAt(i + 1));
                if (code == 'r' || (code >= '0' && code <= '9') || (code >= 'a' && code <= 'f')) {
                    codes.setLength(0);
                }
                codes.append(Text.SECTION).append(code);
                i++;
            }
        }
        return codes.toString();
    }
}
