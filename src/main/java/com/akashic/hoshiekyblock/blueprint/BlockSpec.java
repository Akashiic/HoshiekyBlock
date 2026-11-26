package com.akashic.hoshiekyblock.blueprint;

import java.util.Locale;

/**
 * A block as written in a blueprint's palette: a material name of the server ({@code GRASS}, {@code LOG}, a mod
 * block's name) or a numeric id, and its data value (0 to 15). Written {@code NAME} or {@code NAME:data}.
 */
public record BlockSpec(String material, int data) {

    public BlockSpec {
        if (material == null || material.isBlank()) {
            throw new IllegalArgumentException("material vazio");
        }
        if (data < 0 || data > 15) {
            throw new IllegalArgumentException("data deve estar entre 0 e 15: " + data);
        }
        material = material.trim().toUpperCase(Locale.ROOT);
    }

    /** Parses {@code NAME} or {@code NAME:data}. */
    public static BlockSpec parse(String text) {
        String trimmed = text.trim();
        int colon = trimmed.lastIndexOf(':');
        if (colon < 0) {
            return new BlockSpec(trimmed, 0);
        }
        String name = trimmed.substring(0, colon);
        String data = trimmed.substring(colon + 1).trim();
        try {
            return new BlockSpec(name, Integer.parseInt(data));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("data inválido em '" + text + "'");
        }
    }

    /** Whether this is a chest (the blueprint's starting items go in the first one). */
    public boolean isChest() {
        return material.equals("CHEST") || material.equals("TRAPPED_CHEST") || material.equals("54")
            || material.equals("146");
    }

    @Override
    public String toString() {
        return data == 0 ? material : material + ":" + data;
    }
}
