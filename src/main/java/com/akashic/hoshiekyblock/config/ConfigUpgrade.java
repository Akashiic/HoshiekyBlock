package com.akashic.hoshiekyblock.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Brings a server's YAML file (config.yml, mensagens.yml) up to the jar's layout without losing what the owner set.
 *
 * <p>The result is the jar's file, with its comments, in which every key the owner already had keeps the owner's
 * value; keys only the owner has (a custom item name, an old option) are kept at the end of their section. Bukkit's
 * own saving would drop every comment, so this works on the text: block-style YAML, a key per line, nested by
 * indentation, which is how the plugin's files are written. Sections in {@code opaque} (like {@code gerador.niveis},
 * whose keys are the owner's own list) are taken whole from the owner's file, unless they are exactly a default of
 * an older jar ({@code oldDefaults}): an owner who never touched them gets the new default.
 *
 * <p>The same goes for any key, given the files older jars shipped ({@code oldJars}): a text the owner left exactly as
 * an older jar had it takes the jar's new text (reported in {@link Result#updated()}); one the owner changed stays.
 */
public final class ConfigUpgrade {

    /**
     * The merged text, the keys (dotted paths) the owner's file did not have, and those that still had an older
     * jar's default and took the new one.
     */
    public record Result(String text, List<String> added, List<String> updated) {
        public Result(String text, List<String> added) {
            this(text, added, List.of());
        }

        public boolean changed() {
            return !added.isEmpty() || !updated.isEmpty();
        }
    }

    private static final class Node {
        final List<String> leading = new ArrayList<>(); // comments and blank lines above the key
        String header; // the key's own line
        int indent;
        String key;
        boolean map; // children are keys (otherwise the value is the header and the raw body lines)
        final List<String> body = new ArrayList<>();
        final List<Node> children = new ArrayList<>();
    }

    private ConfigUpgrade() {}

    public static Result merge(String jarText, String serverText, Set<String> opaque) {
        return merge(jarText, serverText, opaque, Map.of());
    }

    /**
     * @param oldDefaults for a dotted path, the sections older jars shipped there (YAML text of the section's
     *                    content, any indentation); comments and indentation are ignored in the comparison
     */
    public static Result merge(String jarText, String serverText, Set<String> opaque,
                               Map<String, List<String>> oldDefaults) {
        return merge(jarText, serverText, opaque, oldDefaults, List.of());
    }

    /** @param oldJars the whole files older jars shipped, to recognize texts the owner never changed */
    public static Result merge(String jarText, String serverText, Set<String> opaque,
                               Map<String, List<String>> oldDefaults, List<String> oldJars) {
        List<String> trailerOfJar = new ArrayList<>();
        List<Node> jar = parse(lines(jarText), -1, trailerOfJar);
        List<Node> server = parse(lines(serverText), -1, new ArrayList<>());
        List<List<Node>> olds = new ArrayList<>();
        for (String old : oldJars) {
            olds.add(parse(lines(old), -1, new ArrayList<>()));
        }
        List<String> out = new ArrayList<>();
        List<String> added = new ArrayList<>();
        List<String> updated = new ArrayList<>();
        merge(jar, server, olds, "", opaque, oldDefaults, out, added, updated);
        out.addAll(trailerOfJar);
        return new Result(String.join("\n", out) + "\n", Collections.unmodifiableList(added),
            Collections.unmodifiableList(updated));
    }

    private static void merge(List<Node> jar, List<Node> server, List<List<Node>> olds, String path,
                              Set<String> opaque, Map<String, List<String>> oldDefaults, List<String> out,
                              List<String> added, List<String> updated) {
        for (Node d : jar) {
            String here = path.isEmpty() ? d.key : path + "." + d.key;
            Node c = find(server, d.key);
            out.addAll(d.leading);
            List<Node> oldHere = new ArrayList<>();
            for (List<Node> old : olds) {
                Node o = find(old, d.key);
                if (o != null) {
                    oldHere.add(o);
                }
            }
            if (c == null) {
                emitValue(d, 0, out);
                added.add(here);
            } else if (isOldDefault(c, oldDefaults.get(here)) && !sameContent(c, d)) {
                emitValue(d, 0, out);
                added.add(here);
            } else if (d.map && c.map && !opaque.contains(here)) {
                out.add(d.header);
                List<List<Node>> oldChildren = new ArrayList<>();
                for (Node o : oldHere) {
                    if (o.map) {
                        oldChildren.add(o.children);
                    }
                }
                merge(d.children, c.children, oldChildren, here, opaque, oldDefaults, out, added, updated);
            } else if (!whole(c).equals(whole(d)) && oldHere.stream().anyMatch(o -> whole(o).equals(whole(c)))) {
                emitValue(d, 0, out); // the owner never changed it: the new default
                updated.add(here);
            } else {
                emitValue(c, d.indent - c.indent, out); // the owner's value, at the jar's indentation
            }
        }
        for (Node c : server) {
            if (find(jar, c.key) == null) {
                int shift = jar.isEmpty() ? 0 : jar.get(0).indent - c.indent;
                for (String line : c.leading) {
                    out.add(shift(line, shift));
                }
                emitValue(c, shift, out);
            }
        }
    }

    private static boolean isOldDefault(Node owner, List<String> olds) {
        if (olds == null) {
            return false;
        }
        List<String> mine = content(owner);
        for (String old : olds) {
            if (normalize(lines(old)).equals(mine)) {
                return true;
            }
        }
        return false;
    }

