package com.akashic.hoshiekyblock.island;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;

import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.scheduler.BukkitTask;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.world.ChunkBlocks;
import com.akashic.hoshiekyblock.world.Dimension;
import com.akashic.hoshiekyblock.world.IslandWorld;

/**
 * Erases a deleted island's blocks a little at a time, so the server never stalls: every tick it turns at most
 * {@link #BLOCKS_PER_TICK} blocks to air, chunk section by chunk section, skipping empty sections and chunks that
 * were never made. Containers are emptied first so nothing drops, and the items and mobs left in the square are
 * removed. The island's Nether and End pieces go too. What is still pending survives a restart: the archived file
 * says whether the blocks are all gone ({@link IslandStorage#markCleared}).
 */
public final class IslandEraser {

    /** Blocks turned to air per tick, at most (a section already started is finished). */
    static final int BLOCKS_PER_TICK = 6000;
    /** Non-empty sections looked through per tick, at most. */
    static final int SECTIONS_PER_TICK = 48;

    private final HoshiekyBlockPlugin plugin;
    private final Deque<Job> jobs = new ArrayDeque<>();
    private BukkitTask task;

    /** One island: the square to clear in each world it has a piece in. */
    private static final class Job {
        final UUID id;
        final String label;
        final int centerX;
        final int centerZ;
        final int minX;
        final int maxX;
        final int minZ;
        final int maxZ;
        final List<Supplier<World>> worlds = new ArrayList<>();
        int world;
        int chunkX;
        int chunkZ;
        int section = -1;
        /** The chunk's blocks when the eraser reached it ({@link ChunkBlocks}). */
        int[][] blocks;
        long cleared;

        Job(Island island, int radius) {
            id = island.id();
            label = "#" + island.index() + " de " + island.ownerName();
            centerX = island.centerX();
            centerZ = island.centerZ();
            minX = centerX - radius;
            maxX = centerX + radius;
            minZ = centerZ - radius;
            maxZ = centerZ + radius;
            chunkX = minX >> 4;
            chunkZ = minZ >> 4;
        }
    }

