package com.akashic.hoshiekyblock.island;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import com.akashic.hoshiekyblock.world.Dimension;

/** An island to and from its YAML file. */
public final class IslandCodec {

    /** Format of the files; raised when a field changes meaning. */
    public static final int FORMAT = 1;

    private IslandCodec() {}

    public static String encode(Island island) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("formato", FORMAT);
        yaml.set("id", island.id().toString());
        yaml.set("indice", island.index());
        yaml.set("celula.x", island.cell().x());
        yaml.set("celula.z", island.cell().z());
        yaml.set("criada-em", island.createdAt());
        yaml.set("dono.uuid", island.owner().toString());
        yaml.set("dono.nome", island.ownerName());
        yaml.createSection("membros");
        for (Map.Entry<UUID, String> member : island.members().entrySet()) {
            yaml.set("membros." + member.getKey(), member.getValue());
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
        List<String> built = new ArrayList<>();
        for (Dimension dimension : island.builtDimensions()) {
            built.add(dimension.key());
        }
        yaml.set("dimensoes.construidas", built);
        return yaml.saveToString();
    }

    public static Island decode(String text) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(text);
        } catch (Exception e) {
            throw new IllegalArgumentException("YAML inválido: " + e.getMessage(), e);
        }
        int format = yaml.getInt("formato", 0);
        if (format != FORMAT) {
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
        Island island = new Island(id, index, owner, ownerName, home, yaml.getLong("criada-em"));
        if (yaml.contains("celula.x") && (yaml.getInt("celula.x") != island.cell().x()
            || yaml.getInt("celula.z") != island.cell().z())) {
            throw new IllegalArgumentException("a célula gravada não corresponde ao índice " + index);
        }
        island.setLocked(yaml.getBoolean("visitas-trancadas", false));
        island.setGeneratorLevel(Math.max(1, yaml.getInt("gerador.nivel", 1)));
        for (String mission : yaml.getStringList("missoes.feitas")) {
            island.completeMission(mission);
        }
        for (String key : yaml.getStringList("dimensoes.construidas")) {
            Dimension dimension = Dimension.byKey(key);
            if (dimension != null) {
                island.markBuilt(dimension);
            }
        }
        ConfigurationSection members = yaml.getConfigurationSection("membros");
        if (members != null) {
            for (String key : members.getKeys(false)) {
                UUID member;
                try {
                    member = UUID.fromString(key);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("membro com UUID inválido: " + key, e);
                }
                island.putMember(member, members.getString(key, "?"));
            }
        }
        return island;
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
