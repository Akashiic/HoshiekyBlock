package com.akashic.hoshiekyblock.mission;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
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
 * <p>Every half second the inventories of the players in the island world are counted and compared with the last
 * look, so progress shows whatever brought the items (mining, crafting, a furnace, a chest, a hopper, a command).
 * The looks of the first {@link #SETTLE} ticks after joining or arriving only set the starting point: a plugin that
 * keeps one inventory per group of worlds (MirrorProgress) hands the island inventory back about a second after the
 * player arrives, and those items are not progress.
 */
public final class MissionTracker implements Listener {

    /** Squares in the action bar's progress bar. */
    static final int BAR = 10;
    /** Ticks between two looks at the inventories (half a second). */
    static final long PERIOD = 10;
    /** Ticks after arriving in the island world during which looks are only the starting point (three seconds). */
    static final long SETTLE = 60;

    private final HoshiekyBlockPlugin plugin;
    private final MissionService missions;
    /** player → (mission|item → count, capped at what the mission asks) as last seen. */
    private final Map<UUID, Map<String, Integer>> seen = new HashMap<>();
    /** player → missions already announced as ready. */
    private final Map<UUID, Set<String>> told = new HashMap<>();
    /** player → server tick from which their looks count as progress. */
    private final Map<UUID, Long> settledAt = new HashMap<>();
    private long ticks;

    MissionTracker(HoshiekyBlockPlugin plugin, MissionService missions) {
        this.plugin = plugin;
        this.missions = missions;
    }

    /** Starts looking at the inventories of the players in the island world, every {@link #PERIOD} ticks. */
    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, PERIOD, PERIOD);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        told.remove(id);
        seen.remove(id);
        settledAt.remove(id);
    }

    private void tick() {
        ticks += PERIOD;
        if (plugin.missionBook().stages().isEmpty() || plugin.islandWorld().world() == null) {
            return;
        }
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (!plugin.isIslandWorld(player.getWorld())) {
                // Counted afresh when they come back, so nothing they gathered elsewhere shows as progress.
                seen.remove(player.getUniqueId());
                settledAt.remove(player.getUniqueId());
                continue;
            }
            try {
                check(player);
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "Erro ao conferir as missões de " + player.getName(), e);
            }
        }
    }

    private void check(Player player) {
        Island island = missions.islandFor(player);
        if (island == null) {
            seen.remove(player.getUniqueId());
            return;
        }
        Map<String, Integer> now = counts(player, island);
        Map<String, Integer> before = seen.put(player.getUniqueId(), now);
        long settled = settledAt.computeIfAbsent(player.getUniqueId(), id -> ticks + SETTLE);
        if (before == null || ticks < settled) {
            return; // Just arrived: this is the starting point, not progress.
        }
        MissionBook.Mission shownMission = null;
        MissionBook.Amount shownAmount = null;
        int shownBefore = 0;
        for (MissionBook.Mission mission : missions.pendingMissions(island)) {
            for (MissionBook.Amount amount : mission.deliver()) {
                String key = key(mission, amount);
                Integer was = before.get(key);
                if (was != null && now.get(key) > was) {
                    shownMission = mission;
                    shownAmount = amount;
                    shownBefore = was;
                }
            }
        }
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
