package com.akashic.hoshiekyblock.mission;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Sound;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.text.Components;

/**
 * Tells a player, once, when the items they carry are enough for a mission of the island's current stage: picking
 * something up, crafting, taking from a furnace or closing a chest looks again on the next tick. The notice is a button
 * that hands the mission in.
 */
public final class ReadyWatcher implements Listener {

    private final HoshiekyBlockPlugin plugin;
    private final MissionService missions;
    /** player → missions already announced to them. */
    private final Map<UUID, Set<String>> told = new HashMap<>();
    private final Set<UUID> pending = new HashSet<>();

    ReadyWatcher(HoshiekyBlockPlugin plugin, MissionService missions) {
        this.plugin = plugin;
        this.missions = missions;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(PlayerPickupItemEvent event) {
        later(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        later(event.getWhoClicked());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onFurnace(FurnaceExtractEvent event) {
        later(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        later(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        told.remove(event.getPlayer().getUniqueId());
        pending.remove(event.getPlayer().getUniqueId());
    }

    private void later(HumanEntity who) {
        if (!(who instanceof Player player) || plugin.missionBook().stages().isEmpty()
            || player.getWorld() != plugin.islandWorld().world() || !pending.add(player.getUniqueId())) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            pending.remove(player.getUniqueId());
            if (player.isOnline()) {
                check(player);
            }
        });
    }

    private void check(Player player) {
        Island island = missions.islandFor(player);
        if (island == null) {
            return;
        }
        Set<String> already = told.computeIfAbsent(player.getUniqueId(), id -> new HashSet<>());
        for (MissionBook.Mission mission : missions.readyMissions(player, island)) {
            if (!already.add(mission.id())) {
                continue;
            }
            String text = plugin.messages().text("missoes.pronta", "nome", mission.name());
            if (text.isEmpty()) {
                return;
            }
            player.spigot().sendMessage(Components.join(Components.legacy(plugin.messages().prefix() + text + " "),
                Components.button(plugin.messages().text("missoes.botao-entregar"),
                    plugin.messages().text("missoes.dica-entregar-agora", "nome", mission.name()),
                    "/ilha missoes " + mission.id(), true)));
            plugin.hud().actionBar(player, plugin.messages().text("missoes.pronta-barra", "nome", mission.name()),
                false);
            plugin.effects().sounds().play(player, Sound.ORB_PICKUP, 0.6f, 1.8f);
            return;
        }
    }
}
