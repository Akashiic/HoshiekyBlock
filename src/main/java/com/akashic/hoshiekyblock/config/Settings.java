package com.akashic.hoshiekyblock.config;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.configuration.ConfigurationSection;

import com.akashic.hoshiekyblock.generator.GeneratorTable;
import com.akashic.hoshiekyblock.world.Dimension;

/**
 * {@code config.yml}, read once per load. Values out of range are clamped and reported in {@link #warnings()}, so a
 * typo never stops the plugin.
 */
public record Settings(
    String worldName,
    String biome,
    boolean registerInMultiverse,
    int islandHeight,
    int islandSpacing,
    int protectionRadius,
    String blueprint,
    int memberLimit,
    int warmupSeconds,
    boolean cancelOnMove,
    int creationTicks,
    int inviteSeconds,
    boolean respawnOnIsland,
    String spawnWorld,
    Effects effects,
    Obsidian obsidian,
    Generator generator,
    Dimensions dimensions,
    List<String> warnings) {

    /** Which visual and sound effects are on. */
    public record Effects(boolean particles, boolean sounds, boolean titles, boolean actionBar, boolean bossBar,
        boolean kunftig, boolean islandEnterNotice) {}

    /** Lava turned to obsidian: an empty bucket takes it back, and a hologram (Kunftig) says so. */
    public record Obsidian(boolean bucketScoop, boolean hologram, int hologramSeconds) {}

    /** The cobblestone generator: on or off, and what it makes at each level. */
    public record Generator(boolean enabled, GeneratorTable table) {}

    /**
     * One dimension of the islands: on or off (only read at startup, the world is created then), the model of the
     * island built there, and the mission stage that opens it (0: open from the start).
     */
    public record DimensionSettings(boolean enabled, String blueprint, int stage) {}

    /** The nether and the end of the islands. */
    public record Dimensions(DimensionSettings nether, DimensionSettings end) {
        public DimensionSettings of(Dimension dimension) {
            return switch (dimension) {
                case NETHER -> nether;
                case END -> end;
            };
        }
    }

    public Settings {
        warnings = List.copyOf(warnings);
    }

    public static Settings read(ConfigurationSection c) {
        List<String> warnings = new ArrayList<>();
        String world = c.getString("mundo.nome", "hoshieky_ilhas").trim();
        if (!world.matches("[A-Za-z0-9_\\-]{1,32}")) {
            warnings.add("mundo.nome '" + world + "' inválido (use letras, números, _ ou -); usando hoshieky_ilhas");
            world = "hoshieky_ilhas";
        }
        Effects effects = new Effects(
            c.getBoolean("efeitos.particulas", true),
            c.getBoolean("efeitos.sons", true),
            c.getBoolean("efeitos.titulos", true),
            c.getBoolean("efeitos.actionbar", true),
            c.getBoolean("efeitos.bossbar", true),
            c.getBoolean("efeitos.kunftig", true),
            c.getBoolean("efeitos.aviso-ao-entrar-em-ilha", true));
        return new Settings(
            world,
            c.getString("mundo.bioma", "PLAINS").trim(),
            c.getBoolean("mundo.registrar-no-multiverse", true),
            clamp(warnings, "ilhas.altura", c.getInt("ilhas.altura", 100), 16, 240),
            c.getInt("ilhas.distancia", 400),
            c.getInt("ilhas.raio-protecao", 75),
            c.getString("ilhas.modelo", "padrao").trim(),
            clamp(warnings, "ilhas.limite-membros", c.getInt("ilhas.limite-membros", 4), 0, 100),
            clamp(warnings, "teleporte.espera-segundos", c.getInt("teleporte.espera-segundos", 3), 0, 30),
            c.getBoolean("teleporte.cancelar-ao-mover", true),
            clamp(warnings, "criacao.duracao-ticks", c.getInt("criacao.duracao-ticks", 60), 1, 400),
            clamp(warnings, "convites.expiracao-segundos", c.getInt("convites.expiracao-segundos", 60), 10, 600),
            c.getBoolean("renascer-na-ilha", true),
            c.getString("spawn.mundo", "").trim(),
            effects,
            new Obsidian(
                c.getBoolean("obsidiana.balde-devolve-lava", true),
                c.getBoolean("obsidiana.holograma", true),
                clamp(warnings, "obsidiana.holograma-segundos", c.getInt("obsidiana.holograma-segundos", 30), 5,
                    600)),
            new Generator(c.getBoolean("gerador.ativo", true),
                GeneratorTable.read(c.getConfigurationSection("gerador.niveis"), warnings)),
            new Dimensions(dimension(c, warnings, Dimension.NETHER, 2), dimension(c, warnings, Dimension.END, 4)),
            warnings);
    }

    private static DimensionSettings dimension(ConfigurationSection c, List<String> warnings, Dimension dimension,
        int defaultStage) {
        String path = "dimensoes." + dimension.key();
        String model = c.getString(path + ".modelo", dimension.key()).trim();
        if (!model.matches("[A-Za-z0-9_\\-]{1,64}")) {
            warnings.add(path + ".modelo '" + model + "' inválido; usando " + dimension.key());
            model = dimension.key();
        }
        return new DimensionSettings(c.getBoolean(path + ".ativo", true), model,
            clamp(warnings, path + ".etapa", c.getInt(path + ".etapa", defaultStage), 0, 1000));
    }

    private static int clamp(List<String> warnings, String path, int value, int min, int max) {
        if (value < min || value > max) {
            int fixed = Math.max(min, Math.min(max, value));
            warnings.add(path + " = " + value + " fora de [" + min + ", " + max + "]; usando " + fixed);
            return fixed;
        }
        return value;
    }
}
