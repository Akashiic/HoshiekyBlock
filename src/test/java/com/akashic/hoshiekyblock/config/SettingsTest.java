package com.akashic.hoshiekyblock.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import com.akashic.hoshiekyblock.world.Dimension;

class SettingsTest {

    @Test
    void dimensionsAreOnByDefaultOpeningAtStagesTwoAndFour() {
        Settings s = Settings.read(new YamlConfiguration());
        assertTrue(s.dimensions().nether().enabled());
        assertEquals("nether", s.dimensions().nether().blueprint());
        assertEquals(2, s.dimensions().of(Dimension.NETHER).stage());
        assertEquals(4, s.dimensions().of(Dimension.END).stage());
        assertEquals("end", s.dimensions().end().blueprint());
    }

    @Test
    void dimensionsReadTheirSection() throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString("""
            dimensoes:
              nether: { ativo: false, modelo: inferno, etapa: 0 }
              end: { modelo: "../fora", etapa: -3 }
            """);
        Settings s = Settings.read(c);
        assertFalse(s.dimensions().nether().enabled());
        assertEquals("inferno", s.dimensions().nether().blueprint());
        assertEquals(0, s.dimensions().nether().stage());
        assertEquals("end", s.dimensions().end().blueprint(), "a path is not a model name");
        assertEquals(0, s.dimensions().end().stage());
        assertEquals(2, s.warnings().stream().filter(w -> w.startsWith("dimensoes.")).count(), s.warnings().toString());
    }

    @Test
    void dimensionWorldsLiveInsideTheIslandWorld() {
        assertEquals("hoshieky_ilhas/dimensions/nether", Dimension.NETHER.worldName("hoshieky_ilhas"));
        assertEquals("hoshieky_ilhas/dimensions/the_end", Dimension.END.worldName("hoshieky_ilhas"));
        assertEquals(Dimension.END, Dimension.byKey("END"));
    }
}
