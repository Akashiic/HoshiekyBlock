package com.akashic.hoshiekyblock.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ShapesTest {

    @Test
    void ringPointsLieOnTheCircle() {
        double[][] ring = Shapes.ring(12, 2.5, 0.3);
        assertEquals(12, ring.length);
        for (double[] p : ring) {
            assertEquals(2.5, Math.hypot(p[0], p[1]), 1e-9);
        }
    }

    @Test
    void spherePointsAreUnitVectorsFromPoleToPole() {
        double[][] s = Shapes.sphere(30);
        for (double[] v : s) {
            assertEquals(1.0, Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]), 1e-9);
        }
        assertEquals(1.0, s[0][1], 1e-9);
        assertEquals(-1.0, s[29][1], 1e-9);
    }

    @Test
    void notePitchesMatchTheNoteBlockScale() {
        assertEquals(0.5f, Shapes.notePitch(0), 1e-6);
        assertEquals(1.0f, Shapes.notePitch(12), 1e-6);
        assertEquals(2.0f, Shapes.notePitch(24), 1e-6);
        assertEquals(1.498307f, Shapes.notePitch(19), 1e-5);
        assertEquals(2.0f, Shapes.notePitch(99), 1e-6);
    }
}
