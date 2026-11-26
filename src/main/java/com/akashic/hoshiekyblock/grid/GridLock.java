package com.akashic.hoshiekyblock.grid;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Keeps the grid fixed once islands exist. Island positions are computed from the spacing and height; changing them
 * in {@code config.yml} afterwards would move every island's protected square away from its blocks. The values used
 * the first time are kept in {@code dados/grade.yml}; while there are islands, those win over the config, with a
 * warning.
 */
public final class GridLock {

    /** The grid to use and the warnings to log. */
    public record Result(IslandGrid grid, List<String> warnings) {}

    private GridLock() {}

    public static Result resolve(Path file, IslandGrid configured, boolean islandsExist) throws IOException {
        List<String> warnings = new ArrayList<>();
        if (Files.isRegularFile(file) && islandsExist) {
            YamlConfiguration yaml = new YamlConfiguration();
            try {
                yaml.loadFromString(Files.readString(file, StandardCharsets.UTF_8));
            } catch (InvalidConfigurationException e) {
                throw new IOException("dados/grade.yml inválido: " + e.getMessage(), e);
            }
            IslandGrid locked = new IslandGrid(yaml.getInt("distancia"), yaml.getInt("raio-protecao"),
                yaml.getInt("altura"));
            if (locked.spacing() != configured.spacing() || locked.height() != configured.height()) {
                warnings.add("ilhas.distancia/ilhas.altura mudaram no config.yml, mas já existem ilhas: mantendo "
                    + "distancia=" + locked.spacing() + " e altura=" + locked.height() + " (dados/grade.yml).");
            }
            // The radius may change freely as long as it fits the locked spacing.
            IslandGrid grid = locked;
            if (configured.radius() != locked.radius()) {
                try {
                    grid = new IslandGrid(locked.spacing(), configured.radius(), locked.height());
                } catch (IllegalArgumentException e) {
                    warnings.add("ilhas.raio-protecao=" + configured.radius() + " não cabe na distância "
                        + locked.spacing() + "; mantendo " + locked.radius() + ".");
                }
            }
            write(file, grid);
            return new Result(grid, warnings);
        }
        write(file, configured);
        return new Result(configured, warnings);
    }

    private static void write(Path file, IslandGrid grid) throws IOException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().header("Grade das ilhas. Não edite: muda de lugar a proteção de todas as ilhas.");
        yaml.set("distancia", grid.spacing());
        yaml.set("raio-protecao", grid.radius());
        yaml.set("altura", grid.height());
        Files.createDirectories(file.getParent());
        Files.writeString(file, yaml.saveToString(), StandardCharsets.UTF_8);
    }
}
