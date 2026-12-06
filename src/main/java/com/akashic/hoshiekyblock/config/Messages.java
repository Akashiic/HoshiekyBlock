package com.akashic.hoshiekyblock.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

import com.akashic.hoshiekyblock.text.ChatCenter;
import com.akashic.hoshiekyblock.text.Text;

/**
 * {@code mensagens.yml}: every text players see. Keys missing from the server's file fall back to the copy inside
 * the jar (and are reported once), so updating the plugin never shows a blank message.
 */
public final class Messages {

    private final YamlConfiguration file;
    private final YamlConfiguration defaults;
    private final Logger logger;
    private final String prefix;
    /** Spaces as wide as the prefix: where the second row of a long message starts. */
    private final String indent;
    private final Set<String> reported = new HashSet<>();

    public Messages(YamlConfiguration file, YamlConfiguration defaults, Logger logger) {
        this.file = file;
        this.defaults = defaults;
        this.logger = logger;
        this.prefix = Text.colorize(lookup("prefixo"));
        this.indent = " ".repeat(Math.max(0, Math.round(ChatCenter.width(prefix) / 4f)));
    }

    /** Placeholders from pairs: {@code ph("jogador", name, "dono", owner)}. */
    public static Map<String, String> ph(String... pairs) {
        if (pairs.length % 2 != 0) {
            throw new IllegalArgumentException("pares incompletos");
        }
        if (pairs.length == 0) {
            return Collections.emptyMap();
        }
        Map<String, String> map = new HashMap<>(pairs.length);
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }

    public String prefix() {
        return prefix;
    }

    /** A single-line text, colored, placeholders filled. */
    public String text(String key, String... pairs) {
        return Text.colorize(Text.replace(lookup(key), ph(pairs)));
    }

    /** A multi-line text (a YAML list, or a single string). */
    public List<String> lines(String key, String... pairs) {
        Map<String, String> placeholders = ph(pairs);
        List<String> raw = file.isList(key) ? file.getStringList(key) : null;
        if (raw == null) {
            if (file.isString(key)) {
                raw = List.of(file.getString(key));
            } else {
                report(key);
                raw = defaults.isList(key) ? defaults.getStringList(key) : List.of(defaults.getString(key, key));
            }
        }
        List<String> out = new ArrayList<>(raw.size());
        for (String line : raw) {
            out.add(Text.colorize(Text.replace(line, placeholders)));
        }
        return out;
    }

    /**
     * Sends a chat message with the prefix. An empty message in the file means "do not send". A message too wide for
     * the default 320px chat is broken between words, the next rows lined up after the prefix, instead of letting the
     * client cut it anywhere.
     */
    public void chat(CommandSender to, String key, String... pairs) {
        String text = text(key, pairs);
        if (!text.isEmpty()) {
            for (String row : ChatCenter.wrapWords(prefix + text, ChatCenter.LIMIT, indent)) {
                to.sendMessage(row);
            }
        }
    }

    /** Whether the key has a text (on the server's file or in the jar's copy), without reporting it missing. */
    public boolean has(String key) {
        return file.isString(key) || defaults.isString(key);
    }

    private String lookup(String key) {
        String value = file.getString(key);
        if (value != null) {
            return value;
        }
        report(key);
        return defaults.getString(key, key);
    }

    private void report(String key) {
        if (reported.add(key)) {
            logger.warning("mensagens.yml não tem '" + key + "'; usando o texto padrão do plugin.");
        }
    }
}
