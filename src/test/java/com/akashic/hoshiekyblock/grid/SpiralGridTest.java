package com.akashic.hoshiekyblock.grid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class SpiralGridTest {

    @Test
    void firstCellsWalkTheFirstRing() {
        assertEquals(new GridPosition(0, 0), SpiralGrid.position(0));
        assertEquals(new GridPosition(1, 0), SpiralGrid.position(1));
        assertEquals(new GridPosition(1, 1), SpiralGrid.position(2));
        assertEquals(new GridPosition(0, 1), SpiralGrid.position(3));
        assertEquals(new GridPosition(-1, 1), SpiralGrid.position(4));
        assertEquals(new GridPosition(-1, 0), SpiralGrid.position(5));
        assertEquals(new GridPosition(-1, -1), SpiralGrid.position(6));
        assertEquals(new GridPosition(0, -1), SpiralGrid.position(7));
        assertEquals(new GridPosition(1, -1), SpiralGrid.position(8));
        assertEquals(new GridPosition(2, -1), SpiralGrid.position(9));
    }

    @Test
    void fillsEachSquareCompletelyWithoutRepeats() {
        // Indices [0, (2k+1)^2) cover exactly the square of rings 0..k.
        for (int k = 0; k <= 30; k++) {
            int side = 2 * k + 1;
            Set<GridPosition> seen = new HashSet<>();
            for (long i = 0; i < (long) side * side; i++) {
                GridPosition p = SpiralGrid.position(i);
                assertTrue(p.ring() <= k, "index " + i + " left ring " + k);
                assertTrue(seen.add(p), "index " + i + " repeats " + p);
            }
            assertEquals(side * side, seen.size());
        }
    }

    @Test
    void neighboursInTheSpiralAreNeighboursOnTheGrid() {
        for (long i = 1; i < 20_000; i++) {
            GridPosition a = SpiralGrid.position(i);
            GridPosition b = SpiralGrid.position(i + 1);
            int step = Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z());
            assertEquals(1, step, "index " + i + " -> " + (i + 1) + ": " + a + " -> " + b);
        }
    }

    @Test
    void indexOfInvertsPosition() {
        for (long i = 0; i < 200_000; i++) {
            assertEquals(i, SpiralGrid.indexOf(SpiralGrid.position(i)));
        }
        for (long i : new long[] {999_999_999L, 1_234_567_890L, SpiralGrid.MAX_INDEX}) {
            assertEquals(i, SpiralGrid.indexOf(SpiralGrid.position(i)));
        }
    }

    @Test
    void isqrtIsExactAroundPerfectSquares() {
        for (long r = 0; r < 100_000; r += 7) {
            long sq = r * r;
            assertEquals(r, SpiralGrid.isqrt(sq));
            if (sq > 0) {
                assertEquals(r - 1, SpiralGrid.isqrt(sq - 1));
            }
            assertEquals(r, SpiralGrid.isqrt(sq + 2 * r));
        }
        long big = 3_037_000_499L; // floor(sqrt(Long.MAX_VALUE))
        assertEquals(big, SpiralGrid.isqrt(big * big));
    }

    @Test
    void rejectsOutOfRange() {
        assertThrows(IllegalArgumentException.class, () -> SpiralGrid.position(-1));
        assertThrows(IllegalArgumentException.class, () -> SpiralGrid.position(SpiralGrid.MAX_INDEX + 1));
    }
}
