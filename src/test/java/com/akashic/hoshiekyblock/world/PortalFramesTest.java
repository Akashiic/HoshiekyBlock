package com.akashic.hoshiekyblock.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class PortalFramesTest {

    /** A world of air with the blocks put in it. */
    static final class FakeWorld implements PortalFrames.Blocks {
        final Map<PortalFrames.Pos, Material> types = new HashMap<>();
        final Map<PortalFrames.Pos, Integer> datas = new HashMap<>();

        void set(int x, int y, int z, Material type, int data) {
            types.put(new PortalFrames.Pos(x, y, z), type);
            datas.put(new PortalFrames.Pos(x, y, z), data);
        }

        @Override
        public Material type(int x, int y, int z) {
            return types.getOrDefault(new PortalFrames.Pos(x, y, z), Material.AIR);
        }

        @Override
        public int data(int x, int y, int z) {
            return datas.getOrDefault(new PortalFrames.Pos(x, y, z), 0);
        }
    }

    /** An obsidian frame with {@code width x height} inside, its bottom-left inside corner at (x, y, z). */
    static FakeWorld frame(int x, int y, int z, int width, int height, boolean alongX, boolean corners) {
        FakeWorld w = new FakeWorld();
        int ax = alongX ? 1 : 0;
        int az = alongX ? 0 : 1;
        for (int col = -1; col <= width; col++) {
            for (int row = -1; row <= height; row++) {
                boolean side = col == -1 || col == width;
                boolean cap = row == -1 || row == height;
                if ((side || cap) && (corners || !(side && cap))) {
                    w.set(x + ax * col, y + row, z + az * col, Material.OBSIDIAN, 0);
                }
            }
        }
        return w;
    }

    @Test
    void findsTheSmallestFrameWithoutCorners() {
        FakeWorld w = frame(10, 64, 5, 2, 3, true, false);
        PortalFrames.NetherPortal portal = PortalFrames.netherFrame(w, 11, 66, 5); // fire up in the right column
        assertNotNull(portal);
        assertTrue(portal.alongX());
        assertEquals(6, portal.inside().size());
        assertTrue(portal.inside().contains(new PortalFrames.Pos(10, 64, 5)));
        assertTrue(portal.inside().contains(new PortalFrames.Pos(11, 66, 5)));
    }

    @Test
    void findsBigFramesAlongZAndIgnoresFire() {
        FakeWorld w = frame(0, 100, 0, 4, 5, false, true);
        w.set(0, 100, 2, Material.FIRE, 0);
        PortalFrames.NetherPortal portal = PortalFrames.netherFrame(w, 0, 100, 2);
        assertNotNull(portal);
        assertFalse(portal.alongX());
        assertEquals(20, portal.inside().size());
    }

    @Test
    void refusesBrokenBlockedOrTooSmallFrames() {
        FakeWorld broken = frame(0, 64, 0, 2, 3, true, true);
        broken.set(-1, 65, 0, Material.AIR, 0); // a hole in the left side
        assertNull(PortalFrames.netherFrame(broken, 0, 64, 0));

        FakeWorld blocked = frame(0, 64, 0, 2, 3, true, true);
        blocked.set(1, 66, 0, Material.DIRT, 0);
        assertNull(PortalFrames.netherFrame(blocked, 0, 64, 0));

        assertNull(PortalFrames.netherFrame(frame(0, 64, 0, 1, 3, true, true), 0, 64, 0), "1 wide");
        assertNull(PortalFrames.netherFrame(frame(0, 64, 0, 2, 2, true, true), 0, 64, 0), "2 tall");
        assertNull(PortalFrames.netherFrame(new FakeWorld(), 0, 64, 0), "no frame at all");

        FakeWorld cobble = frame(0, 64, 0, 2, 3, true, true);
        cobble.set(0, 63, 0, Material.COBBLESTONE, 0);
        assertNull(PortalFrames.netherFrame(cobble, 0, 64, 0), "the frame has to be obsidian");
    }

    static FakeWorld ring(int cx, int y, int cz, int eyes) {
        FakeWorld w = new FakeWorld();
        int n = 0;
        for (PortalFrames.Pos p : PortalFrames.ring(new PortalFrames.Pos(cx, y, cz))) {
            w.set(p.x(), p.y(), p.z(), Material.ENDER_PORTAL_FRAME, n++ < eyes ? PortalFrames.EYE : 0);
        }
        return w;
    }

    @Test
    void endRingOpensOnlyWithTwelveEyes() {
        assertEquals(new PortalFrames.Pos(5, 70, 5), PortalFrames.endRingCenter(ring(5, 70, 5, 12), 5, 70, 3));
        assertEquals(new PortalFrames.Pos(5, 70, 5), PortalFrames.endRingCenter(ring(5, 70, 5, 12), 7, 70, 6));
        assertNull(PortalFrames.endRingCenter(ring(5, 70, 5, 11), 5, 70, 3));

        FakeWorld blocked = ring(5, 70, 5, 12);
        blocked.set(5, 70, 5, Material.STONE, 0);
        assertNull(PortalFrames.endRingCenter(blocked, 5, 70, 3), "something in the opening");
        assertEquals(9, PortalFrames.endOpening(new PortalFrames.Pos(0, 0, 0)).size());
    }
}
