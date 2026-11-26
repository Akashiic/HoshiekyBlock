package com.akashic.hoshiekyblock.blueprint;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Loads the island model named in {@code config.yml} from {@code modelos/}, checking that it fits the grid and the
 * world's height. When the server's file is broken, the error is logged and the model bundled in the jar is used,
 * so players can always create islands.
 */
public final class BlueprintLoader {

    /** The model bundled in the jar. */
    public static final String BUNDLED = "padrao";

    private BlueprintLoader() {}

    /**
     * @param folder      {@code plugins/HoshiekyBlock/modelos}
     * @param id          model to load
     * @param radius      protection radius: the model must fit inside it
     * @param height      island surface height
     * @param worldHeight build limit (exclusive)
     */
    public static ResolvedBlueprint load(Path folder, String id, int radius, int height, int worldHeight,
        Logger logger) {
        Path file = folder.resolve(id + ".yml");
        if (Files.isRegularFile(file)) {
            try {
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.loadFromString(Files.readString(file, StandardCharsets.UTF_8));
                ResolvedBlueprint blueprint = check(ResolvedBlueprint.resolve(BlueprintParser.parse(id, yaml)), radius,
                    height, worldHeight);
                logger.info("Modelo de ilha '" + blueprint.source().name() + "' (" + id + ".yml): "
                    + blueprint.blocks().size() + " blocos, " + blueprint.chestItems().size() + " itens no baú.");
                return blueprint;
            } catch (IOException | InvalidConfigurationException | RuntimeException e) {
                logger.log(Level.SEVERE, "O modelo " + file + " tem um erro: " + e.getMessage()
                    + ". Usando o modelo padrão embutido até que seja corrigido.", e instanceof RuntimeException ? null : e);
            }
        } else {
            logger.warning("O modelo '" + id + "' não existe em " + folder + "; usando o modelo padrão embutido.");
        }
        return bundled(radius, height, worldHeight);
    }

    /** The model inside the jar; a failure here is a bug of the plugin. */
    public static ResolvedBlueprint bundled(int radius, int height, int worldHeight) {
        try (InputStream in = BlueprintLoader.class.getResourceAsStream("/modelos/" + BUNDLED + ".yml")) {
            if (in == null) {
                throw new IllegalStateException("modelos/" + BUNDLED + ".yml ausente do jar");
            }
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            return check(ResolvedBlueprint.resolve(BlueprintParser.parse(BUNDLED, yaml)), radius, height,
                worldHeight);
        } catch (IOException | InvalidConfigurationException e) {
            throw new IllegalStateException("não foi possível ler o modelo embutido", e);
        }
    }

    private static ResolvedBlueprint check(ResolvedBlueprint blueprint, int radius, int height, int worldHeight) {
        int reach = blueprint.source().reach();
        if (reach > radius) {
            throw new IllegalArgumentException("o modelo vai até " + reach + " blocos do centro, mais que o "
                + "raio-protecao (" + radius + ")");
        }
        if (height + blueprint.minDy() < 1) {
            throw new IllegalArgumentException("o fundo da ilha ficaria abaixo de y=1 (altura " + height + ", "
                + -blueprint.minDy() + " camadas abaixo da superfície)");
        }
        if (height + blueprint.maxDy() >= worldHeight) {
            throw new IllegalArgumentException("o topo da ilha passaria do limite do mundo (y=" + (worldHeight - 1)
                + ")");
        }
        return blueprint;
    }
}
