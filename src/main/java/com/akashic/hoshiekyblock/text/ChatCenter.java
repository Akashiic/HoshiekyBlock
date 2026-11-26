package com.akashic.hoshiekyblock.text;

/**
 * Centers a line in the 1.7.10 chat box by measuring it with the default font's glyph widths (pixels, the 1 px
 * spacing included). The chat box is 320 px wide at the default settings; the line is padded with spaces on the
 * left so that its middle lands on {@link #CHAT_CENTER}. Pure.
 */
public final class ChatCenter {

    /** Middle of the default chat box, in pixels, measured from the left margin. */
    public static final int CHAT_CENTER = 154;
    /** A space advances 4 px (5 when bold). */
    private static final int SPACE = 4;

    private ChatCenter() {}

    /** Width of one character of the default ascii font, 1 px spacing included; non-ascii glyphs count as 6. */
    public static int width(char c) {
        switch (c) {
            case 'i', '!', ',', '.', ':', ';', '|', '\'':
                return 2;
            case 'l', '`':
                return 3;
            case 'I', 't', '[', ']', ' ':
                return 4;
            case 'f', 'k', '(', ')', '{', '}', '<', '>', '*', '"':
                return 5;
            case '@', '~':
                return 7;
            default:
                return 6;
        }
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

    /** The line with enough leading spaces to sit in the middle of the chat; unchanged when it is too wide. */
    public static String center(String legacy) {
        int half = width(legacy) / 2;
        int missing = CHAT_CENTER - half;
        if (missing <= SPACE) {
            return legacy;
        }
        return " ".repeat(Math.round(missing / (float) SPACE)) + legacy;
    }
}
