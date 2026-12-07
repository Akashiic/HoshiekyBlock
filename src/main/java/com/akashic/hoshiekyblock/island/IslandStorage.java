package com.akashic.hoshiekyblock.island;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * One YAML file per island in {@code dados/ilhas/}; a deleted island's file moves to {@code dados/apagadas/}, with
 * when and why, and whether its blocks are all gone yet ({@code apagada.limpa}). The text is built on the server thread (a consistent snapshot)
 * and written by a single background thread, so writes keep their order; each write goes to a temporary file that
 * then replaces the old one, so a crash never leaves half a file.
 */
public final class IslandStorage {

    private final Path directory;
    private final Path archive;
    private final Logger logger;

    /** What {@link #loadAll} found: the islands, and those read from an older format (to be saved again). */
    public record Loaded(List<Island> islands, List<IslandCodec.Decoded> upgraded) {}

    /** A deleted island whose blocks were not all erased yet, or just its number (to never hand it out again). */
    public record Deleted(Island island, boolean cleared) {}
    private final ExecutorService writer;

    public IslandStorage(Path directory, Logger logger) {
        this.directory = directory;
        this.archive = directory.resolveSibling("apagadas");
        this.logger = logger;
        this.writer = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "HoshiekyBlock-Gravacao");
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * Reads every island; a file that cannot be read is renamed to {@code .invalido} and reported, never lost.
     * {@code legacy} places islands saved by 0.2.0 or older.
     */
    public Loaded loadAll(IslandCodec.Legacy legacy) throws IOException {
        Files.createDirectories(directory);
        List<Island> islands = new ArrayList<>();
        List<IslandCodec.Decoded> upgraded = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, "*.yml")) {
            for (Path file : files) {
                try {
                    IslandCodec.Decoded decoded = IslandCodec.decode(Files.readString(file, StandardCharsets.UTF_8),
                        legacy);
                    Island island = decoded.island();
                    if (!file.getFileName().toString().equals(island.id() + ".yml")) {
                        throw new IllegalArgumentException("o nome do arquivo não corresponde ao id " + island.id());
                    }
                    islands.add(island);
                    if (decoded.upgraded()) {
                        upgraded.add(decoded);
                    }
                } catch (IOException | RuntimeException e) {
                    Path broken = file.resolveSibling(file.getFileName() + ".invalido");
                    logger.log(Level.SEVERE, "Ilha ilegível em " + file + " (" + e.getMessage()
                        + "); o arquivo foi renomeado para " + broken.getFileName(), e);
                    Files.move(file, broken, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        return new Loaded(islands, upgraded);
    }

    /** The deleted islands in {@code dados/apagadas/}; unreadable files are skipped with a warning. */
    public List<Deleted> loadDeleted() throws IOException {
        List<Deleted> deleted = new ArrayList<>();
        if (!Files.isDirectory(archive)) {
            return deleted;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(archive, "*.yml")) {
            for (Path file : files) {
                try {
                    String text = Files.readString(file, StandardCharsets.UTF_8);
                    YamlConfiguration yaml = new YamlConfiguration();
                    yaml.loadFromString(text);
                    deleted.add(new Deleted(IslandCodec.decode(text), yaml.getBoolean("apagada.limpa", true)));
                } catch (Exception e) {
                    logger.warning("Ilha apagada ilegível em " + file + ": " + e.getMessage());
                }
            }
        }
        return deleted;
    }

    /** Moves the island's file to {@code dados/apagadas/}, noting when and why; its blocks are not erased yet. */
    public void archive(Island island, String reason) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(IslandCodec.encode(island));
        } catch (InvalidConfigurationException e) {
            throw new IllegalStateException(e);
        }
        yaml.set("apagada.em", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
        yaml.set("apagada.motivo", reason);
        yaml.set("apagada.limpa", false);
        String text = yaml.saveToString();
        UUID id = island.id();
        writer.execute(() -> {
            write(archive, id, text);
            try {
                Files.deleteIfExists(directory.resolve(id + ".yml"));
            } catch (IOException e) {
                logger.log(Level.SEVERE, "Não foi possível tirar a ilha apagada " + id + " de " + directory, e);
            }
        });
    }

    /** Notes in the archived file that every block of the island is gone. */
    public void markCleared(UUID id) {
        writer.execute(() -> {
            Path file = archive.resolve(id + ".yml");
            try {
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.loadFromString(Files.readString(file, StandardCharsets.UTF_8));
                yaml.set("apagada.limpa", true);
                write(archive, id, yaml.saveToString());
            } catch (Exception e) {
                logger.log(Level.WARNING, "Não foi possível marcar a ilha apagada " + id + " como limpa", e);
            }
        });
    }

    /** Snapshots the island now and writes it in the background. */
    public void save(Island island) {
        String text = IslandCodec.encode(island);
        UUID id = island.id();
        writer.execute(() -> write(directory, id, text));
    }

    private void write(Path directory, UUID id, String text) {
        Path target = directory.resolve(id + ".yml");
        Path temp = directory.resolve(id + ".yml.tmp");
        try {
            Files.createDirectories(directory);
            Files.writeString(temp, text, StandardCharsets.UTF_8);
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Não foi possível gravar a ilha " + id, e);
        }
    }

    /** Waits for the pending writes (at most 30 s) and stops the writer. */
    public void close() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(30, TimeUnit.SECONDS)) {
                logger.severe("Gravações de ilhas ainda pendentes após 30 s; algumas podem ter se perdido.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
