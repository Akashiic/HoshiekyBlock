package com.akashic.hoshiekyblock.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import com.akashic.hoshiekyblock.world.PortalFrames;

/** The nether and end islands in the jar: they parse, and their portals are portals the plugin recognizes. */
class DimensionModelsTest {

    private static Blueprint model(String id) throws Exception {
        try (InputStream in = DimensionModelsTest.class.getResourceAsStream("/modelos/" + id + ".yml")) {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            return BlueprintParser.parse(id, yaml);
        }
    }

    /** The model's blocks as a world, every name a real 1.7.10 material; {@code asAir} reads as air. */
    private static PortalFrames.Blocks world(Blueprint b, Material asAir, int eyeBit) {
        Map<PortalFrames.Pos, Material> types = new HashMap<>();
        Map<PortalFrames.Pos, Integer> datas = new HashMap<>();
        for (BlockPlacement p : b.blocks()) {
            Material type = Material.valueOf(p.block().material());
            assertTrue(type.isBlock(), type + " is not a block");
            PortalFrames.Pos pos = new PortalFrames.Pos(p.dx(), p.dy(), p.dz());
            types.put(pos, type == asAir ? Material.AIR : type);
            datas.put(pos, p.block().data() | (type == Material.ENDER_PORTAL_FRAME ? eyeBit : 0));
        }
        return new PortalFrames.Blocks() {
            @Override
            public Material type(int x, int y, int z) {
                return types.getOrDefault(new PortalFrames.Pos(x, y, z), Material.AIR);
            }

            @Override
            public int data(int x, int y, int z) {
                return datas.getOrDefault(new PortalFrames.Pos(x, y, z), 0);
            }
        };
    }

    private static void arrivesOnSolidGroundAwayFromPortals(Blueprint b, PortalFrames.Blocks w) {
        Blueprint.Offset home = b.home().orElseThrow();
        assertTrue(w.type(home.dx(), home.dy() - 1, home.dz()).isSolid(), "solid ground under the arrival");
        assertEquals(Material.AIR, w.type(home.dx(), home.dy(), home.dz()));
        assertEquals(Material.AIR, w.type(home.dx(), home.dy() + 1, home.dz()));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    Material near = w.type(home.dx() + dx, home.dy() + dy, home.dz() + dz);
                    assertFalse(near == Material.PORTAL || near == Material.ENDER_PORTAL, "a portal next to the arrival");
                }
            }
        }
    }

    @Test
    void netherIslandHasALitPortalHomeAndAnEmptyEndRing() throws Exception {
        Blueprint b = model("nether");
        assertTrue(b.chest().isPresent());
        PortalFrames.Blocks real = world(b, null, 0);
        arrivesOnSolidGroundAwayFromPortals(b, real);

        BlockPlacement portal = b.blocks().stream().filter(p -> p.block().material().equals("PORTAL")).findFirst()
            .orElseThrow();
        PortalFrames.NetherPortal frame = PortalFrames.netherFrame(world(b, Material.PORTAL, 0), portal.dx(),
            portal.dy(), portal.dz());
        assertNotNull(frame, "the portal home sits in a complete obsidian frame");
        assertEquals(portal.block().data() == 1, frame.alongX(), "the portal's data matches its frame");
        assertEquals(b.blocks().stream().filter(p -> p.block().material().equals("PORTAL")).count(),
            frame.inside().size(), "the whole inside is lit");

        BlockPlacement anyFrame = b.blocks().stream()
            .filter(p -> p.block().material().equals("ENDER_PORTAL_FRAME")).findFirst().orElseThrow();
        assertEquals(12, b.blocks().stream().filter(p -> p.block().material().equals("ENDER_PORTAL_FRAME")).count());
        assertEquals(null, PortalFrames.endRingCenter(real, anyFrame.dx(), anyFrame.dy(), anyFrame.dz()),
            "empty frames do not open");
        assertNotNull(PortalFrames.endRingCenter(world(b, null, 4), anyFrame.dx(), anyFrame.dy(), anyFrame.dz()),
            "twelve eyes open it");
    }

    @Test
    void endIslandHasAWayBack() throws Exception {
        Blueprint b = model("end");
        assertTrue(b.chest().isPresent());
        arrivesOnSolidGroundAwayFromPortals(b, world(b, null, 0));
        assertEquals(9, b.blocks().stream().filter(p -> p.block().material().equals("ENDER_PORTAL")).count());
        assertTrue(b.reach() <= 8, "reach " + b.reach());
    }
}
