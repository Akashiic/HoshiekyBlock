package com.akashic.hoshiekyblock.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ConfigUpgradeTest {

    private static final Set<String> OPAQUE = Set.of("gerador.niveis");

    private static String resource(String name) throws IOException {
        try (InputStream in = ConfigUpgradeTest.class.getClassLoader().getResourceAsStream(name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static YamlConfiguration yaml(String text) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(text);
        return config;
    }

    /** Every value of {@code old} is in {@code merged}, and every key of the jar too. */
    private static void assertKeeps(String jar, String old, String merged) throws Exception {
        YamlConfiguration o = yaml(old);
        YamlConfiguration m = yaml(merged);
        YamlConfiguration j = yaml(jar);
        for (String key : o.getKeys(true)) {
            if (!o.isConfigurationSection(key)) {
                assertEquals(o.get(key), m.get(key), key);
            }
        }
        for (String key : j.getKeys(true)) {
            assertTrue(m.contains(key), "faltou " + key);
        }
    }

    @Test
    void anOldConfigGetsTheNewOptionsAndKeepsItsValues() throws Exception {
        String jar = resource("config.yml");
        String old = resource("antigos/config-d70d48c.yml")
            .replace("distancia: 400", "distancia: 600")
            .replace("espera-segundos: 3", "espera-segundos: 5");
        ConfigUpgrade.Result result = ConfigUpgrade.merge(jar, old, OPAQUE);
        assertTrue(result.changed());
        assertTrue(result.added().contains("dimensoes"), result.added().toString());
        assertKeeps(jar, old, result.text());
        YamlConfiguration merged = yaml(result.text());
        assertEquals(600, merged.getInt("ilhas.distancia"));
        assertEquals(5, merged.getInt("teleporte.espera-segundos"));
        assertEquals(2, merged.getInt("dimensoes.nether.etapa"));
        assertTrue(result.text().contains("# Cada ilha ganha um pedaço do Nether"), "the jar's comments stay");
    }

    @Test
    void theOwnersGeneratorLevelsAreTakenWhole() throws Exception {
        String jar = resource("config.yml");
        String old = jar.substring(0, jar.indexOf("  niveis:")) + """
              niveis:
                1:
                  COAL_ORE: 50
                2:
                  DIAMOND_ORE: 50
            """ + jar.substring(jar.indexOf("\nobsidiana:")).replace("holograma-segundos: 30\n", "");
        ConfigUpgrade.Result result = ConfigUpgrade.merge(jar, old, OPAQUE);
        assertEquals(java.util.List.of("obsidiana.holograma-segundos"), result.added());
        YamlConfiguration merged = yaml(result.text());
        assertEquals(Set.of("1", "2"), merged.getConfigurationSection("gerador.niveis").getKeys(false));
        assertEquals(50, merged.getInt("gerador.niveis.2.DIAMOND_ORE"));
    }

    @Test
    void untouchedOldGeneratorChancesGetTheNewOnes() throws Exception {
        String jar = resource("config.yml");
        String old = resource("antigos/config-d70d48c.yml");
        ConfigUpgrade.Result result = ConfigUpgrade.merge(jar, old, OPAQUE,
            java.util.Map.of("gerador.niveis", java.util.List.of(resource("padroes-antigos/gerador-niveis.yml"))));
        assertTrue(result.added().contains("gerador.niveis"), result.added().toString());
        assertEquals(8, yaml(result.text()).getInt("gerador.niveis.1.COAL_ORE"));
        // Already new: nothing to do.
        ConfigUpgrade.Result again = ConfigUpgrade.merge(jar, result.text(), OPAQUE,
            java.util.Map.of("gerador.niveis", java.util.List.of(resource("padroes-antigos/gerador-niveis.yml"))));
        assertFalse(again.changed());
    }

    @Test
    void anOldMessagesFileKeepsItsTextsAndExtraKeys() throws Exception {
        String jar = resource("mensagens.yml");
        String old = resource("antigos/mensagens-d70d48c.yml")
            .replace("\nilha:\n", "\nilha:\n  minha-chave: \"&aSó minha\"\n");
        ConfigUpgrade.Result result = ConfigUpgrade.merge(jar, old, Set.of());
        assertTrue(result.changed());
        assertKeeps(jar, old, result.text());
        assertEquals("&aSó minha", yaml(result.text()).getString("ilha.minha-chave"));
    }

    @Test
    void anUpToDateFileIsLeftAlone() throws Exception {
        for (String name : new String[] {"config.yml", "mensagens.yml"}) {
            String jar = resource(name);
            ConfigUpgrade.Result result = ConfigUpgrade.merge(jar, jar, OPAQUE);
            assertFalse(result.changed(), name);
            assertEquals(jar.strip(), result.text().strip(), name + " comes out the same");
        }
    }
}
