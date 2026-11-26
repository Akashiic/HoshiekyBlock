package com.akashic.hoshiekyblock.island;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * One YAML file per island in {@code dados/ilhas/}. The text is built on the server thread (a consistent snapshot)
 * and written by a single background thread, so writes keep their order; each write goes to a temporary file that
 * then replaces the old one, so a crash never leaves half a file.
 */
public final class IslandStorage {

    private final Path directory;
    private final Logger logger;
    private final ExecutorService writer;

    public IslandStorage(Path directory, Logger logger) {
        this.directory = directory;
        this.logger = logger;
        this.writer = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "HoshiekyBlock-Gravacao");
            thread.setDaemon(true);
            return thread;
        });
    }

    /** Reads every island; a file that cannot be read is renamed to {@code .invalido} and reported, never lost. */
    public List<Island> loadAll() throws IOException {
        Files.createDirectories(directory);
        List<Island> islands = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, "*.yml")) {
            for (Path file : files) {
                try {
                    Island island = IslandCodec.decode(Files.readString(file, StandardCharsets.UTF_8));
                    if (!file.getFileName().toString().equals(island.id() + ".yml")) {
                        throw new IllegalArgumentException("o nome do arquivo não corresponde ao id " + island.id());
                    }
                    islands.add(island);
                } catch (IOException | RuntimeException e) {
                    Path broken = file.resolveSibling(file.getFileName() + ".invalido");
                    logger.log(Level.SEVERE, "Ilha ilegível em " + file + " (" + e.getMessage()
                        + "); o arquivo foi renomeado para " + broken.getFileName(), e);
                    Files.move(file, broken, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        return islands;
    }

    /** Snapshots the island now and writes it in the background. */
    public void save(Island island) {
        String text = IslandCodec.encode(island);
        UUID id = island.id();
        writer.execute(() -> write(id, text));
    }

    private void write(UUID id, String text) {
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
