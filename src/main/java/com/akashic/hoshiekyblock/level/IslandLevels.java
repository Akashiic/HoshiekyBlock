package com.akashic.hoshiekyblock.level;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;

import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.blueprint.ResolvedBlueprint;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.world.Dimension;
import com.akashic.hoshiekyblock.world.ChunkBlocks;
import com.akashic.hoshiekyblock.world.IslandWorld;

/**
 * Works out island levels: the island's chunks are copied a few per tick on the server thread ({@link ChunkBlocks},
 * never loading a chunk that was not made), counted on another thread, and the result is stored on the island back on the
 * server thread. The blocks of the island's starting model are taken off the counts, so a new island is level 0. One
 * island at a time; asking again for an island already waiting just adds the callback. The islands of players
 * online are recalculated every {@link LevelTable#refreshMinutes()} so the ranking stays fresh.
 */
public final class IslandLevels {

    /** Chunks copied per tick, at most. */
    static final int CHUNKS_PER_TICK = 16;
    /** And no more than this much of the tick (nanoseconds). */
    static final long TICK_BUDGET = 8_000_000L;

    /** A chunk's blocks, copied on the server thread. */
    private record Copy(int x, int z, int[][] sections) {}

    /** A finished calculation: the points, the level before and after, and the blocks that gave the most. */
    public record Result(Island island, long points, int levelBefore, int level, boolean first,
        List<LevelTable.Contribution> top) {}

    private final HoshiekyBlockPlugin plugin;
    private final Deque<Job> queue = new ArrayDeque<>();
    /** island id → the last result of this session (the panel shows its blocks). */
    private final Map<UUID, Result> last = new HashMap<>();
    /** island id → when players last asked for a calculation (millis). */
    private final Map<UUID, Long> asked = new HashMap<>();
    private BukkitTask task;
    private BukkitTask refresh;
    private boolean counting;

    private static final class Job {
        final Island island;
        final List<Consumer<Result>> then = new ArrayList<>();
        final List<Supplier<World>> worlds = new ArrayList<>();
        final List<Copy> copies = new ArrayList<>();
        final int minX;
        final int maxX;
        final int minZ;
        final int maxZ;
        int world;
        int chunkX;
        int chunkZ;

        Job(Island island, int radius) {
            this.island = island;
            minX = island.centerX() - radius;
            maxX = island.centerX() + radius;
            minZ = island.centerZ() - radius;
            maxZ = island.centerZ() + radius;
            chunkX = minX >> 4;
            chunkZ = minZ >> 4;
        }
    }