    /** The key's line and everything under it, without comments, blank lines or indentation. */
    private static List<String> whole(Node n) {
        List<String> lines = new ArrayList<>();
        emitValue(n, 0, lines);
        return normalize(lines);
    }

    private static boolean sameContent(Node a, Node b) {
        return content(a).equals(content(b));
    }

    /** The section's lines below its key, without comments, blank lines or indentation. */
    private static List<String> content(Node n) {
        List<String> lines = new ArrayList<>();
        emitValue(n, 0, lines);
        return normalize(lines.subList(1, lines.size()));
    }

    private static List<String> normalize(List<String> lines) {
        List<String> out = new ArrayList<>();
        for (String line : lines) {
            if (!filler(line)) {
                out.add(line.trim());
            }
        }
        return out;
    }

    private static Node find(List<Node> nodes, String key) {
        for (Node n : nodes) {
            if (n.key.equals(key)) {
                return n;
            }
        }
        return null;
    }

    private static void emitValue(Node n, int shift, List<String> out) {
        out.add(shift(n.header, shift));
        for (String line : n.body) {
            out.add(shift(line, shift));
        }
        for (Node child : n.children) {
            for (String line : child.leading) {
                out.add(shift(line, shift));
            }
            emitValue(child, shift, out);
        }
    }

    private static String shift(String line, int by) {
        if (by == 0 || line.isBlank()) {
            return line;
        }
        if (by > 0) {
            return " ".repeat(by) + line;
        }
        int strip = Math.min(-by, indent(line));
        return line.substring(strip);
    }

    // ---------------------------------------------------------------- parsing

    private static List<String> lines(String text) {
        List<String> lines = new ArrayList<>(List.of(text.replace("\r\n", "\n").split("\n", -1)));
        while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
            lines.remove(lines.size() - 1);
        }
        return lines;
    }

    private static int indent(String line) {
        int i = 0;
        while (i < line.length() && line.charAt(i) == ' ') {
            i++;
        }
        return i;
    }

    private static boolean filler(String line) {
        String t = line.trim();
        return t.isEmpty() || t.startsWith("#");
    }

    private static boolean listItem(String line) {
        String t = line.trim();
        return t.equals("-") || t.startsWith("- ");
    }

    /**
     * Reads the keys of one level from {@code lines}. Comments and blank lines after the last key that do not
     * belong to it go to {@code trailer}.
     */
    private static List<Node> parse(List<String> lines, int parentIndent, List<String> trailer) {
        List<Node> nodes = new ArrayList<>();
        List<String> pending = new ArrayList<>();
        int i = 0;
        while (i < lines.size()) {
            String line = lines.get(i);
            if (filler(line)) {
                pending.add(line);
                i++;
                continue;
            }
            Node n = new Node();
            n.leading.addAll(pending);
            pending.clear();
            n.header = line;
            n.indent = indent(line);
            n.key = keyOf(line.trim());
            // Everything deeper than the key, or a list item at its own indentation, belongs to it.
            List<String> own = new ArrayList<>();
            int j = i + 1;
            while (j < lines.size()) {
                String next = lines.get(j);
                if (filler(next) || indent(next) > n.indent || (indent(next) == n.indent && listItem(next))) {
                    own.add(next);
                    j++;
                } else {
                    break;
                }
            }
            // Trailing comments/blank lines go to whatever comes next.
            int end = own.size();
            while (end > 0 && filler(own.get(end - 1))) {
                end--;
            }
            List<String> giveBack = new ArrayList<>(own.subList(end, own.size()));
            own = new ArrayList<>(own.subList(0, end));
            String value = valueOf(line.trim());
            String firstContent = own.stream().filter(l -> !filler(l)).findFirst().orElse(null);
            if (value.isEmpty() && firstContent != null && !listItem(firstContent)) {
                n.map = true;
                List<String> childTrailer = new ArrayList<>();
                n.children.addAll(parse(own, n.indent, childTrailer));
                giveBack.addAll(0, childTrailer);
            } else {
                n.body.addAll(own);
            }
            nodes.add(n);
            pending.addAll(giveBack);
            i = j;
        }
        trailer.addAll(pending);
        return nodes;
    }

    static String keyOf(String trimmed) {
        if (trimmed.startsWith("'") || trimmed.startsWith("\"")) {
            int close = trimmed.indexOf(trimmed.charAt(0), 1);
            if (close > 0) {
                return trimmed.substring(1, close);
            }
        }
        int colon = colon(trimmed);
        return colon < 0 ? trimmed : trimmed.substring(0, colon).trim();
    }

    private static String valueOf(String trimmed) {
        int colon = colon(trimmed);
        if (colon < 0) {
            return "";
        }
        String value = trimmed.substring(colon + 1).trim();
        return value.startsWith("#") ? "" : value;
    }

    /** The colon that ends the key: followed by a space or the end of the line, outside quotes. */
    private static int colon(String trimmed) {
        int start = 0;
        if (trimmed.startsWith("'") || trimmed.startsWith("\"")) {
            int close = trimmed.indexOf(trimmed.charAt(0), 1);
            start = close < 0 ? 0 : close + 1;
        }
        for (int k = start; k < trimmed.length(); k++) {
            if (trimmed.charAt(k) == ':' && (k + 1 == trimmed.length() || trimmed.charAt(k + 1) == ' ')) {
                return k;
            }
        }
        return -1;
    }
}
