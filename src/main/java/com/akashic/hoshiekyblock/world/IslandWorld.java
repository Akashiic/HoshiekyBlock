package com.akashic.hoshiekyblock.world;

import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;

/**
 * Creates or loads the void world the islands live in, and hands it to Multiverse-Core when it is installed.
 */
public final class IslandWorld {

    private final Logger logger;
    private final String name;
    private final VoidGenerator generator;
    private World world;

    public IslandWorld(Plugin plugin, String name, String biomeName, int spawnHeight) {
        this.logger = plugin.getLogger();
        this.name = name;
        this.generator = new VoidGenerator(parseBiome(biomeName, logger), spawnHeight);
    }

    public VoidGenerator generator() {
        return generator;
    }

    public String name() {
        return name;
    }

    /** The loaded world; {@code null} before {@link #load()} succeeded. */
    public World world() {
        return world;
    }

    /** Loads the world, creating it on the first run. */
    public World load(int spawnHeight) {
        World existing = Bukkit.getWorld(name);
        if (existing != null) {
            world = existing;
            if (!(existing.getGenerator() instanceof VoidGenerator)) {
                logger.warning("O mundo '" + name + "' já estava carregado com outro gerador ("
                    + (existing.getGenerator() == null ? "padrão" : existing.getGenerator().getClass().getName())
                    + "); chunks novos dele não serão vazios. Use o gerador HoshiekyBlock no Multiverse/bukkit.yml.");
            }
        } else {
            logger.info("Carregando o mundo das ilhas '" + name + "'...");
            world = new WorldCreator(name)
                .environment(World.Environment.NORMAL)
                .type(WorldType.FLAT)
                .generateStructures(false)
                .generator(generator)
                .createWorld();
        }
        if (world == null) {
            throw new IllegalStateException("o servidor não criou o mundo '" + name + "'");
        }
        world.setKeepSpawnInMemory(false);
        world.setSpawnLocation(0, spawnHeight, 0);
        // One block of bedrock under the world spawn (cell 0, never an island): whoever is sent to the spawn of
        // this world (Multiverse, /spawn of other plugins) lands on it instead of falling into the void.
        Block floor = world.getBlockAt(0, spawnHeight - 1, 0);
        if (floor.getType() == Material.AIR) {
            floor.setType(Material.BEDROCK);
        }
        return world;
    }

    /** Registers the world in Multiverse-Core, if it is enabled; never fails the plugin. */
    public void registerInMultiverse(String generatorId) {
        Plugin multiverse = Bukkit.getPluginManager().getPlugin("Multiverse-Core");
        if (multiverse == null || !multiverse.isEnabled() || world == null) {
            return;
        }
        try {
            if (MultiverseBridge.register(multiverse, world, generatorId)) {
                logger.info("Mundo '" + name + "' registrado no Multiverse-Core (gerador " + generatorId + ").");
            } else {
                logger.warning("O Multiverse-Core recusou o mundo '" + name + "'. Importe à mão: /mv import " + name
                    + " normal -g " + generatorId);
            }
        } catch (LinkageError | RuntimeException e) {
            logger.log(Level.WARNING, "Não foi possível registrar '" + name + "' no Multiverse-Core (versão "
                + multiverse.getDescription().getVersion() + "). Importe à mão: /mv import " + name + " normal -g "
                + generatorId, e);
        }
    }

    private static Biome parseBiome(String name, Logger logger) {
        if (name == null || name.isEmpty() || name.equalsIgnoreCase("nenhum")) {
            return null;
        }
        try {
            return Biome.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            logger.warning("Bioma '" + name + "' desconhecido; usando PLAINS.");
            return Biome.PLAINS;
        }
    }
}
