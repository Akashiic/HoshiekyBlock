package com.akashic.hoshiekyblock.world;

import java.util.Locale;

import org.bukkit.World;
import org.bukkit.block.Biome;

/**
 * The extra dimensions an island can have, each a void world of its own inside the island world's folder
 * ({@code <mundo>/dimensions/nether}, {@code <mundo>/dimensions/the_end}). Every island has its piece of them at the
 * same x/z as in the island world, built the first time someone goes there.
 */
public enum Dimension {
    NETHER("nether", "nether", World.Environment.NETHER, Biome.HELL),
    END("end", "the_end", World.Environment.THE_END, Biome.SKY);

    private final String key;
    private final String folder;
    private final World.Environment environment;
    private final Biome biome;

    Dimension(String key, String folder, World.Environment environment, Biome biome) {
        this.key = key;
        this.folder = folder;
        this.environment = environment;
        this.biome = biome;
    }

    /** Its name in {@code config.yml}, {@code mensagens.yml} and the island files: {@code nether}, {@code end}. */
    public String key() {
        return key;
    }

    /** The world's name: Bukkit creates it in a folder under the island world's own. */
    public String worldName(String islandWorld) {
        return islandWorld + "/dimensions/" + folder;
    }

    public World.Environment environment() {
        return environment;
    }

    public Biome biome() {
        return biome;
    }

    /** By its {@link #key()}, any case; {@code null} if none. */
    public static Dimension byKey(String key) {
        for (Dimension d : values()) {
            if (d.key.equals(key.toLowerCase(Locale.ROOT))) {
                return d;
            }
        }
        return null;
    }
}
