package com.akashic.hoshiekyblock.grid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class IslandGridTest {

    private final IslandGrid grid = new IslandGrid(400, 75, 100);

    @Test
    void cellOfEveryBlockIsTheNearestCenter() {
        for (int x = -1000; x <= 1000; x += 13) {
            for (int z = -1000; z <= 1000; z += 17) {
                GridPosition cell = grid.cellAt(x, z);
                long dx = Math.abs((long) x - grid.centerX(cell));
                long dz = Math.abs((long) z - grid.centerZ(cell));
                assertTrue(dx <= 200 && dz <= 200, x + "," + z + " -> " + cell);
            }
        }
        assertEquals(new GridPosition(0, 0), grid.cellAt(-200, 199));
        assertEquals(new GridPosition(-1, 1), grid.cellAt(-201, 200));
    }

    @Test
    void protectionIsTheSquareAroundTheCenter() {
        GridPosition cell = new GridPosition(2, -3);
        int cx = grid.centerX(cell);
        int cz = grid.centerZ(cell);
        assertTrue(grid.isProtected(cell, cx + 75, cz - 75));
        assertFalse(grid.isProtected(cell, cx + 76, cz));
        assertFalse(grid.isProtected(cell, cx, cz - 76));
        // Every protected block maps back to its own cell: squares never overlap.
        for (int dx = -75; dx <= 75; dx += 5) {
            assertEquals(cell, grid.cellAt(cx + dx, cz + 75));
            assertEquals(cell, grid.cellAt(cx - 75, cz + dx));
        }
    }

    @Test
    void rejectsGridsWhereIslandsWouldTouch() {
        assertThrows(IllegalArgumentException.class, () -> new IslandGrid(160, 75, 100));
        assertThrows(IllegalArgumentException.class, () -> new IslandGrid(400, 4, 100));
        new IslandGrid(2 * 75 + 1 + IslandGrid.MIN_GAP, 75, 100);
    }
}
