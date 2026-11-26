package com.akashic.hoshiekyblock.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class BlueprintParserTest {

    private static YamlConfiguration yaml(String text) throws InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(text);
        return yaml;
    }

    private static Blueprint bundled() throws IOException, InvalidConfigurationException {
        try (InputStream in = BlueprintParserTest.class.getResourceAsStream("/modelos/padrao.yml")) {
            return BlueprintParser.parse("padrao", yaml(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
        }
    }

    @Test
    void bundledModelIsTheClassicIsland() throws Exception {
        Blueprint b = bundled();
        assertEquals("Ilha Clássica", b.name());
        assertEquals(11, b.chestItems().size());
        assertTrue(b.reach() <= 5, "reach " + b.reach());

        // The chest sits on the surface, right next to the trunk, under the leaves.
        BlockPlacement chest = b.chest().orElseThrow();
        assertEquals(1, chest.dy());
        assertEquals(5, chest.block().data());
        assertTrue(b.blocks().stream().anyMatch(p -> p.block().material().equals("LOG") && p.dy() == 1
            && Math.abs(p.dx() - chest.dx()) + Math.abs(p.dz() - chest.dz()) == 1), "trunk next to the chest");
        assertTrue(b.blocks().stream().anyMatch(p -> p.block().material().equals("LEAVES") && p.dx() == chest.dx()
            && p.dz() == chest.dz() && p.dy() > chest.dy()), "leaves above the chest");

        // The player arrives on grass, with air above, looking at the chest.
        Blueprint.Offset home = b.home().orElseThrow();
        assertEquals(1, home.dy());
        assertTrue(b.blocks().stream().anyMatch(p -> p.dx() == home.dx() && p.dz() == home.dz() && p.dy() == 0
            && p.block().material().equals("GRASS")));
        assertFalse(b.blocks().stream().anyMatch(p -> p.dx() == home.dx() && p.dz() == home.dz()
            && (p.dy() == 1 || p.dy() == 2)));
        double expected = Math.toDegrees(Math.atan2(-(chest.dx() - home.dx()), chest.dz() - home.dz()));
        assertEquals(expected, b.homeYaw(), 1e-4);

        // Bedrock at the very bottom of the center column.
        BlockPlacement bottom = b.blocks().get(0);
        assertEquals(-4, bottom.dy());
        assertTrue(b.blocks().stream().anyMatch(p -> p.block().material().equals("BEDROCK") && p.dx() == 0
            && p.dz() == 0 && p.dy() == -4));
    }

    @Test
    void bundledModelBuildsBottomUpWithNoFloatingSandOrPlants() throws Exception {
        Blueprint b = bundled();
        int lastDy = Integer.MIN_VALUE;
        Set<String> solid = new HashSet<>();
        for (BlockPlacement p : b.blocks()) {
            assertTrue(p.dy() >= lastDy, "built out of order at " + p);
            lastDy = p.dy();
            solid.add(p.dx() + "," + p.dy() + "," + p.dz());
        }
        for (BlockPlacement p : b.blocks()) {
            String m = p.block().material();
            boolean needsSupport = m.equals("SAND") || m.equals("LONG_GRASS") || m.equals("RED_ROSE")
                || m.equals("YELLOW_FLOWER");
            if (needsSupport) {
                assertTrue(solid.contains(p.dx() + "," + (p.dy() - 1) + "," + p.dz()), m + " floats at " + p);
            }
        }
    }

    @Test
    void offsetsAreRelativeToCenterAndSurface() throws Exception {
        Blueprint b = BlueprintParser.parse("t", yaml("""
            paleta:
              'x': STONE
              'C': CHEST:3
            centro: { x: 1, z: 1 }
            superficie: 1
            bau: [ "DIRT 5", "INK_SACK:15" ]
            camadas:
              - |
                ...
                .x.
              - |
                x.C
                .@.
            """));
        assertEquals(List.of(
            new BlockPlacement(0, -1, 0, new BlockSpec("STONE", 0)),
            new BlockPlacement(-1, 0, -1, new BlockSpec("STONE", 0)),
            new BlockPlacement(1, 0, -1, new BlockSpec("CHEST", 3))), b.blocks());
        assertEquals(new Blueprint.Offset(0, 0, 0), b.home().orElseThrow());
        assertEquals(List.of(new ItemSpec("DIRT", 0, 5), new ItemSpec("INK_SACK", 15, 1)), b.chestItems());
        assertEquals(1, b.reach());
    }

    @Test
    void errorsNameLayerRowAndColumn() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> BlueprintParser.parse("t",
            yaml("""
                paleta:
                  'x': STONE
                camadas:
                  - |
                    x.
                    .q
                """)));
        assertEquals("camada 0, linha 2, coluna 2: 'q' não está na paleta", e.getMessage());

        e = assertThrows(IllegalArgumentException.class, () -> BlueprintParser.parse("t", yaml("""
            paleta:
              ab: STONE
            camadas: [ "a" ]
            """)));
        assertTrue(e.getMessage().contains("único caractere"), e.getMessage());

        e = assertThrows(IllegalArgumentException.class, () -> BlueprintParser.parse("t", yaml("""
            paleta: { 'x': STONE }
            camadas: [ "@x@" ]
            """)));
        assertTrue(e.getMessage().contains("mais de uma vez"), e.getMessage());

        e = assertThrows(IllegalArgumentException.class, () -> BlueprintParser.parse("t", yaml("""
            paleta: { 'x': STONE }
            bau: [ "DIRT" ]
            camadas: [ "x" ]
            """)));
        assertTrue(e.getMessage().contains("nenhum baú"), e.getMessage());
    }

    @Test
    void specsParseAndValidate() {
        assertEquals(new BlockSpec("LOG", 2), BlockSpec.parse(" log:2 "));
        assertEquals(new BlockSpec("1", 0), BlockSpec.parse("1"));
        assertThrows(IllegalArgumentException.class, () -> BlockSpec.parse("WOOL:16"));
        assertThrows(IllegalArgumentException.class, () -> BlockSpec.parse("WOOL:x"));
        assertEquals(new ItemSpec("INK_SACK", 15, 3), ItemSpec.parse("INK_SACK:15 3"));
        assertThrows(IllegalArgumentException.class, () -> ItemSpec.parse("DIRT 65"));
        assertThrows(IllegalArgumentException.class, () -> ItemSpec.parse("DIRT 1 2"));
        assertTrue(new BlockSpec("CHEST", 4).isChest());
        assertFalse(new BlockSpec("ENDER_CHEST", 0).isChest());
    }
}
