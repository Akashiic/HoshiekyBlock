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
    private final World.Environment environment;
    private final VoidGenerator generator;
    private boolean created;
    /** The generator line is logged once (the world is loaded again each time Forge unloads it). */
    private boolean reported;
    private World world;
    private int spawnHeight;

    /** The island world itself. */
    public IslandWorld(Plugin plugin, String name, String biomeName, int spawnHeight) {
        this(plugin, name, World.Environment.NORMAL, parseBiome(biomeName, plugin.getLogger()), spawnHeight);
    }

    /** One of its dimensions ({@link Dimension}). */
    public IslandWorld(Plugin plugin, String islandWorld, Dimension dimension, int spawnHeight) {
        this(plugin, dimension.worldName(islandWorld), dimension.environment(), dimension.biome(), spawnHeight);
    }

    private IslandWorld(Plugin plugin, String name, World.Environment environment, Biome biome, int spawnHeight) {
        this.logger = plugin.getLogger();
        this.name = name;
        this.environment = environment;
        this.generator = new VoidGenerator(biome, spawnHeight);
    }

    public VoidGenerator generator() {
        return generator;
    }

    /** Whether the last {@link #load(int)} created the world: its folder had no level.dat (first run, or deleted). */
    public boolean created() {
        return created;
    }

    public String name() {
        return name;
    }

    /**
     * The loaded world; {@code null} before {@link #load(int)} succeeded. Forge unloads a nether or end world nobody
     * is in (its provider never keeps the spawn loaded); asked for again, it is loaded back from its own folder,
     * otherwise Crucible would make an empty "DIM&lt;id&gt;" world in its place.
     */
    public World world() {
        if (world != null && Bukkit.getWorld(name) == null) {
            try {
                load(spawnHeight);
            } catch (RuntimeException e) {
                logger.log(Level.WARNING, "Não foi possível carregar de novo o mundo '" + name + "'", e);
            }
        }
        return world;
    }

    /** Whether {@code other} is this world (compared by name: a world loaded again is another object). */
    public boolean is(World other) {
        return other != null && world != null && other.getName().equals(name);
    }

    /** Loads the world, creating it on the first run. */
    public World load(int spawnHeight) {
        this.spawnHeight = spawnHeight;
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
            created = !new java.io.File(Bukkit.getWorldContainer(), name + java.io.File.separator + "level.dat").isFile();
            // No structures: a void generator has no populators, and generateStructures(false) keeps fortresses,
            // villages and the rest out (in the nether and the end too).
            world = VanillaProvider.during(environment, name, logger, () -> new WorldCreator(name)
                .environment(environment)
                .type(WorldType.FLAT)
                .generateStructures(false)
                .generator(generator)
                .createWorld());
        }
        if (world == null) {
            throw new IllegalStateException("o servidor não criou o mundo '" + name + "'");
        }
        String generation = VanillaProvider.describe(world);
        if (generation != null && !VanillaProvider.usesPluginGenerator(generation)) {
            logger.warning("O mundo '" + name + "' não está com o gerador vazio do plugin (" + generation + "):"
                + " chunks novos dele vão nascer com terreno. Mande este log para quem cuida do plugin.");
        } else if (!reported && generation != null) {
            logger.info("Mundo '" + name + "': " + generation + ".");
        }
        reported = true;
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
        String importCommand = "/mv import " + name + " " + switch (environment) {
            case NETHER -> "nether";
            case THE_END -> "end";
            default -> "normal";
        } + " -g " + generatorId;
        try {
            if (MultiverseBridge.register(multiverse, world, generatorId)) {
                logger.info("Mundo '" + name + "' registrado no Multiverse-Core (gerador " + generatorId + ").");
            } else {
                logger.warning("O Multiverse-Core recusou o mundo '" + name + "'. Importe à mão: " + importCommand);
            }
        } catch (LinkageError | RuntimeException e) {
            logger.log(Level.WARNING, "Não foi possível registrar '" + name + "' no Multiverse-Core (versão "
                + multiverse.getDescription().getVersion() + "). Importe à mão: " + importCommand, e);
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
