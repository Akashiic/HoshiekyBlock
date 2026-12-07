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
        Map.entry("premios", "§fgerador nível §b4 §8+ §f51 crafts novos"), Map.entry("tempo", "6d 23h"),
        Map.entry("feitos", "1.234"), Map.entry("vezes", "999"), Map.entry("limite", "999"),
        Map.entry("hora", "06h30"), Map.entry("desafio", "quebra-pedras"), Map.entry("horas", "23"),
        Map.entry("minutos", "59"), Map.entry("dias", "6"), Map.entry("bioma", "Ilha de cogumelos"));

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
        for (String section : List.of("missoes", "gerador", "desafios", "bioma")) {
            ConfigurationSection s = yaml.getConfigurationSection(section);
            for (String key : s.getKeys(false)) {
                if (skip.stream().anyMatch(key::startsWith)) {
                    continue;
                }
                List<String> values = s.isList(key) ? s.getStringList(key) : List.of(s.getString(key, ""));
                for (String value : values) {
                    // In the challenges, {etapa} is a stage number; in the missions, a stage name.
                    String line = prefix + Text.colorize(fill((section.equals("desafios") || section.equals("bioma"))
                        ? value.replace("{etapa}", "4") : value));
                    if (!ChatCenter.fits(line)) {
                        wide.add(section + "." + key + " (" + ChatCenter.width(line) + "px)");
                    }
                }
            }
        }
        // A biome row: the longest name with the longest state.
        for (String state : List.of("estado-trancado", "estado-escolher", "estado-faltando")) {
            String left = Text.colorize(fill(yaml.getString("bioma.linha-atual").replace("{nome}",
                "Ilha de cogumelos")));
            String right = Text.colorize(fill(yaml.getString("bioma." + state).replace("{etapa}", "4")));
            int gap = (ChatCenter.LIMIT - 32) - ChatCenter.width(left) - ChatCenter.width(right);
            if (gap < 8) {
                wide.add("bioma." + state + " (espaço de " + gap + "px)");
            }
        }
        // A challenge row: the longest name with the longest state.
        for (String state : List.of("estado-espera", "estado-trancado", "estado-pronto")) {
            String left = Text.colorize(fill(yaml.getString("desafios.linha-pronta").replace("{nome}",
                "Quebra-pedras do Nether")));
            String right = Text.colorize(fill(yaml.getString("desafios." + state).replace("{etapa}", "4")));
            int gap = (ChatCenter.LIMIT - 32) - ChatCenter.width(left) - ChatCenter.width(right);
            if (gap < 8) {
                wide.add("desafios." + state + " (espaço de " + gap + "px)");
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

    /**
     * The level card and the ranking: centered lines fit the chat, and a row (name at the left, value at the right)
     * keeps a gap between the two with the longest names and big numbers.
     */
    @Test
    void levelAndRankingTextsFitTheChat() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        try (InputStream in = ChatLayoutTest.class.getResourceAsStream("/mensagens.yml")) {
            yaml.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        String prefix = Text.colorize(yaml.getString("prefixo"));
        Map<String, String> big = Map.ofEntries(Map.entry("dono", "Akashiic_Longo12"), Map.entry("jogador",
            "Akashiic_Longo12"), Map.entry("posicao", "1.234"), Map.entry("nivel", "12.345"),
            Map.entry("proximo", "12.346"), Map.entry("pontos", "1.234.567"), Map.entry("faltam", "99"),
            Map.entry("cheia", "■".repeat(20)), Map.entry("vazia", ""), Map.entry("quantidade", "12.345"),
            Map.entry("minutos", "20"), Map.entry("quando", "há 59 min"), Map.entry("segundos", "60"),
            Map.entry("bloco", "Minério de esmeralda"), Map.entry("lugar", Text.colorize("&7999º")));
        List<String> wide = new ArrayList<>();
        // Centered or plain lines, without the prefix.
        for (String key : List.of("nivel.titulo", "nivel.nivel", "nivel.barra", "nivel.falta", "nivel.blocos-titulo",
            "nivel.sem-blocos", "nivel.sem-detalhes", "nivel.quando", "top.titulo", "top.subtitulo", "top.vazio",
            "top.sua", "top.sua-fora", "top.rodape", "top.rodape-manual")) {
            String line = Text.colorize(fill(yaml.getString(key, ""), big));
            if (!ChatCenter.fits(line)) {
                wide.add(key + " (" + ChatCenter.width(line) + "px)");
            }
        }
        String island = fill(yaml.getString("nivel.ilha"), Map.of("dono", "Akashiic_Longo12", "posicao",
            fill(yaml.getString("nivel.posicao"), big)));
        if (!ChatCenter.fits(Text.colorize(island))) {
            wide.add("nivel.ilha");
        }
        // Chat notices, with the prefix.
        for (String key : List.of("nivel.calculando", "nivel.sem-ilha-jogador", "nivel.nunca", "nivel.subiu")) {
            String line = prefix + Text.colorize(fill(yaml.getString(key, ""), big));
            if (!ChatCenter.fits(line)) {
                wide.add(key + " (" + ChatCenter.width(line) + "px)");
            }
        }
        // Rows: left part from 16px, right part ending 16px before the edge, at least 8px apart.
        String blockLeft = Text.colorize(fill(yaml.getString("nivel.bloco"), big));
        String blockRight = Text.colorize(fill(yaml.getString("nivel.bloco-pontos"), big));
        String topLeft = Text.colorize(fill(yaml.getString("top.linha-sua"), big));
        String topRight = Text.colorize(fill(yaml.getString("top.nivel"), big));
        for (String[] row : List.of(new String[] {"nivel.bloco", blockLeft, blockRight},
            new String[] {"top.linha", topLeft, topRight})) {
            int gap = (ChatCenter.LIMIT - 32) - ChatCenter.width(row[1]) - ChatCenter.width(row[2]);
            if (gap < 8) {
                wide.add(row[0] + " (espaço de " + gap + "px)");
            }
        }
        // The two buttons side by side.
        String buttons = Text.colorize(yaml.getString("nivel.botao-top") + "   " + yaml.getString(
            "nivel.botao-recalcular"));
        if (!ChatCenter.fits(buttons)) {
            wide.add("nivel.botao-*");
        }
        assertTrue(wide.isEmpty(), "passam de 320px: " + wide);
    }

    private static String fill(String text, Map<String, String> values) {
        Matcher m = Pattern.compile("\\{(\\w+)}").matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(out, Matcher.quoteReplacement(values.getOrDefault(m.group(1), m.group())));
        }
        return m.appendTail(out).toString();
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
