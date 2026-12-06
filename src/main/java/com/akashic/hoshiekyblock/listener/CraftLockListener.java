package com.akashic.hoshiekyblock.listener;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerQuitEvent;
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
        MissionBook book = plugin.missionBook();
        if (!book.hasLocks() || event.getRecipe() == null) {
            return;
        }
        ItemStack result = event.getInventory().getResult();
        if (result == null) {
            return;
        }
        for (HumanEntity viewer : event.getViewers()) {
            if (!(viewer instanceof Player player) || player.getWorld() != plugin.islandWorld().world()
                || player.hasPermission(BYPASS_PERMISSION)) {
                continue;
            }
            Island island = plugin.missions().islandFor(player);
            MissionBook.CraftLock lock = book.closedLock(result,
                island == null ? java.util.Set.of() : island.missionsDone());
            if (lock == null) {
                return;
            }
            event.getInventory().setResult(null);
            notice(player, lock, book);
            return;
        }
    }

    private void notice(Player player, MissionBook.CraftLock lock, MissionBook book) {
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