    public IslandEraser(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    /** Starts erasing the island (already out of the registry and archived). */
    public void erase(Island island) {
        Job job = new Job(island, plugin.grid().radius());
        job.worlds.add(() -> plugin.islandWorld().world());
        for (Dimension dimension : island.builtDimensions()) {
            IslandWorld world = plugin.dimensionWorld(dimension);
            if (world != null) {
                job.worlds.add(world::world);
            }
        }
        jobs.add(job);
        if (task == null) {
            task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        }
    }

    /** Whether an island still being erased has its center less than {@code distance} away on both axes. */
    public boolean pendingNear(int x, int z, int distance) {
        for (Job job : jobs) {
            if (Math.abs((long) job.centerX - x) < distance && Math.abs((long) job.centerZ - z) < distance) {
                return true;
            }
        }
        return false;
    }

    /** Islands still being erased. */
    public int pending() {
        return jobs.size();
    }

    /** Players standing in the island's square, in any of its worlds, go to the spawn. */
    public void evacuate(Island island) {
        int radius = plugin.grid().radius();
        for (Player online : plugin.getServer().getOnlinePlayers()) {
            if (plugin.isIslandWorld(online.getWorld()) && island.contains(radius, online.getLocation().getBlockX(),
                online.getLocation().getBlockZ())) {
                plugin.islands().sendToSpawn(online);
            }
        }
    }

    private void tick() {
        int blocks = 0;
        int sections = 0;
        while (!jobs.isEmpty() && blocks < BLOCKS_PER_TICK && sections < SECTIONS_PER_TICK) {
            Job job = jobs.peek();
            if (job.world >= job.worlds.size()) {
                jobs.poll();
                plugin.storage().markCleared(job.id);
                plugin.getLogger().info("Ilha " + job.label + " apagada (" + job.cleared + " blocos).");
                continue;
            }
            World world = job.worlds.get(job.world).get();
            if (job.section < 0) {
                // A new chunk: skip it if it was never made, else empty its containers and copy its blocks.
                if (world == null || !world.isChunkLoaded(job.chunkX, job.chunkZ)
                    && !world.loadChunk(job.chunkX, job.chunkZ, false)) {
                    nextChunk(job);
                    continue;
                }
                Chunk chunk = world.getChunkAt(job.chunkX, job.chunkZ);
                try {
                    for (BlockState state : chunk.getTileEntities()) {
                        if (state instanceof InventoryHolder holder && inside(job, state.getX(), state.getZ())) {
                            holder.getInventory().clear();
                        }
                    }
                    job.blocks = ChunkBlocks.read(chunk, world.getMaxHeight(), plugin.getLogger());
                } catch (Throwable e) {
                    // Skipped, never retried: a failing chunk would otherwise fill the log every tick.
                    plugin.getLogger().log(Level.WARNING, "Erro ao ler o chunk " + job.chunkX + "," + job.chunkZ
                        + " da ilha " + job.label + "; ele fica como está.", e);
                    nextChunk(job);
                    continue;
                }
                job.section = 0;
            }
            if (job.section < job.blocks.length) {
                if (job.blocks[job.section] != null) {
                    try {
                        blocks += clearSection(world, job);
                    } catch (RuntimeException e) {
                        plugin.getLogger().log(Level.WARNING, "Erro ao apagar o chunk " + job.chunkX + ","
                            + job.chunkZ + " da ilha " + job.label + "; ele fica como está.", e);
                        nextChunk(job);
                        continue;
                    }
                    sections++;
                }
                job.section++;
                continue;
            }
            removeLeftovers(world.getChunkAt(job.chunkX, job.chunkZ), job);
            nextChunk(job);
        }
        if (jobs.isEmpty() && task != null) {
            task.cancel();
            task = null;
        }
    }

    @SuppressWarnings("deprecation") // setTypeIdAndData: the 1.7.10 way, mod blocks included.
    private int clearSection(World world, Job job) {
        int count = 0;
        int baseX = job.chunkX << 4;
        int baseZ = job.chunkZ << 4;
        int fromX = Math.max(0, job.minX - baseX);
        int toX = Math.min(15, job.maxX - baseX);
        int fromZ = Math.max(0, job.minZ - baseZ);
        int toZ = Math.min(15, job.maxZ - baseZ);
        Chunk chunk = world.getChunkAt(job.chunkX, job.chunkZ);
        int[] blocks = job.blocks[job.section];
        // Top down, so nothing above is left hanging for a moment (sand, torches).
        for (int y = (job.section << 4) + 15; y >= job.section << 4; y--) {
            for (int x = fromX; x <= toX; x++) {
                for (int z = fromZ; z <= toZ; z++) {
                    if (blocks[ChunkBlocks.index(x, y, z)] != 0) {
                        chunk.getBlock(x, y, z).setTypeIdAndData(0, (byte) 0, false);
                        count++;
                    }
                }
            }
        }
        job.cleared += count;
        return count;
    }

    /** Dropped items, mobs, item frames and the like left in the square. */
    private static void removeLeftovers(Chunk chunk, Job job) {
        for (Entity entity : chunk.getEntities()) {
            if (!(entity instanceof Player) && inside(job, entity.getLocation().getBlockX(),
                entity.getLocation().getBlockZ())) {
                entity.remove();
            }
        }
    }

    private static boolean inside(Job job, int x, int z) {
        return x >= job.minX && x <= job.maxX && z >= job.minZ && z <= job.maxZ;
    }

    private static void nextChunk(Job job) {
        job.section = -1;
        job.blocks = null;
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

    /** The plugin is stopping: what is left is resumed on the next start. */
    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        jobs.clear();
    }
}
