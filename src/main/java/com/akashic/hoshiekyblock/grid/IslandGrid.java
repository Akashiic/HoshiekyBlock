package com.akashic.hoshiekyblock.grid;

/**
 * Where islands sit: cell {@code (x, z)} has its island centered on block {@code (x * spacing, height, z * spacing)}
 * and protected over the square of side {@code 2 * radius + 1} around it. The cell that owns a block is the nearest
 * center, so between two islands there are always {@code spacing - 2 * radius - 1} unclaimed blocks. Pure.
 *
 * @param spacing blocks between the centers of two neighbor islands
 * @param radius  protection reach from the center, in blocks (a square)
 * @param height  y of the island's surface
 */
public record IslandGrid(int spacing, int radius, int height) {

    /** Smallest protection radius accepted. */
    public static final int MIN_RADIUS = 8;
    /** Fewest unclaimed blocks required between two protected squares. */
    public static final int MIN_GAP = 16;

    public IslandGrid {
        if (radius < MIN_RADIUS) {
            throw new IllegalArgumentException("raio-protecao deve ser pelo menos " + MIN_RADIUS + ": " + radius);
        }
        if (spacing < 2 * radius + 1 + MIN_GAP) {
            throw new IllegalArgumentException("distancia deve ser pelo menos 2 * raio-protecao + " + (1 + MIN_GAP)
                + " (" + (2 * radius + 1 + MIN_GAP) + "): " + spacing);
        }
        if (spacing > 100_000) {
            throw new IllegalArgumentException("distancia grande demais: " + spacing);
        }
    }

    public int centerX(GridPosition cell) {
        return Math.multiplyExact(cell.x(), spacing);
    }

    public int centerZ(GridPosition cell) {
        return Math.multiplyExact(cell.z(), spacing);
    }

    /** The cell whose center is nearest to the block column {@code (blockX, blockZ)}. */
    public GridPosition cellAt(int blockX, int blockZ) {
        int half = spacing / 2;
        return new GridPosition(Math.floorDiv(blockX + half, spacing), Math.floorDiv(blockZ + half, spacing));
    }

    /** Whether the block column lies in the protected square of {@code cell}. */
    public boolean isProtected(GridPosition cell, int blockX, int blockZ) {
        return Math.abs((long) blockX - centerX(cell)) <= radius && Math.abs((long) blockZ - centerZ(cell)) <= radius;
    }
}
