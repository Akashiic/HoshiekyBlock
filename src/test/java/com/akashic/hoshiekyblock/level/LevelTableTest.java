package com.akashic.hoshiekyblock.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class LevelTableTest {

    private static LevelTable table(String yaml, List<String> warnings) throws Exception {
        YamlConfiguration file = new YamlConfiguration();
        file.loadFromString(yaml);
        return LevelTable.read(file, warnings);
    }

    @Test
    void theBundledFileIsValid() throws Exception {
        List<String> warnings = new ArrayList<>();
        try (InputStream in = LevelTableTest.class.getResourceAsStream("/niveis.yml")) {
            table(new String(in.readAllBytes(), StandardCharsets.UTF_8), warnings);
        }
        assertEquals(List.of(), warnings);
    }

    @Test
    void valuesLimitsAndLevels() throws Exception {
        List<String> warnings = new ArrayList<>();
        LevelTable t = table("""
            pontos-por-nivel: 100
            outros-blocos: 2
            blocos:
              COBBLESTONE: 1
              DIAMOND_BLOCK: 300
              WOOL: 2
              WOOL:14: 5
              nada_disso: 3
            limites:
              COBBLESTONE: 50
            """, warnings);
        assertEquals(1, warnings.size(), "the unknown block is reported");
        assertEquals(300, t.value(57, 0));
        assertEquals(5, t.value(35, 14));
        assertEquals(2, t.value(35, 3));
        assertEquals(2, t.value(1, 0), "unlisted blocks take outros-blocos");
        assertEquals(0, t.value(9, 0), "water never counts");
        assertEquals(0, t.value(0, 0));

        Map<Integer, Long> counts = new HashMap<>();
        counts.put(LevelTable.key(4, 0), 500L); // cobblestone, capped at 50
        counts.put(LevelTable.key(57, 0), 2L);
        counts.put(LevelTable.key(10, 0), 999L); // lava
        assertEquals(50 + 600, t.points(counts));
        List<LevelTable.Contribution> top = t.contributions(counts);
        assertEquals(57, top.get(0).id(), "the most valuable first");
        assertEquals(50, top.get(1).counted());
        assertEquals(500, top.get(1).count());
        assertEquals(6, t.level(650));
        assertEquals(0, t.level(-5));
        assertTrue(top.stream().noneMatch(c -> c.id() == 10));
    }
}
