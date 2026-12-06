package com.akashic.hoshiekyblock.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ChatLayoutTest {

    @Test
    void measuresLikeTheClient() {
        assertEquals(9, ChatCenter.width('✦'), "✦ comes from the unicode pages");
        assertEquals(4, ChatCenter.width('●'), "●");
        assertEquals(6, ChatCenter.width('ã'), "ã is in ascii.png");
        assertEquals(7, ChatCenter.width('■'), "■");
        assertEquals(8, ChatCenter.width('中'), "unknown glyphs count wide");
    }

    @Test
    void wrapsBetweenWordsKeepingTheColour() {
        String text = "§7uma frase §fbem comprida §7que não cabe numa linha só do chat de trezentos e vinte "
            + "pixels de largura, então ela precisa ser quebrada";
        List<String> rows = ChatCenter.wrapWords(text, ChatCenter.LIMIT, "  ");
        assertTrue(rows.size() > 1);
        for (String row : rows) {
            assertTrue(ChatCenter.fits(row), row);
        }
        assertTrue(rows.get(1).startsWith("  §7"), rows.get(1));
        assertEquals(Text.strip(text).replace(" ", ""), Text.strip(String.join("", rows)).replace(" ", ""),
            "no word lost");
    }

    @Test
    void centersOnTheMiddle() {
        String line = "§b§l✦ §f§lMISSÕES §b§l✦";
        int middle = ChatCenter.centerPadding(line) * 4 + ChatCenter.width(line) / 2;
        assertTrue(Math.abs(middle - ChatCenter.CHAT_CENTER) <= 2, "middle at " + middle);
    }

    /** Placeholders filled with long, realistic values. */
    private static final Map<String, String> SAMPLE = Map.ofEntries(Map.entry("dono", "Akashiic_Longo"),
        Map.entry("jogador", "Akashiic_Longo"), Map.entry("nome", "Mesa de Encantamento"), Map.entry("numero", "4"),
        Map.entry("total", "16"), Map.entry("feitas", "16"), Map.entry("cheia", "■".repeat(20)),
        Map.entry("vazia", ""), Map.entry("quantidade", "64"), Map.entry("item", "Barra de ferro"),
        Map.entry("tem", "64"), Map.entry("precisa", "64"), Map.entry("xp", "150"), Map.entry("nivel", "4"),
        Map.entry("maximo", "4"), Map.entry("missao", "mesa"), Map.entry("bloco", "uma esmeralda"),
        Map.entry("minerio", "Lápis-lazúli"), Map.entry("chance", "0,15%"),
        Map.entry("recompensa", "§e+ §f64x Barra de ferro"), Map.entry("etapa", "Primeiros Passos"),
        Map.entry("dimensao", "§cNether"),
        Map.entry("premios", "§fgerador nível §b4 §8+ §f51 crafts novos"));

    /**
     * Every line of the missions and generator texts fits the default chat with the prefix: the panel never breaks a
     * row and the short notices stay on one line. (Longer chat messages are wrapped by Messages#chat anyway; the
     * centered texts with a free description, and the hover tooltips, are left out.)
     */
    @Test
    void missionAndGeneratorTextsFitTheChat() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        try (InputStream in = ChatLayoutTest.class.getResourceAsStream("/mensagens.yml")) {
            yaml.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        String prefix = Text.colorize(yaml.getString("prefixo"));
        List<String> wide = new ArrayList<>();
        List<String> skip = List.of("etapa-descricao", "crafts-liberados", "pronta-barra", "craft-travado", "acao",
            "dica-", "item-", "recompensa-", "gerador-", "minerios", "itens", "nomes");
        for (String section : List.of("missoes", "gerador")) {
            ConfigurationSection s = yaml.getConfigurationSection(section);
            for (String key : s.getKeys(false)) {
                if (skip.stream().anyMatch(key::startsWith)) {
                    continue;
                }
                List<String> values = s.isList(key) ? s.getStringList(key) : List.of(s.getString(key, ""));
                for (String value : values) {
                    String line = prefix + Text.colorize(fill(value));
                    if (!ChatCenter.fits(line)) {
                        wide.add(section + "." + key + " (" + ChatCenter.width(line) + "px)");
                    }
                }
            }
        }
        assertTrue(wide.isEmpty(), "passam de 320px: " + wide);
    }

    /** The dimension notices (action bar with a chat fallback, and the lines of the stage card) fit too. */
    @Test
    void dimensionTextsFitTheChat() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        try (InputStream in = ChatLayoutTest.class.getResourceAsStream("/mensagens.yml")) {
            yaml.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        String prefix = Text.colorize(yaml.getString("prefixo"));
        List<String> wide = new ArrayList<>();
        for (String key : List.of("criando", "construindo", "trancada", "desligada", "fora-da-ilha",
            "liberado.nether", "liberado.end")) {
            String line = prefix + Text.colorize(fill(yaml.getString("dimensoes." + key, "")));
            if (!ChatCenter.fits(line)) {
                wide.add(key + " (" + ChatCenter.width(line) + "px)");
            }
        }
        assertTrue(wide.isEmpty(), "passam de 320px: " + wide);
    }

    private static String fill(String text) {
        Matcher m = Pattern.compile("\\{(\\w+)}").matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(out, Matcher.quoteReplacement(SAMPLE.getOrDefault(m.group(1), m.group())));
        }
        return m.appendTail(out).toString();
    }
}
