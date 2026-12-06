package com.akashic.hoshiekyblock.listener;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.mission.MissionBook;

/**
 * {@code travas} in {@code missoes.yml}: in the island world, a locked craft shows no result until the player's
 * island finished the stage that opens it. Other worlds are left alone.
 */
public final class CraftLockListener implements Listener {

    /** How often the "locked" notice may repeat for one player. */
    static final long NOTICE_MILLIS = 2_500;

    private final HoshiekyBlockPlugin plugin;
    private final Map<UUID, Long> lastNotice = new HashMap<>();

    public CraftLockListener(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepare(PrepareItemCraftEvent event) {
        // Not event.getRecipe(): a mod's recipe (Forge's ore recipes) may have no Bukkit recipe, and it still crafts.
        ItemStack result = event.getInventory().getResult();
        if (result == null || !plugin.missionBook().hasLocks()) {
            return;
        }
        Player player = crafter(event.getView(), event.getViewers());
        MissionBook.CraftLock lock = lockFor(player, result);
        if (lock != null) {
            event.getInventory().setResult(null);
            notice(player, lock);
        }
    }

    /** A second line: whatever showed the result, taking a locked one out is refused. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        ItemStack result = event.getRecipe() == null ? event.getCurrentItem() : event.getRecipe().getResult();
        if (result == null || !plugin.missionBook().hasLocks()) {
            return;
        }
        Player player = event.getWhoClicked() instanceof Player p ? p : null;
        MissionBook.CraftLock lock = lockFor(player, event.getCurrentItem() != null ? event.getCurrentItem() : result);
        if (lock != null) {
            event.setCancelled(true);
            event.getInventory().setResult(null);
            notice(player, lock);
        }
    }

    /**
     * The player crafting. On Crucible the player's own 2x2 grid fires the event with no viewers, so the view's
     * owner is asked first.
     */
    private static Player crafter(InventoryView view, List<HumanEntity> viewers) {
        if (view != null && view.getPlayer() instanceof Player player) {
            return player;
        }
        for (HumanEntity viewer : viewers) {
            if (viewer instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    /** The lock that keeps {@code result} closed for {@code player}, or null. */
    private MissionBook.CraftLock lockFor(Player player, ItemStack result) {
        if (player == null || result == null || player.getWorld() != plugin.islandWorld().world()
            || player.hasPermission(BYPASS_PERMISSION)) {
            return null;
        }
        Island island = plugin.missions().islandFor(player);
        return plugin.missionBook().closedLock(result, island == null ? Set.of() : island.missionsDone());
    }

    private void notice(Player player, MissionBook.CraftLock lock) {
        if (player == null) {
            return;
        }
        MissionBook book = plugin.missionBook();
        long now = System.currentTimeMillis();
        Long last = lastNotice.get(player.getUniqueId());
        if (last != null && now - last < NOTICE_MILLIS) {
            return;
        }
        lastNotice.put(player.getUniqueId(), now);
        MissionBook.Stage stage = book.stageNumbered(lock.stage());
        String text = plugin.messages().text("missoes.craft-travado", "item",
            plugin.missions().itemName(lock.item()), "etapa", stage == null ? String.valueOf(lock.stage())
                : stage.name());
        plugin.hud().actionBar(player, text, true);
        plugin.effects().error(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastNotice.remove(event.getPlayer().getUniqueId());
    }

    /** Lets staff craft anything. */
    public static final String BYPASS_PERMISSION = "hoshiekyblock.admin.crafts";
}
