package com.akashic.hoshiekyblock.grid;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class IslandGridTest {

    @Test
    void rejectsGridsWhereIslandsWouldTouch() {
        assertThrows(IllegalArgumentException.class, () -> new IslandGrid(160, 75, 100));
        assertThrows(IllegalArgumentException.class, () -> new IslandGrid(400, 4, 100));
        new IslandGrid(2 * 75 + 1 + IslandGrid.MIN_GAP, 75, 100);
    }

    private static IslandPlacer.Occupied occupied(List<int[]> centers) {
        return (x, z, d) -> centers.stream().anyMatch(c -> Math.abs(c[0] - x) < d && Math.abs(c[1] - z) < d);
    }

    @Test
    void anEmptyWorldStartsNextToTheSpawn() {
        assertArrayEquals(new int[] {800, 0}, IslandPlacer.next(800, occupied(List.of())));
    }

    @Test
    void newIslandsKeepTheNewSpacingFromTheOldOnes() {
        // Nine islands made 400 apart, then the spacing goes up to 800.
        List<int[]> centers = new ArrayList<>();
        for (long i = 1; i <= 9; i++) {
            GridPosition cell = SpiralGrid.position(i);
            centers.add(new int[] {cell.x() * 400, cell.z() * 400});
        }
        for (int n = 0; n < 30; n++) {
            int[] next = IslandPlacer.next(800, occupied(centers));
            for (int[] other : centers) {
                assertTrue(Math.max(Math.abs(other[0] - next[0]), Math.abs(other[1] - next[1])) >= 800,
                    next[0] + "," + next[1] + " perto de " + other[0] + "," + other[1]);
            }
            centers.add(next);
        }
    }

    @Test
    void aSmallerSpacingFillsTheGaps() {
        List<int[]> centers = new ArrayList<>(List.of(new int[] {800, 0}, new int[] {800, 800}));
        assertArrayEquals(new int[] {400, 0}, IslandPlacer.next(400, occupied(centers)));
    }
}
