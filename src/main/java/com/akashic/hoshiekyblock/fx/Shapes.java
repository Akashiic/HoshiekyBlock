package com.akashic.hoshiekyblock.fx;

/** Point sets for particle shapes, as offsets from a center. Pure. */
public final class Shapes {

    /** The golden angle, {@code pi * (3 - sqrt(5))}, which spreads points evenly on a sphere. */
    static final double GOLDEN_ANGLE = Math.PI * (3 - Math.sqrt(5));

    private Shapes() {}

    /** {@code points} offsets {x, z} evenly spaced on a horizontal circle, the first at angle {@code phase}. */
    public static double[][] ring(int points, double radius, double phase) {
        double[][] out = new double[points][];
        for (int i = 0; i < points; i++) {
            double a = phase + 2 * Math.PI * i / points;
            out[i] = new double[] {Math.cos(a) * radius, Math.sin(a) * radius};
        }
        return out;
    }

    /** {@code n} unit vectors {x, y, z} spread evenly over a sphere (Fibonacci lattice). */
    public static double[][] sphere(int n) {
        double[][] out = new double[n][];
        for (int i = 0; i < n; i++) {
            double y = n == 1 ? 0 : 1 - 2.0 * i / (n - 1);
            double r = Math.sqrt(Math.max(0, 1 - y * y));
            double a = GOLDEN_ANGLE * i;
            out[i] = new double[] {Math.cos(a) * r, y, Math.sin(a) * r};
        }
        return out;
    }

    /**
     * Pitch of a note block note: {@code 2^((n - 12) / 12)}, n from 0 (F#, pitch 0.5) to 24 (F#, pitch 2).
     */
    public static float notePitch(int note) {
        int n = Math.max(0, Math.min(24, note));
        return (float) Math.pow(2, (n - 12) / 12.0);
    }
}
