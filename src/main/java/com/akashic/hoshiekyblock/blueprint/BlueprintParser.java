package com.akashic.hoshiekyblock.blueprint;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.bukkit.configuration.ConfigurationSection;

/**
 * Reads an island model. The layers are horizontal slices seen from above, bottom first; each character is a block
 * of the palette, {@code .} (or a space) is air and {@code @} is air where players arrive. Rows go north to south
 * (+z), columns west to east (+x).
 *
 * <pre>
 * nome: "Ilha Clássica"
 * paleta:
 *   'g': GRASS
 *   'L': LOG
 *   'C': CHEST:5
 * centro: { x: 5, z: 5 }   # column and row of the island's center (default: the middle of the layers)
 * superficie: 4            # the layer (0 = first) placed at the island's height (default: the layer under '@')
 * casa-yaw: 135            # optional: direction faced on arrival (default: towards the chest, else the center)
 * bau: [ "LAVA_BUCKET", "ICE 2" ]
 * camadas:
 *   - |
 *     .ggg.
 * </pre>
 *
 * Every error names the layer, row and column it was found at. Pure apart from the Bukkit configuration types.
 */
public final class BlueprintParser {

    /** Air. */
    public static final char AIR = '.';
    /** Air where players arrive. */
    public static final char HOME = '@';

    private BlueprintParser() {}

    public static Blueprint parse(String id, ConfigurationSection root) {
        String name = root.getString("nome", id);

        Map<Character, BlockSpec> palette = parsePalette(root.getConfigurationSection("paleta"));

        List<String> layers = root.getStringList("camadas");
        if (layers.isEmpty()) {
            throw new IllegalArgumentException("'camadas' está vazio: o modelo precisa de pelo menos uma camada");
        }
        List<List<String>> rows = new ArrayList<>(layers.size());
        int width = 0;
        int depth = 0;
        for (String layer : layers) {
            List<String> layerRows = splitRows(layer);
            rows.add(layerRows);
            depth = Math.max(depth, layerRows.size());
            for (String row : layerRows) {
                width = Math.max(width, row.length());
            }
        }
        if (width == 0) {
            throw new IllegalArgumentException("todas as camadas estão vazias");
        }

        int centerX = width / 2;
        int centerZ = depth / 2;
        ConfigurationSection center = root.getConfigurationSection("centro");
        if (center != null) {
            centerX = center.getInt("x", centerX);
            centerZ = center.getInt("z", centerZ);
        }

        List<BlockPlacement> blocks = new ArrayList<>();
        int[] home = null;
        for (int layer = 0; layer < rows.size(); layer++) {
            List<String> layerRows = rows.get(layer);
            for (int row = 0; row < layerRows.size(); row++) {
                String line = layerRows.get(row);
                for (int col = 0; col < line.length(); col++) {
                    char c = line.charAt(col);
                    if (c == AIR || c == ' ') {
                        continue;
                    }
                    if (c == HOME) {
                        if (home != null) {
                            throw new IllegalArgumentException(where(layer, row, col)
                                + "'@' aparece mais de uma vez (só pode haver um ponto de chegada)");
                        }
                        home = new int[] {col, layer, row};
                        continue;
                    }
                    if (c == '\t') {
                        throw new IllegalArgumentException(where(layer, row, col) + "tabulação não é permitida");
                    }
                    BlockSpec block = palette.get(c);
                    if (block == null) {
                        throw new IllegalArgumentException(where(layer, row, col) + "'" + c
                            + "' não está na paleta");
                    }
                    blocks.add(new BlockPlacement(col, layer, row, block));
                }
            }
        }
        if (blocks.isEmpty()) {
            throw new IllegalArgumentException("o modelo não tem nenhum bloco");
        }

        int surface;
        if (root.contains("superficie")) {
            surface = root.getInt("superficie");
        } else if (home != null) {
            surface = home[1] - 1;
        } else {
            surface = 0;
        }
        if (surface < 0 || surface >= rows.size()) {
            throw new IllegalArgumentException("'superficie' deve estar entre 0 e " + (rows.size() - 1) + ": "
                + surface);
        }

        List<BlockPlacement> relative = new ArrayList<>(blocks.size());
        int reach = 0;
        for (BlockPlacement b : blocks) {
            BlockPlacement r = new BlockPlacement(b.dx() - centerX, b.dy() - surface, b.dz() - centerZ, b.block());
            reach = Math.max(reach, Math.max(Math.abs(r.dx()), Math.abs(r.dz())));
            relative.add(r);
        }
        // Bottom to top; inside a layer, from the center out, so the island grows like it rises from a seed.
        relative.sort(Comparator.comparingInt(BlockPlacement::dy)
            .thenComparingInt(b -> b.dx() * b.dx() + b.dz() * b.dz())
            .thenComparingInt(BlockPlacement::dz)
            .thenComparingInt(BlockPlacement::dx));

        Optional<Blueprint.Offset> homeOffset = Optional.empty();
        if (home != null) {
            Blueprint.Offset h = new Blueprint.Offset(home[0] - centerX, home[1] - surface, home[2] - centerZ);
            reach = Math.max(reach, Math.max(Math.abs(h.dx()), Math.abs(h.dz())));
            homeOffset = Optional.of(h);
        }

        List<ItemSpec> items = new ArrayList<>();
        for (String item : root.getStringList("bau")) {
            items.add(ItemSpec.parse(item));
        }
        if (items.size() > 27) {
            throw new IllegalArgumentException("'bau' tem " + items.size() + " itens; um baú comporta 27");
        }

        float yaw;
        if (root.contains("casa-yaw")) {
            yaw = (float) root.getDouble("casa-yaw");
        } else {
            yaw = homeOffset.map(h -> facing(h, relative)).orElse(0f);
        }

        Blueprint blueprint = new Blueprint(id, name, relative, homeOffset, yaw, items, reach);
        if (!items.isEmpty() && blueprint.chest().isEmpty()) {
            throw new IllegalArgumentException("'bau' tem itens, mas o modelo não tem nenhum baú (CHEST)");
        }
        return blueprint;
    }

