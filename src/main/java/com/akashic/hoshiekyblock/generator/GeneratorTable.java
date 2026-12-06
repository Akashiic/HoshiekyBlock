package com.akashic.hoshiekyblock.generator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

/**
 * What a cobblestone generator makes at each level: chances, in percent, of a block coming out in place of the
 * cobblestone (or stone). Read from {@code gerador.niveis} in {@code config.yml}; a level that is not listed uses
 * the highest listed level below it. Pure apart from {@link Material} lookups.
 */
public final class GeneratorTable {

    /** A block the generator can make. {@code data} is the 1.7.10 metadata (0 for most ores). */
    public record Block(Material material, int data) {

        /** {@code IRON_ORE}, {@code IRON_ORE:0}, a numeric id ({@code 15}) or {@code id:data} (mod ores). */
        @SuppressWarnings("deprecation") // Numeric ids: modded ores on 1.7.10 are often only known by id.
        static Block parse(String text) {
            String[] parts = text.trim().split(":", 2);
            Material material;
            try {
                material = Material.getMaterial(Integer.parseInt(parts[0].trim()));
            } catch (NumberFormatException e) {
                material = byName(parts[0].trim().toUpperCase(Locale.ROOT));
            }
            if (material == null || !material.isBlock()) {
                throw new IllegalArgumentException("'" + text + "' não é um bloco conhecido");
            }
            int data = 0;
            if (parts.length == 2) {
                try {
                    data = Integer.parseInt(parts[1].trim());
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("'" + text + "': o data depois de ':' precisa ser um número", e);
                }
                if (data < 0 || data > 15) {
                    throw new IllegalArgumentException("'" + text + "': o data vai de 0 a 15");
                }
            }
            return new Block(material, data);
        }

        /** The enum constant, else Crucible's lookup (which also knows mod blocks; it needs the server to run). */
        private static Material byName(String name) {
            try {
                return Material.valueOf(name);
            } catch (IllegalArgumentException e) {
                try {
                    return Material.matchMaterial(name);
                } catch (LinkageError outsideTheServer) {
                    return null;
                }
            }
        }

        /** Key of the block's name in {@code mensagens.yml} ({@code gerador.nomes.<key>}). */
        public String key() {
            return data == 0 ? material.name() : material.name() + "_" + data;
        }
    }

    /** One possible result and its chance, in percent. */
    public record Drop(Block block, double chance) {}

    /** At or below this chance (percent) a block is rare: the team hears and sees it. */
    public static final double RARE_CHANCE = 0.5;

    private final NavigableMap<Integer, List<Drop>> levels;

    public GeneratorTable(NavigableMap<Integer, List<Drop>> levels) {
        if (levels.isEmpty()) {
            throw new IllegalArgumentException("nenhum nível");
        }
        TreeMap<Integer, List<Drop>> copy = new TreeMap<>();
        levels.forEach((level, drops) -> copy.put(level, List.copyOf(drops)));
        this.levels = copy;
    }

    /** Reads {@code niveis}; problems go to {@code warnings} and the bad entries are skipped. */
    public static GeneratorTable read(ConfigurationSection section, List<String> warnings) {
        TreeMap<Integer, List<Drop>> levels = new TreeMap<>();
        if (section != null) {
            for (String key : section.getKeys(false)) {
                int level;
                try {
                    level = Integer.parseInt(key.trim());
                } catch (NumberFormatException e) {
                    warnings.add("gerador.niveis: '" + key + "' não é um número de nível");
                    continue;
                }
                if (level < 1) {
                    warnings.add("gerador.niveis: o nível " + level + " precisa ser 1 ou mais");
                    continue;
                }
                ConfigurationSection drops = section.getConfigurationSection(key);
                levels.put(level, drops == null ? List.of() : readLevel(level, drops.getValues(false), warnings));
            }
        }
        if (levels.isEmpty()) {
            warnings.add("gerador.niveis vazio; o gerador só faz pedregulho");
            levels.put(1, List.of());
        }
        return new GeneratorTable(levels);
    }

    private static List<Drop> readLevel(int level, Map<String, Object> values, List<String> warnings) {
        List<Drop> drops = new ArrayList<>();
        double total = 0;
        for (Map.Entry<String, Object> e : values.entrySet()) {
            String where = "gerador.niveis." + level + "." + e.getKey();
            if (!(e.getValue() instanceof Number number) || number.doubleValue() <= 0) {
                warnings.add(where + ": a chance precisa ser um número maior que 0");
                continue;
            }
            try {
                drops.add(new Drop(Block.parse(e.getKey()), number.doubleValue()));
                total += number.doubleValue();
            } catch (IllegalArgumentException ex) {
                warnings.add(where + ": " + ex.getMessage());
            }
        }
        if (total > 100) {
            warnings.add("gerador.niveis." + level + ": as chances somam " + total + "%; reduzidas para somar 100%");
            double scale = 100 / total;
            drops.replaceAll(d -> new Drop(d.block(), d.chance() * scale));
        }
        return drops;
    }

    /** The highest configured level (missions stop raising the generator here). */
    public int maxLevel() {
        return levels.lastKey();
    }

    /** What the generator makes at {@code level}. */
    public List<Drop> drops(int level) {
        Map.Entry<Integer, List<Drop>> entry = levels.floorEntry(level);
        return entry == null ? levels.firstEntry().getValue() : entry.getValue();
    }

    /**
     * The block that comes out at {@code level} for a roll in {@code [0, 100)}, or {@code null} to keep the
     * cobblestone.
     */
    public Drop roll(int level, double percent) {
        double upTo = 0;
        for (Drop drop : drops(level)) {
            upTo += drop.chance();
            if (percent < upTo) {
                return drop;
            }
        }
        return null;
    }
}
