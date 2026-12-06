package com.akashic.hoshiekyblock.teleport;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import com.akashic.hoshiekyblock.grid.IslandGrid;
import com.akashic.hoshiekyblock.island.Island;

/** Finds where a player can stand on an island without falling, suffocating or burning. */
public final class SafeLocations {

    /** How far around the center (in blocks, a square) the search for solid ground goes. */
    static final int SEARCH_REACH = 8;
    /** How far above and below the island's height the search looks. */
    static final int SEARCH_HEIGHT = 32;

    private SafeLocations() {}

    /**
     * The island's home if it is safe; else the highest safe spot nearest to the island's center; else
     * {@code null} (the island has been dug away).
     */
    public static Location find(World world, Island island, IslandGrid grid) {
        return find(island.home().toLocation(world), grid.centerX(island.cell()), grid.centerZ(island.cell()),
            grid.height());
    }

    /**
     * {@code home} if it is safe; else the highest safe spot nearest to the center {@code (cx, cz)}, searching
     * around {@code height}; else {@code null}. The world is {@code home}'s.
     */
    public static Location find(Location home, int cx, int cz, int height) {
        World world = home.getWorld();
        if (isSafe(home)) {
            return home;
        }
        for (int ring = 0; ring <= SEARCH_REACH; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    Location spot = highestSafe(world, cx + dx, cz + dz, height);
                    if (spot != null) {
                        spot.setYaw(home.getYaw());
                        spot.setPitch(home.getPitch());
                        return spot;
                    }
                }
            }
        }
        return null;
    }

    /**
     * When nothing is left to stand on: a single block of cobblestone under the island's center, and the spot on
     * top of it.
     */
    public static Location emergencyPlatform(World world, Island island, IslandGrid grid) {
        int cx = grid.centerX(island.cell());
        int cz = grid.centerZ(island.cell());
        Block floor = world.getBlockAt(cx, grid.height() - 1, cz);
        if (!floor.getType().isSolid()) {
            floor.setType(Material.COBBLESTONE);
        }
        Location spot = new Location(world, cx + 0.5, grid.height(), cz + 0.5);
        spot.setYaw(island.home().yaw());
        return spot;
    }

    private static Location highestSafe(World world, int x, int z, int height) {
        int top = Math.min(world.getMaxHeight() - 3, height + SEARCH_HEIGHT);
        int bottom = Math.max(1, height - SEARCH_HEIGHT);
        for (int y = top; y >= bottom; y--) {
            Location feet = new Location(world, x + 0.5, y, z + 0.5);
            if (isSafe(feet)) {
                return feet;
            }
        }
        return null;
    }

    /** Solid, harmless ground under the feet and room for the body and head. */
    public static boolean isSafe(Location feet) {
        World world = feet.getWorld();
        if (world == null || feet.getBlockY() < 1 || feet.getBlockY() > world.getMaxHeight() - 2) {
            return false;
        }
        Block body = feet.getBlock();
        Block below = body.getRelative(0, -1, 0);
        Block head = body.getRelative(0, 1, 0);
        return isGround(below.getType()) && isRoom(body.getType()) && isRoom(head.getType());
    }

    static boolean isGround(Material type) {
        return type.isSolid() && !isHarmful(type);
    }

    static boolean isRoom(Material type) {
        return !type.isSolid() && !isHarmful(type);
    }

    static boolean isHarmful(Material type) {
        return switch (type) {
            case LAVA, STATIONARY_LAVA, FIRE, CACTUS, WEB, PORTAL, ENDER_PORTAL -> true;
            default -> false;
        };
    }
}