    public IslandLevels(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    /** Starts (or restarts, after a reload) the automatic recalculation of the islands of players online. */
    public void scheduleRefresh() {
        if (refresh != null) {
            refresh.cancel();
            refresh = null;
        }
        int minutes = plugin.levelTable().refreshMinutes();
        if (minutes <= 0) {
            return;
        }
        long period = minutes * 60L * 20L;
        refresh = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            long now = System.currentTimeMillis();
            for (Player online : plugin.getServer().getOnlinePlayers()) {
                Island island = plugin.registry().main(online.getUniqueId());
                if (island != null && now - island.levelAt() >= minutes * 60_000L - 5_000L) {
                    calculate(island, null);
                }
            }
        }, period, period);
    }

    /** Seconds before players may ask for this island again; 0 if they may now. */
    public long cooldownLeft(Island island) {
        Long at = asked.get(island.id());
        if (at == null) {
            return 0;
        }
        long left = at + plugin.levelTable().cooldownSeconds() * 1000L - System.currentTimeMillis();
        return left <= 0 ? 0 : (left + 999) / 1000;
    }

    /** A player asked: starts the cooldown and calculates. */
    public void ask(Island island, Consumer<Result> then) {
        asked.put(island.id(), System.currentTimeMillis());
        calculate(island, then);
    }

    /** Whether the island is waiting for or in a calculation. */
    public boolean busy(Island island) {
        return queue.stream().anyMatch(job -> job.island == island);
    }

    /** Queues the island (if not already queued); {@code then} runs on the server thread with the result. */
    public void calculate(Island island, Consumer<Result> then) {
        for (Job job : queue) {
            if (job.island == island) {
                if (then != null) {
                    job.then.add(then);
                }
                return;
            }
        }
        Job job = new Job(island, plugin.grid().radius());
        if (then != null) {
            job.then.add(then);
        }
        job.worlds.add(() -> plugin.islandWorld().world());
        for (Dimension dimension : island.builtDimensions()) {
            IslandWorld world = plugin.dimensionWorld(dimension);
            if (world != null) {
                job.worlds.add(world::world);
            }
        }
        queue.add(job);
        if (task == null) {
            task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        }
    }

    /** The last result of this session for the island, or null. */
    public Result last(Island island) {
        return last.get(island.id());
    }

    private void tick() {
        if (counting) {
            return;
        }
        Job job = queue.peek();
        if (job == null) {
            task.cancel();
            task = null;
            return;
        }
        if (plugin.registry().byId(job.island.id()) == null) {
            queue.poll(); // Deleted meanwhile.
            return;
        }
        int taken = 0;
        long start = System.nanoTime();
        while (taken < CHUNKS_PER_TICK && job.world < job.worlds.size() && System.nanoTime() - start < TICK_BUDGET) {
            World world = job.worlds.get(job.world).get();
            try {
                if (world != null && (world.isChunkLoaded(job.chunkX, job.chunkZ)
                    || world.loadChunk(job.chunkX, job.chunkZ, false))) {
                    Chunk chunk = world.getChunkAt(job.chunkX, job.chunkZ);
                    job.copies.add(new Copy(job.chunkX, job.chunkZ,
                        ChunkBlocks.read(chunk, world.getMaxHeight(), plugin.getLogger())));
                    taken++;
                }
            } catch (Throwable e) {
                // Never retried: a failing chunk would otherwise fill the log every tick.
                queue.poll();
                plugin.getLogger().log(Level.WARNING, "Erro ao ler o chunk " + job.chunkX + "," + job.chunkZ
                    + " para o nível da ilha #" + job.island.index() + "; cálculo cancelado.", e);
                return;
            }
            next(job);
        }
        if (job.world < job.worlds.size()) {
            return;
        }
        counting = true;
        Map<Integer, Long> model = modelCounts(job.island);
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            Map<Integer, Long> counts;
            try {
                counts = count(job);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Erro ao calcular o nível da ilha #" + job.island.index(), e);
                counts = null;
            }
            Map<Integer, Long> result = counts;
            plugin.getServer().getScheduler().runTask(plugin, () -> finish(job, result, model));
        });
    }

    private void finish(Job job, Map<Integer, Long> counts, Map<Integer, Long> model) {
        counting = false;
        queue.remove(job);
        Island island = job.island;
        if (counts == null || plugin.registry().byId(island.id()) == null) {
            return;
        }
        for (Map.Entry<Integer, Long> entry : model.entrySet()) {
            counts.computeIfPresent(entry.getKey(), (key, have) -> have - entry.getValue() <= 0 ? null
                : have - entry.getValue());
        }
        LevelTable table = plugin.levelTable();
        List<LevelTable.Contribution> contributions = table.contributions(counts);
        long points = contributions.stream().mapToLong(LevelTable.Contribution::points).sum();
        boolean first = island.levelAt() == 0;
        int before = table.level(island.levelPoints());
        island.setLevel(points, System.currentTimeMillis());
        plugin.storage().save(island);
        Result result = new Result(island, points, before, table.level(points), first,
            List.copyOf(contributions.subList(0, Math.min(5, contributions.size()))));
        last.put(island.id(), result);
        if (!first && result.level() > before) {
            plugin.getLogger().info("Ilha #" + island.index() + " de " + island.ownerName() + " subiu para o nível "
                + result.level() + " (" + points + " pontos).");
            plugin.levelPanels().leveledUp(result);
        }
        for (Consumer<Result> then : job.then) {
            then.accept(result);
        }
    }

    /** Off the server thread: how many of each block (id and data) are in the island's squares. */
    private static Map<Integer, Long> count(Job job) {
        Map<Integer, Long> counts = new HashMap<>();
        for (Copy copy : job.copies) {
            int baseX = copy.x() << 4;
            int baseZ = copy.z() << 4;
            int fromX = Math.max(0, job.minX - baseX);
            int toX = Math.min(15, job.maxX - baseX);
            int fromZ = Math.max(0, job.minZ - baseZ);
            int toZ = Math.min(15, job.maxZ - baseZ);
            for (int[] blocks : copy.sections()) {
                if (blocks == null) {
                    continue;
                }
                for (int y = 0; y < 16; y++) {
                    for (int x = fromX; x <= toX; x++) {
                        for (int z = fromZ; z <= toZ; z++) {
                            int block = blocks[ChunkBlocks.index(x, y, z)];
                            if (block != 0) {
                                counts.merge(LevelTable.key(block >> 4, block & 15), 1L, Long::sum);
                            }
                        }
                    }
                }
            }
        }
        return counts;
    }

    /** The blocks the island started with: its model, and the models of the dimension pieces built. */
    private Map<Integer, Long> modelCounts(Island island) {
        Map<Integer, Long> counts = new HashMap<>();
        add(counts, plugin.blueprint());
        for (Dimension dimension : island.builtDimensions()) {
            add(counts, plugin.dimensionBlueprint(dimension));
        }
        return counts;
    }

    private static void add(Map<Integer, Long> counts, ResolvedBlueprint blueprint) {
        if (blueprint == null) {
            return;
        }
        for (ResolvedBlueprint.Block block : blueprint.blocks()) {
            counts.merge(LevelTable.key(block.typeId(), block.data()), 1L, Long::sum);
        }
    }

    private static void next(Job job) {
        job.chunkX++;
        if (job.chunkX > job.maxX >> 4) {
            job.chunkX = job.minX >> 4;
            job.chunkZ++;
            if (job.chunkZ > job.maxZ >> 4) {
                job.chunkZ = job.minZ >> 4;
                job.world++;
            }
        }
    }

    // ---------------------------------------------------------------- ranking

    /** The islands calculated at least once, best first (ties: the one that got there first). */
    public List<Island> ranking() {
        List<Island> ranked = new ArrayList<>();
        for (Island island : plugin.registry().all()) {
            if (island.levelAt() > 0) {
                ranked.add(island);
            }
        }
        ranked.sort(Comparator.comparingLong(Island::levelPoints).reversed()
            .thenComparingLong(Island::levelAt).thenComparingLong(Island::index));
        return ranked;
    }

    /** The island's place in the ranking (1 is the best), or 0 if it was never calculated. */
    public int position(Island island) {
        if (island.levelAt() == 0) {
            return 0;
        }
        int place = 1;
        for (Island other : plugin.registry().all()) {
            if (other != island && other.levelAt() > 0 && (other.levelPoints() > island.levelPoints()
                || other.levelPoints() == island.levelPoints() && (other.levelAt() < island.levelAt()
                || other.levelAt() == island.levelAt() && other.index() < island.index()))) {
                place++;
            }
        }
        return place;
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (refresh != null) {
            refresh.cancel();
            refresh = null;
        }
        queue.clear();
    }
}
