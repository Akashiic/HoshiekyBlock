package com.akashic.hoshiekyblock.blueprint;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * A blueprint with every material looked up on this server: block ids and data ready to place, chest items ready to
 * insert. Built once when the plugin loads, so a typo in a model is reported at startup, not when a player creates
 * an island.
 */
public final class ResolvedBlueprint {

    /** A block ready to place. */
    public record Block(int dx, int dy, int dz, int typeId, byte data, BlockPlacement.Stage stage) {}

    private final Blueprint source;
    private final List<Block> blocks;
    private final List<ItemStack> chestItems;
    private final int minDy;
    private final int maxDy;

    private ResolvedBlueprint(Blueprint source, List<Block> blocks, List<ItemStack> chestItems) {
        this.source = source;
        this.blocks = List.copyOf(blocks);
        this.chestItems = List.copyOf(chestItems);
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (Block b : blocks) {
            min = Math.min(min, b.dy());
            max = Math.max(max, b.dy());
        }
        this.minDy = min;
        this.maxDy = max;
    }

    /** Looks up every material; the message of the exception names the first one that does not exist. */
    @SuppressWarnings("deprecation") // Block ids are how 1.7.10 places mod blocks and data values.
    public static ResolvedBlueprint resolve(Blueprint blueprint) {
        List<Block> blocks = new ArrayList<>(blueprint.blocks().size());
        for (BlockPlacement placement : blueprint.blocks()) {
            Material material = Material.matchMaterial(placement.block().material());
            if (material == null || !material.isBlock()) {
                throw new IllegalArgumentException("o bloco '" + placement.block().material()
                    + "' não existe neste servidor");
            }
            blocks.add(new Block(placement.dx(), placement.dy(), placement.dz(), material.getId(),
                (byte) placement.block().data(), placement.stage()));
        }
        List<ItemStack> items = new ArrayList<>(blueprint.chestItems().size());
        for (ItemSpec spec : blueprint.chestItems()) {
            Material material = Material.matchMaterial(spec.material());
            if (material == null || material == Material.AIR) {
                throw new IllegalArgumentException("o item '" + spec.material() + "' não existe neste servidor");
            }
            items.add(new ItemStack(material, spec.amount(), (short) spec.data()));
        }
        return new ResolvedBlueprint(blueprint, blocks, items);
    }

    public Blueprint source() {
        return source;
    }

    /** Bottom to top, the order they are built in. */
    public List<Block> blocks() {
        return blocks;
    }

    /** Fresh copies each call: the caller may hand them to an inventory. */
    public List<ItemStack> chestItems() {
        List<ItemStack> copies = new ArrayList<>(chestItems.size());
        for (ItemStack item : chestItems) {
            copies.add(item.clone());
        }
        return copies;
    }

    public int minDy() {
        return minDy;
    }

    public int maxDy() {
        return maxDy;
    }
}
