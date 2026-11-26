package com.akashic.hoshiekyblock.world;

import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;

/**
 * The island world: nothing but air. Implements {@code generateBlockSections}, not the legacy {@code byte[]
 * generate}, which Crucible with EndlessIDs does not call; every section is left {@code null} (empty). The biome is
 * set on every column so grass and leaves have the same color on every island.
 */
public final class VoidGenerator extends ChunkGenerator {

    private final Biome biome;
    private final int spawnHeight;

    public VoidGenerator(Biome biome, int spawnHeight) {
        this.biome = biome;
        this.spawnHeight = spawnHeight;
    }

    // Deprecated in Bukkit for the short[][] variant, but it is the one Crucible calls with EndlessIDs (the same
    // choice as AkashicVoidGenerator in production).
    @Override
    @SuppressWarnings("deprecation")
    public byte[][] generateBlockSections(World world, Random random, int chunkX, int chunkZ, BiomeGrid biomes) {
        if (biome != null) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    biomes.setBiome(x, z, biome);
                }
            }
        }
        return new byte[world.getMaxHeight() >> 4][];
    }

    @Override
    public boolean canSpawn(World world, int x, int z) {
        return true;
    }

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        return Collections.emptyList();
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return new Location(world, 0.5, spawnHeight, 0.5);
    }
}
