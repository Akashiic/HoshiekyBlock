package com.akashic.hoshiekyblock.mission;

import java.time.DayOfWeek;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.bukkit.configuration.ConfigurationSection;

/**
 * {@code desafios.yml}: challenges the island can do again and again. Each asks for items like a mission, opens after a
 * mission stage, and comes back every day, every week or some hours after it was done. Mistakes are reported in the
 * warnings and skip the bad entry. Pure apart from {@link org.bukkit.Material} lookups.
 */
public final class ChallengeBook {

    /** When a challenge done comes back. */
    public enum Reset { DAILY, WEEKLY, HOURS }

    /**
     * {@code stage}: the mission stage the island must have finished (0: from the start). {@code hours}: for
     * {@link Reset#HOURS}. {@code limit}: how many times in all (0: no limit).
     */
    public record Challenge(String id, String name, String description, int stage, List<MissionBook.Amount> deliver,
        MissionBook.Reward reward, Reset reset, int hours, int limit) {
        public Challenge {
            deliver = List.copyOf(deliver);
        }
    }

    private final List<Challenge> challenges;
    private final Map<String, Challenge> byId = new LinkedHashMap<>();
    private final LocalTime resetAt;
    private final ZoneId zone;

    public ChallengeBook(List<Challenge> challenges, LocalTime resetAt, ZoneId zone) {
        this.challenges = List.copyOf(challenges);
        this.resetAt = resetAt;
        this.zone = zone;
        for (Challenge challenge : this.challenges) {
            byId.put(challenge.id(), challenge);
        }
    }

    public static ChallengeBook empty() {
        return new ChallengeBook(List.of(), LocalTime.MIDNIGHT, ZoneId.of("America/Sao_Paulo"));
    }

    public static ChallengeBook read(ConfigurationSection root, List<String> warnings) {
        LocalTime resetAt = LocalTime.MIDNIGHT;
        String time = root.getString("reinicio", "00:00").trim();
        try {
            resetAt = LocalTime.parse(time.length() == 4 ? "0" + time : time);
        } catch (DateTimeException e) {
            warnings.add("desafios.yml: reinicio '" + time + "' não é uma hora (use 00:00); usando 00:00");
        }
        ZoneId zone = ZoneId.of("America/Sao_Paulo");
        String zoneName = root.getString("fuso", "America/Sao_Paulo").trim();
        try {
            zone = ZoneId.of(zoneName);
        } catch (DateTimeException e) {
            warnings.add("desafios.yml: fuso '" + zoneName + "' desconhecido (ex.: America/Sao_Paulo); usando o de "
                + "Brasília");
        }
        List<Challenge> out = new ArrayList<>();
        ConfigurationSection section = root.getConfigurationSection("desafios");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                String where = "desafios.yml: desafios." + id;
                ConfigurationSection c = section.getConfigurationSection(id);
                if (c == null) {
                    warnings.add(where + ": precisa de nome, entregar e recompensa");
                    continue;
                }
                List<MissionBook.Amount> deliver = MissionBook.amounts(c.getConfigurationSection("entregar"),
                    ItemKey.ANY_DATA, where + ".entregar", warnings);
                if (deliver.isEmpty()) {
                    warnings.add(where + ": sem nada em 'entregar'; desafio ignorado");
                    continue;
                }
                String reset = c.getString("recarga", "diario").trim().toLowerCase(Locale.ROOT);
                Reset kind;
                int hours = 0;
                if (reset.startsWith("diari") || reset.startsWith("diári")) {
                    kind = Reset.DAILY;
                } else if (reset.startsWith("semana")) {
                    kind = Reset.WEEKLY;
                } else {
                    kind = Reset.HOURS;
                    try {
                        hours = Integer.parseInt(reset.endsWith("h") ? reset.substring(0, reset.length() - 1).trim()
                            : reset);
                    } catch (NumberFormatException e) {
                        hours = 0;
                    }
                    if (hours < 1) {
                        warnings.add(where + ".recarga: use diario, semanal ou horas (ex.: 12h); usando diario");
                        kind = Reset.DAILY;
                    }
                }
                out.add(new Challenge(id, c.getString("nome", id), c.getString("descricao", ""),
                    Math.max(0, c.getInt("etapa", 0)), deliver,
                    MissionBook.readReward(c.getConfigurationSection("recompensa"), where, warnings), kind, hours,
                    Math.max(0, c.getInt("limite", 0))));
            }
        }
        return new ChallengeBook(out, resetAt, zone);
    }

    public List<Challenge> challenges() {
        return challenges;
    }

    public Challenge challenge(String id) {
        return byId.get(id);
    }

    /** The time of day daily and weekly challenges come back. */
    public LocalTime resetAt() {
        return resetAt;
    }

    /**
     * When a challenge last done at {@code last} (epoch millis) can be done again: the next reset time for daily ones,
     * the next Monday at that time for weekly ones, {@code hours} later for the others. 0 if never done.
     */
    public long availableAt(Challenge challenge, long last) {
        if (last <= 0) {
            return 0;
        }
        if (challenge.reset() == Reset.HOURS) {
            return last + challenge.hours() * 3_600_000L;
        }
        ZonedDateTime done = Instant.ofEpochMilli(last).atZone(zone);
        ZonedDateTime next;
        if (challenge.reset() == Reset.DAILY) {
            next = done.toLocalDate().atTime(resetAt).atZone(zone);
            if (!next.isAfter(done)) {
                next = next.plusDays(1);
            }
        } else {
            next = done.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).atTime(resetAt)
                .atZone(zone);
            if (!next.isAfter(done)) {
                next = next.plusWeeks(1);
            }
        }
        return next.toInstant().toEpochMilli();
    }
}
