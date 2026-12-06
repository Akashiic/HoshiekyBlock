package com.akashic.hoshiekyblock.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class GeneratorTableTest {

    private static GeneratorTable read(String yaml, List<String> warnings) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return GeneratorTable.read(config.getConfigurationSection("niveis"), warnings);
    }

    @Test
    void rollsInOrderAndKeepsCobblestoneForTheRest() throws Exception {
        List<String> warnings = new ArrayList<>();
        GeneratorTable table = read("""
            niveis:
              1:
                COAL_ORE: 3
                IRON_ORE: 1
              3:
                DIAMOND_ORE: 0.5
            """, warnings);
        assertTrue(warnings.isEmpty(), warnings::toString);
        assertEquals(3, table.maxLevel());
        assertEquals(Material.COAL_ORE, table.roll(1, 0).block().material());
        assertEquals(Material.COAL_ORE, table.roll(1, 2.99).block().material());
        assertEquals(Material.IRON_ORE, table.roll(1, 3.5).block().material());
        assertNull(table.roll(1, 4), "the other 96% stay cobblestone");
        assertEquals(Material.COAL_ORE, table.roll(2, 1).block().material(), "level 2 uses level 1");
        assertEquals(Material.DIAMOND_ORE, table.roll(9, 0.2).block().material(), "above the top uses the top");
    }

    @Test
    void readsDataAndNumericIds() throws Exception {
        List<String> warnings = new ArrayList<>();
        GeneratorTable table = read("""
            niveis:
              1:
                "WOOL:14": 1
                "16": 1
            """, warnings);
        assertTrue(warnings.isEmpty(), warnings::toString);
        GeneratorTable.Drop wool = table.roll(1, 0.5);
        assertEquals(Material.WOOL, wool.block().material());
        assertEquals(14, wool.block().data());
        assertEquals("WOOL_14", wool.block().key());
        assertEquals(Material.COAL_ORE, table.roll(1, 1.5).block().material());
    }

    @Test
    void reportsMistakesAndScalesOverflow() throws Exception {
        List<String> warnings = new ArrayList<>();
        GeneratorTable table = read("""
            niveis:
              1:
                NOT_A_BLOCK: 5
                DIAMOND: 5
                COAL_ORE: 150
                IRON_ORE: 50
              zero:
                COAL_ORE: 1
            """, warnings);
        assertEquals(4, warnings.size(), warnings::toString);
        double total = table.drops(1).stream().mapToDouble(GeneratorTable.Drop::chance).sum();
        assertEquals(100, total, 1e-9);
        assertEquals(Material.IRON_ORE, table.roll(1, 99).block().material());
    }

    @Test
    void emptyConfigOnlyMakesCobblestone() throws Exception {
        List<String> warnings = new ArrayList<>();
        GeneratorTable table = read("outra: 1\n", warnings);
        assertEquals(1, warnings.size());
        assertNull(table.roll(1, 0));
    }
}
