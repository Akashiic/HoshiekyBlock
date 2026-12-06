package com.akashic.hoshiekyblock.island;

import java.util.List;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.blueprint.BlockPlacement;
import com.akashic.hoshiekyblock.blueprint.ResolvedBlueprint;
import com.akashic.hoshiekyblock.fx.ProgressBar;
import com.akashic.hoshiekyblock.world.EndPortals;

/**
 * Builds a new island block by block over {@code criacao.duracao-ticks}, from the bottom up, while the owner watches
 * a boss bar fill up stage by stage; then fills the chest, saves the island and calls {@code done}. Also builds an
 * island's piece of the nether or the end, with that dimension's model. If the plugin
 * stops halfway, {@link #finishNow()} completes the island at once, so no island is ever left half-built.
 */
final class CreationSequence extends BukkitRunnable {

    private final HoshiekyBlockPlugin plugin;
    private final Island island;
    private final UUID owner;
    private final ResolvedBlueprint blueprint;
    private final World world;
    private final int originX;
    private final int originY;
    private final int originZ;
    private final int perTick;
    private final ProgressBar bar;
    private final Runnable done;
    private final String readyText;
    private final String stageKeys;
    private int next;
    private boolean finished;

    CreationSequence(HoshiekyBlockPlugin plugin, Island island, Player owner, ResolvedBlueprint blueprint,
        World world, int originX, int originY, int originZ, int ticks, String stageKeys, String readyText, Runnable done) {
        this.plugin = plugin;
        this.island = island;
        this.owner = owner.getUniqueId();
        this.blueprint = blueprint;
        this.world = world;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        int total = blueprint.blocks().size();
        this.perTick = Math.max(1, (total + ticks - 1) / ticks);
        this.done = done;
        this.readyText = readyText;
        this.stageKeys = stageKeys;
        this.bar = plugin.hud().bar(title(BlockPlacement.Stage.TERRAIN, 0), BarColor.BLUE, BarStyle.SEGMENTED_10);
        bar.progress(0);
        bar.show(owner);
    }

    Island island() {
        return island;
    }

    ProgressBar bar() {
        return bar;
    }

    @Override
    public void run() {
        List<ResolvedBlueprint.Block> blocks = blueprint.blocks();
        int end = Math.min(blocks.size(), next + perTick);
        for (; next < end; next++) {
            ResolvedBlueprint.Block b = blocks.get(next);
            Block placed = place(b);
            if (next % 4 == 0) {
                plugin.effects().blockPlaced(placed.getLocation());
            }
        }
        double progress = next / (double) blocks.size();
        BlockPlacement.Stage stage = blocks.get(Math.max(0, next - 1)).stage();
        bar.progress(progress);
        bar.title(title(stage, (int) Math.floor(progress * 100)));
        if (next >= blocks.size()) {
            cancel();
            complete();
        }
    }

    /** Places what is left and completes the island right now (plugin stopping). */
    void finishNow() {
        if (finished) {
            return;
        }
        try {
            cancel();
        } catch (IllegalStateException e) {
            // Never scheduled.
        }
        List<ResolvedBlueprint.Block> blocks = blueprint.blocks();
        for (; next < blocks.size(); next++) {
            place(blocks.get(next));
        }
        complete();
        bar.close();
    }

    private void complete() {
        if (finished) {
            return;
        }
        finished = true;
        fillChest();
        plugin.storage().save(island);
        bar.color(BarColor.GREEN);
        bar.progress(1);
        bar.title(readyText);
        done.run();
    }

    /**
     * Places one block exactly as the model says. Some blocks pick their own data when added (a 1.7.10 chest turns
     * to face away from whatever solid block is next to it at that moment), so the model's data is put back after.
     */
    @SuppressWarnings("deprecation") // Ids and data values are how 1.7.10 places blocks, mod blocks included.
    private Block place(ResolvedBlueprint.Block b) {
        Block block = world.getBlockAt(originX + b.dx(), originY + b.dy(), originZ + b.dz());
        if (b.typeId() == Material.ENDER_PORTAL.getId()) {
            EndPortals.keep(() -> block.setTypeIdAndData(b.typeId(), b.data(), false));
            return block;
        }
        block.setTypeIdAndData(b.typeId(), b.data(), false);
        if (block.getData() != b.data()) {
            block.setData(b.data(), false);
        }
        return block;
    }

    private void fillChest() {
        blueprint.source().chest().ifPresent(chest -> {
            Block block = world.getBlockAt(originX + chest.dx(), originY + chest.dy(), originZ + chest.dz());
            BlockState state = block.getState();
            if (state instanceof InventoryHolder holder) {
                Inventory inventory = holder.getInventory();
                inventory.clear();
                List<ItemStack> items = blueprint.chestItems();
                for (int slot = 0; slot < items.size() && slot < inventory.getSize(); slot++) {
                    inventory.setItem(chestSlot(slot, items.size(), inventory.getSize()), items.get(slot));
                }
            } else {
                plugin.getLogger().warning("O baú da ilha " + island.id() + " não virou um baú em " + block
                    .getLocation() + " (" + block.getType() + ")");
            }
        });
    }

    /**
     * Lays the items out centered on the chest's middle row (slots 9 to 17), spilling to the rows above and below:
     * opening the chest shows a tidy, symmetric row instead of a pile in the corner.
     */
    static int chestSlot(int index, int count, int size) {
        if (size != 27 || count > 27) {
            return index;
        }
        int[] rows = count <= 9 ? new int[] {1} : count <= 18 ? new int[] {1, 2} : new int[] {0, 1, 2};
        int perRow = (count + rows.length - 1) / rows.length;
        int row = index / perRow;
        int col = index % perRow;
        int inThisRow = Math.min(perRow, count - row * perRow);
        int start = (9 - inThisRow) / 2;
        return rows[row] * 9 + start + col;
    }

    private String title(BlockPlacement.Stage stage, int percent) {
        String stageText = plugin.messages().text(stageKeys + "." + switch (stage) {
            case TERRAIN -> "terreno";
            case SURFACE -> "superficie";
            case NATURE -> "natureza";
        });
        return plugin.messages().text("bossbar.criando", "estagio", stageText, "porcentagem",
            String.valueOf(percent));
    }

    /** The owner, if online. */
    Player ownerOnline() {
        return Bukkit.getPlayer(owner);
    }

    Location origin() {
        return new Location(world, originX, originY, originZ);
    }
}
