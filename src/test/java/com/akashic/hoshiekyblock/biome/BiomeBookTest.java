package com.akashic.hoshiekyblock.biome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.bukkit.block.Biome;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class BiomeBookTest {

    @Test
    void theBundledFileIsValid() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        try (InputStream in = BiomeBookTest.class.getResourceAsStream("/biomas.yml")) {
            yaml.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        List<String> warnings = new ArrayList<>();
        BiomeBook book = BiomeBook.read(yaml, warnings);
        assertEquals(List.of(), warnings);
        assertTrue(book.options().size() >= 8);
        assertEquals(Biome.PLAINS, book.option("planicies").biome());
        assertEquals(0xA77BCA, book.option("cogumelos").color());
        assertEquals(2, book.option("cogumelos").cost().size());
        assertEquals(book.option("deserto"), book.of(Biome.DESERT));
        assertEquals(10, book.cooldownMinutes());
    }

    @Test
    void badEntriesAreReported() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("biomas.a.bioma", "NADA");
        yaml.set("biomas.b.bioma", "HELL");
        yaml.set("biomas.c.bioma", "forest");
        yaml.set("biomas.c.cor", "verde");
        List<String> warnings = new ArrayList<>();
        BiomeBook book = BiomeBook.read(yaml, warnings);
        assertEquals(3, warnings.size(), warnings.toString());
        assertEquals(List.of("c"), book.options().stream().map(BiomeBook.Option::id).toList());
        assertEquals(Biome.FOREST, book.option("c").biome());
    }
}
