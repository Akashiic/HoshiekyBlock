package com.akashic.hoshiekyblock.world;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.EnumMap;
import java.util.Map;
import java.util.logging.Logger;

import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Biome;

/**
 * Sets the biome of a chunk's columns.
 *
 * <p>Why not {@link World#setBiome}: CraftBukkit writes the chunk's vanilla {@code byte[]} biome array, and EndlessIDs
 * (production) throws whenever that array is touched. With EndlessIDs every chunk implements its
 * {@code ChunkBiomeHook}, whose {@code short[256]} (index {@code z << 4 | x}, the biome id, {@code -1} for "not worked
 * out yet") is what the server reads and saves; it is written here, and the chunk marked as changed. Without
 * EndlessIDs, {@link World#setBiome} is used.
 */
public final class ChunkBiomes {

    private static final Map<Biome, Integer> IDS = new EnumMap<>(Biome.class);
    private static Method handle;
    private static Method biomeBase;
    private static Field biomeId;
    private static Method markChanged;
    private static boolean resolved;
    private static boolean available;

    private ChunkBiomes() {}

    /**
     * Sets {@code biome} on the given block columns of the chunk (world coordinates, inside the chunk). Returns true
     * if any changed. Runs on the server thread; throws whatever the server throws.
     */
    public static boolean paint(World world, Chunk chunk, int minX, int maxX, int minZ, int maxZ, Biome biome,
        Logger logger) throws ReflectiveOperationException {
        short[] biomes = shortArray(chunk, logger);
        int id = biomes == null ? -1 : id(biome);
        boolean changed = false;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (biomes != null && id >= 0) {
                    int index = (z & 15) << 4 | (x & 15);
                    if ((biomes[index] & 0xFFFF) != id) {
                        biomes[index] = (short) id;
                        changed = true;
                    }
                } else if (world.getBiome(x, z) != biome) {
                    world.setBiome(x, z, biome);
                    changed = true;
                }
            }
        }
        if (changed && biomes != null && markChanged != null) {
            markChanged.invoke(handle.invoke(chunk));
        }
        return changed;
    }

    /** EndlessIDs' biome array of the chunk, or null when EndlessIDs is not there. */
    private static short[] shortArray(Chunk chunk, Logger logger) throws ReflectiveOperationException {
        resolve(chunk, logger);
        if (!available) {
            return null;
        }
        Object nms = handle.invoke(chunk);
        Method get = findHook(nms.getClass());
        return get == null ? null : (short[]) get.invoke(nms);
    }

    private static Method findHook(Class<?> type) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (Class<?> hook : c.getInterfaces()) {
                if (hook.getName().endsWith(".ChunkBiomeHook")) {
                    try {
                        return hook.getMethod("getBiomeShortArray");
                    } catch (NoSuchMethodException e) {
                        return null;
                    }
                }
            }
        }
        return null;
    }

    private static int id(Biome biome) throws ReflectiveOperationException {
        Integer known = IDS.get(biome);
        if (known == null) {
            Object base = biomeBase.invoke(null, biome);
            known = base == null ? -1 : biomeId.getInt(base);
            IDS.put(biome, known);
        }
        return known;
    }

    private static synchronized void resolve(Chunk chunk, Logger logger) {
        if (resolved) {
            return;
        }
        resolved = true;
        try {
            handle = chunk.getClass().getMethod("getHandle");
            Class<?> nmsChunk = handle.getReturnType();
            if (findHook(nmsChunk) == null) {
                return; // No EndlessIDs: Bukkit's setBiome works.
            }
            String craft = chunk.getClass().getPackage().getName();
            biomeBase = Class.forName(craft + ".block.CraftBlock").getMethod("biomeToBiomeBase", Biome.class);
            biomeId = biomeBase.getReturnType().getField("field_76756_M");
            try {
                markChanged = nmsChunk.getMethod("func_76630_e");
            } catch (NoSuchMethodException e) {
                markChanged = null; // Only saving is helped by it; chunks are painted again when they load.
            }
            available = true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            logger.warning("EndlessIDs encontrado, mas sem acesso aos biomas dos chunks (" + e + ").");
        }
    }
}
