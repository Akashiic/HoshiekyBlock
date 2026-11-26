package com.akashic.hoshiekyblock.blueprint;

/**
 * One block of a blueprint, relative to the island's center column and surface: {@code dy = 0} is the surface
 * layer, below it the island's underside, above it what grows on it.
 */
public record BlockPlacement(int dx, int dy, int dz, BlockSpec block) {

    /** The stage of the build this block belongs to, for the progress shown to the player. */
    public Stage stage() {
        if (dy < 0) {
            return Stage.TERRAIN;
        }
        return dy == 0 ? Stage.SURFACE : Stage.NATURE;
    }

    /** Stages of an island's construction, in order. */
    public enum Stage {
        /** Stone and dirt under the surface. */
        TERRAIN,
        /** The surface layer. */
        SURFACE,
        /** Tree, plants and chest. */
        NATURE
    }
}
