package com.akashic.hoshiekyblock.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

class TextTest {

    @Test
    void colorizeTranslatesOnlyValidCodes() {
        assertEquals("§aVerde §lnegrito & e && x", Text.colorize("&aVerde &Lnegrito & e &&&& x"));
        assertEquals("§b✦ §8│ §7", Text.colorize("&b✦ &8│ &7"));
        assertEquals("&z", Text.colorize("&z"));
        assertEquals("100%&", Text.colorize("100%&"));
    }

    @Test
    void stripRemovesCodes() {
        assertEquals("Olá mundo", Text.strip("§aOlá §l§fmundo"));
    }

    @Test
    void replaceFillsKnownPlaceholders() {
        assertEquals("Ilha de Steve ({x})", Text.replace("Ilha de {dono} ({x})", Map.of("dono", "Steve")));
        assertEquals("{", Text.replace("{", Map.of("a", "b")));
    }

    @Test
    void waveSpreadsColorsEvenly() {
        String w = Text.wave("ABCD", "ab", "");
        assertEquals("§aAB§bCD", w);
        String bold = Text.wave("AB C", "abc", "l");
        assertEquals("§a§lA§b§lB §c§lC", bold);
    }

    @Test
    void centeringPadsShortLinesTowardsTheMiddle() {
        String centered = ChatCenter.center("§b§lHOSHIEKY");
        int spaces = centered.indexOf('§');
        int width = ChatCenter.width("§b§lHOSHIEKY");
        // The middle of the text lands within one space (4 px) of the chat's middle.
        int middle = spaces * 4 + width / 2;
        assertTrue(Math.abs(middle - ChatCenter.CHAT_CENTER) <= 2, "middle at " + middle);
        String wide = "x".repeat(80);
        assertEquals(wide, ChatCenter.center(wide));
    }

    @Test
    void widthCountsBoldAndSkipsCodes() {
        assertEquals(6 * 3, ChatCenter.width("§aabc"));
        assertEquals(7 * 3, ChatCenter.width("§labc"));
        assertEquals(2 + 3 + 4, ChatCenter.width("ilt"));
        assertEquals(6, ChatCenter.width("§l§ra"));
    }
}
