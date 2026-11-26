package com.akashic.hoshiekyblock.grid;

/**
 * A square spiral that numbers every grid cell: index 0 is the origin, then ring 1 (indices 1 to 8), ring 2 (9 to
 * 24)... Ring {@code k >= 1} holds the indices {@code [(2k-1)^2, (2k+1)^2)}, {@code 8k} cells walked counterclockwise
 * (seen from above, +x east and +z south) starting at {@code (k, 1-k)}:
 *
 * <pre>
 *   side 0, m in [0, 2k):   (k,           1-k+m)        east side, going south
 *   side 1, m in [2k, 4k):  (k-1-(m-2k),  k)            south side, going west
 *   side 2, m in [4k, 6k):  (-k,          k-1-(m-4k))   west side, going north
 *   side 3, m in [6k, 8k):  (1-k+(m-6k),  -k)           north side, going east
 * </pre>
 *
 * where {@code m = index - (2k-1)^2}. {@link #position} and {@link #indexOf} are exact inverses (integer math only),
 * so islands fill the world outwards from the center without gaps. Pure.
 */
public final class SpiralGrid {

    /** Largest index handled: a ring stays well inside {@code int} coordinates. */
    public static final long MAX_INDEX = 4_000_000_000L;

    private SpiralGrid() {}

    /** The cell numbered {@code index}. */
    public static GridPosition position(long index) {
        if (index < 0 || index > MAX_INDEX) {
            throw new IllegalArgumentException("index out of range: " + index);
        }
        if (index == 0) {
            return new GridPosition(0, 0);
        }
        long s = isqrt(index);
        long k = (s + 1) / 2; // (2k-1)^2 <= index < (2k+1)^2
        long m = index - (2 * k - 1) * (2 * k - 1);
        long side = m / (2 * k);
        long t = m % (2 * k);
        long x;
        long z;
        if (side == 0) {
            x = k;
            z = 1 - k + t;
        } else if (side == 1) {
            x = k - 1 - t;
            z = k;
        } else if (side == 2) {
            x = -k;
            z = k - 1 - t;
        } else {
            x = 1 - k + t;
            z = -k;
        }
        return new GridPosition(Math.toIntExact(x), Math.toIntExact(z));
    }

    /** The index of {@code cell}: the inverse of {@link #position}. */
    public static long indexOf(GridPosition cell) {
        long x = cell.x();
        long z = cell.z();
        long k = Math.max(Math.abs(x), Math.abs(z));
        if (k == 0) {
            return 0;
        }
        long base = (2 * k - 1) * (2 * k - 1);
        long m;
        if (x == k && z > -k) {
            m = z - (1 - k);
        } else if (z == k) {
            m = 2 * k + (k - 1 - x);
        } else if (x == -k) {
            m = 4 * k + (k - 1 - z);
        } else {
            m = 6 * k + (x - (1 - k));
        }
        return base + m;
    }

    /** Exact floor of the square root of {@code n >= 0}. */
    static long isqrt(long n) {
        long r = (long) Math.sqrt((double) n);
        // Compare by division: r * r could overflow near Long.MAX_VALUE.
        while (r > 0 && r > n / r) {
            r--;
        }
        while (r + 1 <= n / (r + 1)) {
            r++;
        }
        return r;
    }
}
