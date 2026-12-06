package com.akashic.hoshiekyblock.world;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Material;

/**
 * Recognizes portal frames, without touching the server: a nether portal frame of obsidian (any size vanilla
 * accepts, 2x3 to 21x21 inside, along x or z, corners optional) and the end portal's ring of 12 frames with an eye
 * in each. The plugin lights them itself in the island worlds, where Crucible ({@code allowNetherPortal: false}) and
 * 1.7.10 (an end portal outside dimension 0 removes itself) would not.
 */
public final class PortalFrames {

    /** Reads the world. */
    public interface Blocks {
        Material type(int x, int y, int z);

        int data(int x, int y, int z);
    }

    public record Pos(int x, int y, int z) {}

    /** The inside of a frame, bottom row first, and whether it lies along x (else along z). */
    public record NetherPortal(List<Pos> inside, boolean alongX) {}

    static final int MIN_WIDTH = 2;
    static final int MIN_HEIGHT = 3;
    static final int MAX_SIZE = 21;
    /** The eye bit of an end portal frame's data. */
    static final int EYE = 4;

    private PortalFrames() {}

    /** The frame whose inside holds {@code (x, y, z)}, or {@code null} if there is no complete one. */
    public static NetherPortal netherFrame(Blocks world, int x, int y, int z) {
        NetherPortal portal = netherFrame(world, x, y, z, true);
        return portal != null ? portal : netherFrame(world, x, y, z, false);
    }

    private static NetherPortal netherFrame(Blocks world, int x, int y, int z, boolean alongX) {
        int ax = alongX ? 1 : 0;
        int az = alongX ? 0 : 1;
        if (!empty(world.type(x, y, z))) {
            return null;
        }
        int bottom = y;
        while (y - bottom < MAX_SIZE && empty(world.type(x, bottom - 1, z))) {
            bottom--;
        }
        if (world.type(x, bottom - 1, z) != Material.OBSIDIAN) {
            return null;
        }
        int left = 0;
        while (left < MAX_SIZE && empty(world.type(x - ax * (left + 1), bottom, z - az * (left + 1)))) {
            left++;
        }
        int right = 0;
        while (right < MAX_SIZE && empty(world.type(x + ax * (right + 1), bottom, z + az * (right + 1)))) {
            right++;
        }
        int width = left + right + 1;
        if (width < MIN_WIDTH || width > MAX_SIZE) {
            return null;
        }
        int startX = x - ax * left;
        int startZ = z - az * left;
        int height = 0;
        while (height < MAX_SIZE && empty(world.type(startX, bottom + height, startZ))) {
            height++;
        }
        if (height < MIN_HEIGHT || height > MAX_SIZE) {
            return null;
        }
        List<Pos> inside = new ArrayList<>(width * height);
        for (int row = -1; row <= height; row++) {
            int py = bottom + row;
            for (int col = -1; col <= width; col++) {
                int px = startX + ax * col;
                int pz = startZ + az * col;
                boolean side = col == -1 || col == width;
                boolean cap = row == -1 || row == height;
                if (side && cap) {
                    continue; // corners are optional
                }
                Material type = world.type(px, py, pz);
                if (side || cap) {
                    if (type != Material.OBSIDIAN) {
                        return null;
                    }
                } else if (!empty(type)) {
                    return null;
                } else {
                    inside.add(new Pos(px, py, pz));
                }
            }
        }
        return new NetherPortal(inside, alongX);
    }

    private static boolean empty(Material type) {
        return type == Material.AIR || type == Material.FIRE;
    }

    /**
     * The center of a complete end portal ring that the frame at {@code (x, y, z)} belongs to (12 frames around a
     * 3x3 opening, every one with an eye), or {@code null}.
     */
    public static Pos endRingCenter(Blocks world, int x, int y, int z) {
        for (int cx = x - 2; cx <= x + 2; cx++) {
            for (int cz = z - 2; cz <= z + 2; cz++) {
                Pos center = new Pos(cx, y, cz);
                if (ring(center).contains(new Pos(x, y, z)) && completeRing(world, center)) {
                    return center;
                }
            }
        }
        return null;
    }

    private static boolean completeRing(Blocks world, Pos center) {
        for (Pos p : ring(center)) {
            if (world.type(p.x(), p.y(), p.z()) != Material.ENDER_PORTAL_FRAME
                || (world.data(p.x(), p.y(), p.z()) & EYE) == 0) {
                return false;
            }
        }
        for (Pos p : endOpening(center)) {
            Material type = world.type(p.x(), p.y(), p.z());
            if (type != Material.AIR && type != Material.ENDER_PORTAL) {
                return false;
            }
        }
        return true;
    }

    /** The 12 frames around {@code center}. */
    static List<Pos> ring(Pos center) {
        List<Pos> ring = new ArrayList<>(12);
        for (int d = -1; d <= 1; d++) {
            ring.add(new Pos(center.x() + d, center.y(), center.z() - 2));
            ring.add(new Pos(center.x() + d, center.y(), center.z() + 2));
            ring.add(new Pos(center.x() - 2, center.y(), center.z() + d));
            ring.add(new Pos(center.x() + 2, center.y(), center.z() + d));
        }
        return ring;
    }

    /** The 3x3 opening the portal fills. */
    public static List<Pos> endOpening(Pos center) {
        List<Pos> opening = new ArrayList<>(9);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                opening.add(new Pos(center.x() + dx, center.y(), center.z() + dz));
            }
        }
        return opening;
    }
}
