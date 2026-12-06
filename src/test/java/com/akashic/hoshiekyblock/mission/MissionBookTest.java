package com.akashic.hoshiekyblock.mission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

class MissionBookTest {

    private static MissionBook read(String yaml, List<String> warnings) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(yaml);
        return MissionBook.read(config, warnings);
    }

    private static final String SMALL = """
        etapas:
          2:
            nome: "Segunda"
            gerador: 3
            missoes:
              ferro:
                entregar:
                  IRON_INGOT: 4
          1:
            nome: "Primeira"
            gerador: 2
            missoes:
              madeira:
                nome: "Lenhador"
                entregar:
                  LOG: 16
                recompensa:
                  itens:
                    "INK_SACK:15": 3
                  xp: 20
                  comandos:
                    - "say {jogador}"
              fornalha:
                so-mostrar: true
                entregar:
                  FURNACE: 1
        travas:
          FURNACE: 1
          "IRON_PICKAXE": 2
        """;

    @Test
    void readsStagesInOrder() throws Exception {
        List<String> warnings = new ArrayList<>();
        MissionBook book = read(SMALL, warnings);
        assertTrue(warnings.isEmpty(), warnings::toString);
        assertEquals(2, book.stages().size());
        assertEquals("Primeira", book.stages().get(0).name());
        assertEquals(2, book.stages().get(0).generatorLevel());
        MissionBook.Mission wood = book.mission("madeira");
        assertEquals("Lenhador", wood.name());
        assertEquals(Material.LOG, wood.deliver().get(0).item().material());
        assertEquals(ItemKey.ANY_DATA, wood.deliver().get(0).item().data());
        assertEquals(15, wood.reward().items().get(0).item().data());
        assertEquals(20, wood.reward().xp());
        assertEquals(List.of("say {jogador}"), wood.reward().commands());
        assertTrue(book.mission("fornalha").keep());
        assertEquals("ferro", book.mission("ferro").name(), "the id is the default name");
        assertEquals(0, book.stageIndexOf("madeira"));
        assertEquals(1, book.stageIndexOf("ferro"));
        assertEquals(-1, book.stageIndexOf("nada"));
    }

    @Test
    void progressesStageByStage() throws Exception {
        MissionBook book = read(SMALL, new ArrayList<>());
        assertEquals(0, book.currentIndex(Set.of()));
        assertEquals(0, book.currentIndex(Set.of("madeira")));
        assertEquals(1, book.currentIndex(Set.of("madeira", "fornalha")));
        assertEquals(2, book.currentIndex(Set.of("madeira", "fornalha", "ferro")));
        assertFalse(book.stageDone(1, Set.of("madeira", "fornalha")));
    }

    @Test
    void locksOpenWithTheirStage() throws Exception {
        MissionBook book = read(SMALL, new ArrayList<>());
        ItemStack furnace = new ItemStack(Material.FURNACE);
        ItemStack pickaxe = new ItemStack(Material.IRON_PICKAXE);
        assertNotNull(book.closedLock(furnace, Set.of()));
        assertNull(book.closedLock(furnace, Set.of("madeira", "fornalha")));
        assertNotNull(book.closedLock(pickaxe, Set.of("madeira", "fornalha")));
        assertNull(book.closedLock(pickaxe, Set.of("madeira", "fornalha", "ferro")));
        assertNull(book.closedLock(new ItemStack(Material.STICK), Set.of()));
        assertEquals(1, book.locksOf(2).size());
    }

    @Test
    void skipsMistakesAndKeepsTheRest() throws Exception {
        List<String> warnings = new ArrayList<>();
        MissionBook book = read("""
            etapas:
              x:
                missoes: {}
              1:
                missoes:
                  boa:
                    entregar:
                      DIRT: 1
                  ruim:
                    entregar:
                      NAO_EXISTE: 1
                  zero:
                    entregar:
                      DIRT: 0
              2:
                missoes:
                  boa:
                    entregar:
                      DIRT: 2
            travas:
              DIRT: 9
            """, warnings);
        assertEquals(1, book.stages().size());
        assertNotNull(book.mission("boa"));
        assertNull(book.mission("ruim"));
        assertFalse(book.hasLocks());
        assertEquals(8, warnings.size(), warnings::toString);
    }

    @Test
    void defaultFileReadsCleanly() throws Exception {
        List<String> warnings = new ArrayList<>();
        String yaml;
        try (InputStream in = MissionBookTest.class.getResourceAsStream("/missoes.yml")) {
            yaml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        MissionBook book = read(yaml, warnings);
        // Outside the server no mod exists: the Ex Nihilo locks come back as one line, not one per item.
        assertEquals(1, warnings.size(), warnings::toString);
        assertTrue(warnings.get(0).contains("exnihilo:sifting_table"), warnings::toString);
        assertTrue(warnings.get(0).contains("exastris:hammer_rf"), warnings::toString);
        assertEquals(4, book.stages().size());
        assertEquals(List.of(2, 3, 4, 0), book.stages().stream().map(MissionBook.Stage::generatorLevel).toList());
    }
}
