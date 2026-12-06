package com.akashic.hoshiekyblock.mission;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.text.Components;

/**
 * Follows the missions of the island's current stage while the player plays, like a skills plugin: every time what
 * they carry gets closer to a mission (picking up the cobblestone they mined, crafting, taking from a furnace, closing
 * a chest), the action bar shows that mission's progress ({@code Pedreiro ■■■■□□□□□□ 14/64 Pedregulho}), with a soft
 * note at each quarter. When the items are all there, the player is told once, with a button that hands it in.
 *
 * <p>Counts are compared with what the player carried just before the event, so only real progress is shown.
 */
public final class MissionTracker implements Listener {

    /** Squares in the action bar's progress bar. */
    static final int BAR = 10;

    private final HoshiekyBlockPlugin plugin;
    private final MissionService missions;
    /** player → (mission|item → count, capped at what the mission asks) as last seen. */
    private final Map<UUID, Map<String, Integer>> seen = new HashMap<>();
    /** player → missions already announced as ready. */
    private final Map<UUID, Set<String>> told = new HashMap<>();
    private final Set<UUID> pending = new HashSet<>();

    MissionTracker(HoshiekyBlockPlugin plugin, MissionService missions) {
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

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        later(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        told.remove(id);
        seen.remove(id);
        pending.remove(id);
    }

    private void later(HumanEntity who) {
        if (!(who instanceof Player player) || plugin.missionBook().stages().isEmpty()
            || player.getWorld() != plugin.islandWorld().world()) {
            return;
        }
        Island island = missions.islandFor(player);
        if (island == null) {
            return;
        }
        // What the player carries before the event lands, for counts not seen yet (first event, new stage).
        Map<String, Integer> before = seen.computeIfAbsent(player.getUniqueId(), id -> new HashMap<>());
        counts(player, island).forEach(before::putIfAbsent);
        if (!pending.add(player.getUniqueId())) {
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
        Map<String, Integer> before = seen.computeIfAbsent(player.getUniqueId(), id -> new HashMap<>());
        Map<String, Integer> now = counts(player, island);
        MissionBook.Mission shownMission = null;
        MissionBook.Amount shownAmount = null;
        int shownBefore = 0;
        for (MissionBook.Mission mission : missions.pendingMissions(island)) {
            for (MissionBook.Amount amount : mission.deliver()) {
                String key = key(mission, amount);
                int was = before.getOrDefault(key, now.get(key));
                if (now.get(key) > was) {
                    shownMission = mission;
                    shownAmount = amount;
                    shownBefore = was;
                }
            }
        }
        before.clear();
        before.putAll(now);
        if (shownMission != null) {
            show(player, shownMission, shownAmount, shownBefore, now.get(key(shownMission, shownAmount)));
        }
        announceReady(player, island);
    }

    private void show(Player player, MissionBook.Mission mission, MissionBook.Amount amount, int was, int have) {
        int need = amount.amount();
        int full = Math.round(BAR * have / (float) need);
        String bar = plugin.messages().text("missoes.acao-cheia").repeat(full)
            + plugin.messages().text("missoes.acao-vazia").repeat(BAR - full);
        String text = plugin.messages().text("missoes.acao", "missao", mission.name(), "barra", bar, "tem",
            String.valueOf(have), "precisa", String.valueOf(need), "item", missions.itemName(amount.item()));
        if (!text.isEmpty()) {
            plugin.hud().actionBar(player, text, false);
        }
        int quarterBefore = was * 4 / need;
        int quarterNow = have * 4 / need;
        if (quarterNow > quarterBefore && have < need) {
            plugin.effects().missionQuarter(player, quarterNow);
        }
    }

    private void announceReady(Player player, Island island) {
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
            plugin.effects().missionReady(player);
            return;
        }
    }

    /** Count of every item of every pending mission, capped at what the mission asks. */
    private Map<String, Integer> counts(Player player, Island island) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (MissionBook.Mission mission : missions.pendingMissions(island)) {
            for (MissionBook.Amount amount : mission.deliver()) {
                out.put(key(mission, amount),
                    Math.min(MissionService.count(player.getInventory(), amount.item()), amount.amount()));
            }
        }
        return out;
    }

    private static String key(MissionBook.Mission mission, MissionBook.Amount amount) {
        return mission.id() + '|' + amount.item().key() + '|' + amount.item().data();
    }
}
