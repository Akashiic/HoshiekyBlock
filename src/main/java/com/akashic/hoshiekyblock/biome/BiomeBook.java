package com.akashic.hoshiekyblock.biome;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.bukkit.block.Biome;
import org.bukkit.configuration.ConfigurationSection;

import com.akashic.hoshiekyblock.mission.ItemKey;
import com.akashic.hoshiekyblock.mission.MissionBook;

/**
 * {@code biomas.yml}: the biomes an island's owner may pick, each opening at a mission stage and maybe costing items.
 * Mistakes are reported in the warnings and skip the bad entry.
 */
public final class BiomeBook {

    /** {@code color}: of the particles when the island changes to it (0xRRGGBB). */
    public record Option(String id, Biome biome, String name, String description, int stage,
        List<MissionBook.Amount> cost, int color) {
        public Option {
            cost = List.copyOf(cost);
        }
    }

    private final List<Option> options;
    private final Map<String, Option> byId = new LinkedHashMap<>();
    private final int cooldownMinutes;

    public BiomeBook(List<Option> options, int cooldownMinutes) {
        this.options = List.copyOf(options);
        this.cooldownMinutes = cooldownMinutes;
        for (Option option : this.options) {
            byId.put(option.id(), option);
        }
    }

    public static BiomeBook empty() {
        return new BiomeBook(List.of(), 10);
    }

    public static BiomeBook read(ConfigurationSection root, List<String> warnings) {
        List<Option> out = new ArrayList<>();
        ConfigurationSection section = root.getConfigurationSection("biomas");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                String where = "biomas.yml: biomas." + id;
                ConfigurationSection b = section.getConfigurationSection(id);
                if (b == null) {
                    warnings.add(where + ": precisa de bioma e nome");
                    continue;
                }
                String name = b.getString("bioma", "").trim().toUpperCase(Locale.ROOT);
                Biome biome;
                try {
                    biome = Biome.valueOf(name);
                } catch (IllegalArgumentException e) {
                    warnings.add(where + ".bioma: '" + name + "' não é um bioma do Bukkit (ex.: FOREST); ignorado");
                    continue;
                }
                if (biome == Biome.HELL || biome == Biome.SKY) {
                    warnings.add(where + ".bioma: " + name + " é do Nether/End e não serve na ilha; ignorado");
                    continue;
                }
                int color = 0x7CBD6B;
                String hex = b.getString("cor", "").trim();
                if (!hex.isEmpty()) {
                    try {
                        color = Integer.parseInt(hex.startsWith("#") ? hex.substring(1) : hex, 16) & 0xFFFFFF;
                    } catch (NumberFormatException e) {
                        warnings.add(where + ".cor: '" + hex + "' não é uma cor (ex.: \"#55AA33\")");
                    }
                }
                List<MissionBook.Amount> cost = new ArrayList<>();
                ConfigurationSection c = b.getConfigurationSection("custo");
                if (c != null) {
                    for (Map.Entry<String, Object> e : c.getValues(false).entrySet()) {
                        if (!(e.getValue() instanceof Number n) || n.intValue() < 1) {
                            warnings.add(where + ".custo." + e.getKey() + ": a quantidade precisa ser 1 ou mais");
                            continue;
                        }
                        try {
                            cost.add(new MissionBook.Amount(ItemKey.parse(e.getKey(), ItemKey.ANY_DATA), n.intValue()));
                        } catch (IllegalArgumentException ex) {
                            warnings.add(where + ".custo." + e.getKey() + ": " + ex.getMessage());
                        }
                    }
                }
                out.add(new Option(id, biome, b.getString("nome", id), b.getString("descricao", ""),
                    Math.max(0, b.getInt("etapa", 0)), cost, color));
            }
        }
        return new BiomeBook(out, Math.max(0, root.getInt("recarga-minutos", 10)));
    }

    public List<Option> options() {
        return options;
    }

    public Option option(String id) {
        return byId.get(id);
    }

    /** The first option for this biome, or null. */
    public Option of(Biome biome) {
        for (Option option : options) {
            if (option.biome() == biome) {
                return option;
            }
        }
        return null;
    }

    /** Minutes between two changes of the same island. */
    public int cooldownMinutes() {
        return cooldownMinutes;
    }
}
