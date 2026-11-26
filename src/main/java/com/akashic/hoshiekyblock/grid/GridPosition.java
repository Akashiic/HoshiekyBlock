package com.akashic.hoshiekyblock.grid;

/** A cell of the island grid: cell {@code (x, z)} has its island centered at {@code (x * spacing, z * spacing)}. */
public record GridPosition(int x, int z) {

    /** Both coordinates in one long, for hash keys. */
    public long key() {
        return key(x, z);
    }

    public static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    /** Chebyshev ring around the origin: 0 for the origin, 1 for its 8 neighbors, and so on. */
    public int ring() {
        return Math.max(Math.abs(x), Math.abs(z));
    }
}
