package com.akashic.hoshiekyblock.mission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ChallengeBookTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");

    private static long at(int year, int month, int day, int hour, int minute) {
        return ZonedDateTime.of(year, month, day, hour, minute, 0, 0, SP).toInstant().toEpochMilli();
    }

    @Test
    void theBundledFileIsValid() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        try (InputStream in = ChallengeBookTest.class.getResourceAsStream("/desafios.yml")) {
            yaml.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        List<String> warnings = new ArrayList<>();
        ChallengeBook book = ChallengeBook.read(yaml, warnings);
        assertEquals(List.of(), warnings);
        assertTrue(book.challenges().size() >= 6);
        assertEquals(LocalTime.MIDNIGHT, book.resetAt());
        assertEquals(ChallengeBook.Reset.WEEKLY, book.challenge("ferreiro").reset());
        assertEquals(3, book.challenge("cacador").deliver().size());
    }

    @Test
    void comesBackAtTheNextReset() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("reinicio", "6:30");
        yaml.set("desafios.a.entregar.COBBLESTONE", 1);
        yaml.set("desafios.b.entregar.COBBLESTONE", 1);
        yaml.set("desafios.b.recarga", "semanal");
        yaml.set("desafios.c.entregar.COBBLESTONE", 1);
        yaml.set("desafios.c.recarga", "12h");
        yaml.set("desafios.d.entregar.COBBLESTONE", 1);
        yaml.set("desafios.d.recarga", "nunca");
        List<String> warnings = new ArrayList<>();
        ChallengeBook book = ChallengeBook.read(yaml, warnings);
        assertEquals(1, warnings.size(), "the bad 'recarga' is reported: " + warnings);
        assertEquals(ChallengeBook.Reset.DAILY, book.challenge("d").reset());
        ChallengeBook.Challenge daily = book.challenge("a");
        ChallengeBook.Challenge weekly = book.challenge("b");
        ChallengeBook.Challenge hours = book.challenge("c");
        assertEquals(0, book.availableAt(daily, 0), "never done: open now");
        // Wednesday 2026-12-02.
        assertEquals(at(2026, 12, 2, 6, 30), book.availableAt(daily, at(2026, 12, 2, 3, 0)), "same day, later");
        assertEquals(at(2026, 12, 3, 6, 30), book.availableAt(daily, at(2026, 12, 2, 6, 30)), "at the reset: tomorrow");
        assertEquals(at(2026, 12, 3, 6, 30), book.availableAt(daily, at(2026, 12, 2, 23, 0)));
        assertEquals(at(2026, 12, 7, 6, 30), book.availableAt(weekly, at(2026, 12, 2, 10, 0)), "next Monday");
        assertEquals(at(2026, 12, 14, 6, 30), book.availableAt(weekly, at(2026, 12, 7, 7, 0)), "Monday after the reset");
        assertEquals(at(2026, 12, 7, 6, 30), book.availableAt(weekly, at(2026, 12, 7, 5, 0)), "Monday before it");
        assertEquals(at(2026, 12, 2, 22, 0), book.availableAt(hours, at(2026, 12, 2, 10, 0)));
    }
}