    /**
     * Minecraft yaw that looks from {@code home} to the chest, or to the center when there is no chest: yaw 0 faces
     * +z (south), 90 faces -x (west), so {@code yaw = atan2(-dx, dz)}.
     */
    static float facing(Blueprint.Offset home, List<BlockPlacement> blocks) {
        int tx = 0;
        int tz = 0;
        for (BlockPlacement b : blocks) {
            if (b.block().isChest()) {
                tx = b.dx();
                tz = b.dz();
                break;
            }
        }
        int dx = tx - home.dx();
        int dz = tz - home.dz();
        if (dx == 0 && dz == 0) {
            return 0f;
        }
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    private static Map<Character, BlockSpec> parsePalette(ConfigurationSection section) {
        if (section == null) {
            throw new IllegalArgumentException("'paleta' não foi encontrada");
        }
        Map<Character, BlockSpec> palette = new HashMap<>();
        for (String key : section.getKeys(false)) {
            if (key.length() != 1) {
                throw new IllegalArgumentException("paleta: a chave '" + key + "' deve ser um único caractere");
            }
            char c = key.charAt(0);
            if (c == AIR || c == HOME || c == ' ') {
                throw new IllegalArgumentException("paleta: '" + c + "' é reservado (ar ou ponto de chegada)");
            }
            String value = section.getString(key);
            if (value == null) {
                throw new IllegalArgumentException("paleta: '" + key + "' não tem bloco");
            }
            try {
                palette.put(c, BlockSpec.parse(value));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("paleta '" + key + "': " + e.getMessage(), e);
            }
        }
        if (palette.isEmpty()) {
            throw new IllegalArgumentException("'paleta' está vazia");
        }
        return palette;
    }

    /** The rows of a layer, without the trailing empty lines a YAML block leaves. */
    private static List<String> splitRows(String layer) {
        String[] lines = layer.replace("\r", "").split("\n", -1);
        int end = lines.length;
        while (end > 0 && lines[end - 1].isBlank()) {
            end--;
        }
        List<String> rows = new ArrayList<>(end);
        for (int i = 0; i < end; i++) {
            rows.add(lines[i].stripTrailing());
        }
        return rows;
    }

    private static String where(int layer, int row, int col) {
        return "camada " + layer + ", linha " + (row + 1) + ", coluna " + (col + 1) + ": ";
    }
}
