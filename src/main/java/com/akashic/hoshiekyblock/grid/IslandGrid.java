package com.akashic.hoshiekyblock.grid;

/**
 * How islands are laid out: new ones {@code spacing} blocks apart ({@link IslandPlacer}), at {@code height}, each
 * protected over the square of side {@code 2 * radius + 1} around its center. Existing islands keep their center
 * and height when these change. Pure.
 *
 * @param spacing blocks between the centers of two neighbor islands (for new islands)
 * @param radius  protection reach from the center, in blocks (a square)
 * @param height  y of a new island's surface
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
}
