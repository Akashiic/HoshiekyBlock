package com.akashic.hoshiekyblock.island;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import com.akashic.hoshiekyblock.grid.GridPosition;
import com.akashic.hoshiekyblock.grid.SpiralGrid;
import com.akashic.hoshiekyblock.world.Dimension;

/**
 * An island to and from its YAML file.
 *
 * <p>Format 1 (up to 0.2.0) saved the island's grid cell, whose center depended on {@code ilhas.distancia}; it is
 * read with the spacing and height kept in {@code dados/grade.yml} ({@link Legacy}) and its members become helpers.
 * Format 2 saves the center itself, so changing the spacing only affects new islands.
 */
public final class IslandCodec {

    /** Format of the files; raised when a field changes meaning. */
    public static final int FORMAT = 2;

    /** The grid format-1 files were laid on: their center is {@code cell * spacing}, at {@code height}. */
    public record Legacy(int spacing, int height) {}

    /** A read island, and whether it came from an older format (it should be saved again). */
    public record Decoded(Island island, boolean upgraded, List<UUID> oldMembers) {}

    private IslandCodec() {}

    public static String encode(Island island) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("formato", FORMAT);
        yaml.set("id", island.id().toString());
        yaml.set("indice", island.index());
        yaml.set("centro.x", island.centerX());
        yaml.set("centro.y", island.centerY());
        yaml.set("centro.z", island.centerZ());
        yaml.set("criada-em", island.createdAt());
        yaml.set("dono.uuid", island.owner().toString());
        yaml.set("dono.nome", island.ownerName());
        yaml.createSection("time");
        for (Map.Entry<UUID, String> member : island.team().entrySet()) {
            yaml.set("time." + member.getKey(), member.getValue());
        }
        yaml.createSection("ajudantes");
        for (Map.Entry<UUID, String> helper : island.helpers().entrySet()) {
            yaml.set("ajudantes." + helper.getKey(), helper.getValue());
        }
        HomePoint home = island.home();
        yaml.set("casa.x", home.x());
        yaml.set("casa.y", home.y());
        yaml.set("casa.z", home.z());
        yaml.set("casa.yaw", (double) home.yaw());
        yaml.set("casa.pitch", (double) home.pitch());
        yaml.set("visitas-trancadas", island.locked());
        yaml.set("gerador.nivel", island.generatorLevel());
        yaml.set("missoes.feitas", new ArrayList<>(island.missionsDone()));
        if (island.levelAt() > 0) {
            yaml.set("nivel.pontos", island.levelPoints());
            yaml.set("nivel.calculado-em", island.levelAt());
        }
        if (island.biome() != null) {
            yaml.set("bioma.tipo", island.biome());
            yaml.set("bioma.mudado-em", island.biomeAt());
        }
        for (Map.Entry<String, Island.ChallengeRecord> c : island.challenges().entrySet()) {
            yaml.set("desafios." + c.getKey() + ".vezes", c.getValue().times());
            yaml.set("desafios." + c.getKey() + ".ultima", c.getValue().last());
        }
        List<String> built = new ArrayList<>();
        for (Dimension dimension : island.builtDimensions()) {
            built.add(dimension.key());
        }
        yaml.set("dimensoes.construidas", built);
        return yaml.saveToString();
    }

    /** Reads a current-format file. */
    public static Island decode(String text) {
        return decode(text, null).island();
    }

    /** Reads a file of any format; {@code legacy} places format-1 islands (refused when it is {@code null}). */
    public static Decoded decode(String text, Legacy legacy) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(text);
        } catch (Exception e) {
            throw new IllegalArgumentException("YAML inválido: " + e.getMessage(), e);
        }
        int format = yaml.getInt("formato", 0);
        if (format != FORMAT && !(format == 1 && legacy != null)) {
            throw new IllegalArgumentException("formato " + format + " desconhecido (esperado " + FORMAT + ")");
        }
        UUID id = uuid(yaml, "id");
        long index = yaml.getLong("indice", -1);
        UUID owner = uuid(yaml, "dono.uuid");
        String ownerName = require(yaml, "dono.nome");
        if (!yaml.isConfigurationSection("casa")) {
            throw new IllegalArgumentException("'casa' ausente");
        }
        HomePoint home = new HomePoint(yaml.getDouble("casa.x"), yaml.getDouble("casa.y"), yaml.getDouble("casa.z"),
            (float) yaml.getDouble("casa.yaw"), (float) yaml.getDouble("casa.pitch"));
        int x;
        int y;
        int z;
        if (format == 1) {
            GridPosition cell = SpiralGrid.position(index);
            if (yaml.contains("celula.x") && (yaml.getInt("celula.x") != cell.x()
                || yaml.getInt("celula.z") != cell.z())) {
                throw new IllegalArgumentException("a célula gravada não corresponde ao índice " + index);
            }
            x = Math.multiplyExact(cell.x(), legacy.spacing());
            y = legacy.height();
            z = Math.multiplyExact(cell.z(), legacy.spacing());
        } else {
            if (!yaml.isConfigurationSection("centro")) {
                throw new IllegalArgumentException("'centro' ausente");
            }
            x = yaml.getInt("centro.x");
            y = yaml.getInt("centro.y");
            z = yaml.getInt("centro.z");
        }
        Island island = new Island(id, index, x, y, z, owner, ownerName, home, yaml.getLong("criada-em"));
        island.setLocked(yaml.getBoolean("visitas-trancadas", false));
        island.setGeneratorLevel(Math.max(1, yaml.getInt("gerador.nivel", 1)));
        island.setLevel(yaml.getLong("nivel.pontos"), yaml.getLong("nivel.calculado-em"));
        for (String mission : yaml.getStringList("missoes.feitas")) {
            island.completeMission(mission);
        }
        island.setBiome(yaml.getString("bioma.tipo"), yaml.getLong("bioma.mudado-em"));
        ConfigurationSection challenges = yaml.getConfigurationSection("desafios");
        if (challenges != null) {
            for (String key : challenges.getKeys(false)) {
                island.putChallenge(key, challenges.getInt(key + ".vezes"), challenges.getLong(key + ".ultima"));
            }
        }
        for (String key : yaml.getStringList("dimensoes.construidas")) {
            Dimension dimension = Dimension.byKey(key);
            if (dimension != null) {
                island.markBuilt(dimension);
            }
        }
        List<UUID> oldMembers = new ArrayList<>();
        if (format == 1) {
            // Old members could only build (and saw the island's missions): they become helpers; the plugin may
            // promote some to the team (HoshiekyBlockPlugin#promoteOldMembers).
            players(yaml, "membros", (player, name) -> {
                island.putHelper(player, name);
                oldMembers.add(player);
            });
        } else {
            players(yaml, "time", island::putTeam);
            players(yaml, "ajudantes", (player, name) -> {
                if (!island.inTeam(player)) {
                    island.putHelper(player, name);
                }
            });
        }
        return new Decoded(island, format != FORMAT, oldMembers);
    }

    private static void players(YamlConfiguration yaml, String path, BiConsumer<UUID, String> into) {
        ConfigurationSection section = yaml.getConfigurationSection(path);
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            UUID player;
            try {
                player = UUID.fromString(key);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("jogador com UUID inválido em '" + path + "': " + key, e);
            }
            into.accept(player, section.getString(key, "?"));
        }
    }

    private static UUID uuid(YamlConfiguration yaml, String path) {
        String value = require(yaml, path);
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("'" + path + "' não é um UUID: " + value, e);
        }
    }

    private static String require(YamlConfiguration yaml, String path) {
        String value = yaml.getString(path);
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("'" + path + "' ausente");
        }
        return value;
    }
}
