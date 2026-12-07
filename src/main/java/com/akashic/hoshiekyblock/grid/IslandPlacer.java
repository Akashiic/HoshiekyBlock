package com.akashic.hoshiekyblock.grid;

/**
 * Where a new island goes: the first spot of the spiral, at the configured spacing, that is at least that far (on
 * both axes) from every island already there. Islands keep the place they were created at, so after the spacing
 * changes the old ones stay put and new ones go around them. Pure.
 */
public final class IslandPlacer {

    /** Answers whether some island (or an island still being erased) has its center that close. */
    @FunctionalInterface
    public interface Occupied {
        /** Whether an island center lies less than {@code distance} blocks from {@code (x, z)} on both axes. */
        boolean near(int x, int z, int distance);
    }

    private IslandPlacer() {}

    /** The center (x, z) of the next island. Index 0, the world spawn, is never used. */
    public static int[] next(int spacing, Occupied occupied) {
        for (long index = 1; index <= SpiralGrid.MAX_INDEX; index++) {
            GridPosition cell = SpiralGrid.position(index);
            int x = Math.multiplyExact(cell.x(), spacing);
            int z = Math.multiplyExact(cell.z(), spacing);
            if (!occupied.near(x, z, spacing)) {
                return new int[] {x, z};
            }
        }
        throw new IllegalStateException("não há mais lugar para ilhas");
    }
}
