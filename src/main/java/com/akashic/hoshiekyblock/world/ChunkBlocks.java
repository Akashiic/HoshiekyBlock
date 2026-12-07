package com.akashic.hoshiekyblock.world;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.logging.Logger;

import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;

/**
 * A copy of a chunk's blocks, read on the server thread and safe to use on any thread afterwards: one {@code int[4096]}
 * per 16-block section ({@code null} when the section is empty), each entry {@code id << 4 | data}, indexed by
 * {@link #index(int, int, int)}.
 *
 * <p>Why not {@link Chunk#getChunkSnapshot}: on production, EndlessIDs replaces the vanilla block arrays and throws
 * when anything reads them, which CraftBukkit's snapshot does. The section's own getters
 * ({@code ExtendedBlockStorage#getBlockByExtId}/{@code getExtBlockMetadata}) are the ones EndlessIDs rewrites, so they
 * are read here by reflection, with the SRG names Crucible runs with. Where those are not found (a server that is not
 * Crucible), the Bukkit snapshot is used.
 */
public final class ChunkBlocks {

    private static MethodHandle handle;
    private static MethodHandle storageArray;
    private static MethodHandle isEmpty;
    private static MethodHandle yLocation;
    private static MethodHandle blockAt;
    private static MethodHandle dataAt;
    private static MethodHandle idOf;
    private static boolean resolved;
    private static boolean direct;

    private ChunkBlocks() {}

    public static int index(int x, int y, int z) {
        return (y & 15) << 8 | z << 4 | x;
    }

    /**
     * Reads the chunk's sections below {@code maxHeight}. Runs on the server thread. Throws whatever the server throws:
     * callers drop the chunk and go on.
     */
    public static int[][] read(Chunk chunk, int maxHeight, Logger logger) throws Throwable {
        resolve(chunk, logger);
        int[][] sections = new int[maxHeight >> 4][];
        if (!direct) {
            return fromSnapshot(chunk.getChunkSnapshot(false, false, false), sections);
        }
        Object[] storages = (Object[]) storageArray.invoke(handle.invoke(chunk));
        for (Object storage : storages) {
            if (storage == null || (boolean) isEmpty.invoke(storage)) {
                continue;
            }
            int section = (int) yLocation.invoke(storage) >> 4;
            if (section < 0 || section >= sections.length) {
                continue;
            }
            int[] blocks = new int[4096];
            boolean any = false;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        int id = (int) idOf.invoke(blockAt.invoke(storage, x, y, z));
                        if (id != 0) {
                            blocks[index(x, y, z)] = id << 4 | ((int) dataAt.invoke(storage, x, y, z) & 15);
                            any = true;
                        }
                    }
                }
            }
            if (any) {
                sections[section] = blocks;
            }
        }
        return sections;
    }

    @SuppressWarnings("deprecation") // Block ids and data: how 1.7.10 chunks store blocks, mod blocks included.
    private static int[][] fromSnapshot(ChunkSnapshot snapshot, int[][] sections) {
        for (int section = 0; section < sections.length; section++) {
            if (snapshot.isSectionEmpty(section)) {
                continue;
            }
            int[] blocks = new int[4096];
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        int id = snapshot.getBlockTypeId(x, (section << 4) + y, z);
                        if (id != 0) {
                            blocks[index(x, y, z)] = id << 4 | (snapshot.getBlockData(x, (section << 4) + y, z) & 15);
                        }
                    }
                }
            }
            sections[section] = blocks;
        }
        return sections;
    }

    private static synchronized void resolve(Chunk chunk, Logger logger) {
        if (resolved) {
            return;
        }
        resolved = true;
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Method getHandle = chunk.getClass().getMethod("getHandle");
            Class<?> nmsChunk = getHandle.getReturnType();
            Class<?> loader = nmsChunk;
            Class<?> storage = Class.forName("net.minecraft.world.chunk.storage.ExtendedBlockStorage", false,
                loader.getClassLoader());
            Class<?> block = Class.forName("net.minecraft.block.Block", false, loader.getClassLoader());
            Class<?> storages = storage.arrayType();
            handle = lookup.unreflect(getHandle).asType(MethodType.methodType(Object.class, Chunk.class));
            storageArray = lookup.findVirtual(nmsChunk, "func_76587_i", MethodType.methodType(storages))
                .asType(MethodType.methodType(Object[].class, Object.class));
            isEmpty = lookup.findVirtual(storage, "func_76663_a", MethodType.methodType(boolean.class))
                .asType(MethodType.methodType(boolean.class, Object.class));
            yLocation = lookup.findVirtual(storage, "func_76662_d", MethodType.methodType(int.class))
                .asType(MethodType.methodType(int.class, Object.class));
            blockAt = lookup.findVirtual(storage, "func_150819_a",
                MethodType.methodType(block, int.class, int.class, int.class))
                .asType(MethodType.methodType(Object.class, Object.class, int.class, int.class, int.class));
            dataAt = lookup.findVirtual(storage, "func_76665_b",
                MethodType.methodType(int.class, int.class, int.class, int.class))
                .asType(MethodType.methodType(int.class, Object.class, int.class, int.class, int.class));
            idOf = lookup.findStatic(block, "func_149682_b", MethodType.methodType(int.class, block))
                .asType(MethodType.methodType(int.class, Object.class));
            direct = true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            logger.info("Leitura de chunks pelo Bukkit (" + e + ").");
        }
    }
}
