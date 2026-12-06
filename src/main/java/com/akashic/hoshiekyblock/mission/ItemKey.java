package com.akashic.hoshiekyblock.mission;

import java.util.Locale;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * An item as {@code missoes.yml} names it: {@code COBBLESTONE}, {@code SAPLING:2}, a numeric id ({@code 4}, {@code
 * 4093:1}) or a Forge name ({@code exnihilo:sifting_table}, looked up the way Crucible names mod items). {@code data}
 * is the damage value, or {@link #ANY_DATA}.
 */
public record ItemKey(Material material, int data) {

    public static final int ANY_DATA = -1;

    /** Parses a key; {@code data} defaults to {@code defaultData} when the text has none. */
    @SuppressWarnings("deprecation") // Numeric ids: modded items on 1.7.10 are often only known by id.
    public static ItemKey parse(String text, int defaultData) {
        String trimmed = text.trim();
        String name = trimmed;
        int data = defaultData;
        int colon = trimmed.lastIndexOf(':');
        if (colon > 0) {
            String after = trimmed.substring(colon + 1).trim();
            if (after.equals("*")) {
                data = ANY_DATA;
                name = trimmed.substring(0, colon);
            } else if (after.chars().allMatch(Character::isDigit) && !after.isEmpty()) {
                data = Integer.parseInt(after);
                name = trimmed.substring(0, colon);
            }
        }
        Material material;
        if (!name.isEmpty() && name.chars().allMatch(Character::isDigit)) {
            material = Material.getMaterial(Integer.parseInt(name));
        } else {
            // Crucible names a mod item "MODID_NAME" (non letters/digits become '_').
            material = byName(name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "_"));
        }
        if (material == null || material == Material.AIR) {
            throw new IllegalArgumentException("'" + text + "' não é um item conhecido");
        }
        return new ItemKey(material, data);
    }

    private static Material byName(String name) {
        try {
            return Material.valueOf(name);
        } catch (IllegalArgumentException e) {
            try {
                return Material.matchMaterial(name);
            } catch (LinkageError outsideTheServer) {
                return null;
            }
        }
    }

    @SuppressWarnings("deprecation") // getDurability is the 1.7.10 damage value.
    public boolean matches(ItemStack stack) {
        return stack != null && stack.getType() == material && (data == ANY_DATA || stack.getDurability() == data);
    }

    @SuppressWarnings("deprecation")
    public ItemStack stack(int amount) {
        return new ItemStack(material, amount, (short) Math.max(0, data));
    }

    /** Key of the item's name in {@code mensagens.yml} ({@code missoes.itens.<key>}). */
    public String key() {
        return data <= 0 ? material.name() : material.name() + "_" + data;
    }
}
