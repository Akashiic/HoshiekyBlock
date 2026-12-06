package com.akashic.hoshiekyblock.listener;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.island.VisitService;

/**
 * Keeps visitors off locked islands: no walking (over a bridge) or teleporting (ender pearl, another plugin's
 * teleport) into one. Players already inside are left alone; locking sends them away itself.
 */
public final class VisitGuard implements Listener {

    /** Minimum time between two "this island is locked" notices to the same player. */
    static final long NOTICE_COOLDOWN_MILLIS = 1_500;

    private final HoshiekyBlockPlugin plugin;
    private final Map<UUID, Long> lastNotice = new HashMap<>();

    public VisitGuard(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || (from.getBlockX() == to.getBlockX() && from.getBlockZ() == to.getBlockZ()
            && from.getWorld() == to.getWorld())) {
            return;
        }
        if (blocked(event.getPlayer(), from, to)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getTo() != null && blocked(event.getPlayer(), event.getFrom(), event.getTo())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        lastNotice.remove(event.getPlayer().getUniqueId());
    }

    /** Whether going from {@code from} to {@code to} enters a locked island the player may not be on. */
    private boolean blocked(Player player, Location from, Location to) {
        Island target = islandAt(to);
        if (target == null || VisitService.mayEnter(player, target) || islandAt(from) == target) {
            return false;
        }
        long now = System.currentTimeMillis();
        Long last = lastNotice.get(player.getUniqueId());
        if (last == null || now - last >= NOTICE_COOLDOWN_MILLIS) {
            lastNotice.put(player.getUniqueId(), now);
            plugin.hud().actionBar(player, plugin.messages().text("visitar.trancada-aviso", "dono",
                target.ownerName()), true);
            plugin.effects().error(player);
        }
        return true;
    }

    private Island islandAt(Location at) {
        return at.getWorld() == plugin.islandWorld().world()
            ? plugin.registry().at(plugin.grid(), at.getBlockX(), at.getBlockZ())
            : null;
    }
}
