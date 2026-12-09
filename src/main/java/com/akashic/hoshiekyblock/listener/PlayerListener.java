package com.akashic.hoshiekyblock.listener;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.island.Island;

/**
 * Player life around the islands: names kept fresh, teleport charge cancelled by moving or getting hurt, the fall
 * shield after arriving, respawning on one's island, and a notice above the hotbar when crossing into or out of an
 * island.
 */
public final class PlayerListener implements Listener {

    private final HoshiekyBlockPlugin plugin;
    private final ProtectionListener protection;
    /** The island each player was last standing on (absent: none). */
    private final Map<UUID, UUID> standingOn = new HashMap<>();

    public PlayerListener(HoshiekyBlockPlugin plugin, ProtectionListener protection) {
        this.plugin = plugin;
        this.protection = protection;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        for (Island island : plugin.registry().islandsOf(player.getUniqueId())) {
            if (island.rename(player.getUniqueId(), player.getName())) {
                plugin.storage().save(island);
            }
        }
        track(player, player.getLocation(), false);
        // Next tick: the join position is final then (other plugins may move the player while joining).
        plugin.getServer().getScheduler().runTask(plugin, () -> rescueFromVoid(player));
    }

    /**
     * A player who logged out where there are no blocks any more (a deleted Nether/End world, an erased island)
     * would fall into the void on joining: they are sent to their island, or to the main world's spawn.
     */
    private void rescueFromVoid(Player player) {
        if (!player.isOnline() || player.isDead() || player.isFlying()) {
            return;
        }
        Location at = player.getLocation();
        World world = at.getWorld();
        if (!plugin.isIslandWorld(world)) {
            return;
        }
        int x = at.getBlockX();
        int z = at.getBlockZ();
        for (int y = Math.min(at.getBlockY(), world.getMaxHeight() - 1); y >= 0; y--) {
            if (world.getBlockAt(x, y, z).getType() != Material.AIR) {
                return;
            }
        }
        Island island = plugin.registry().primary(player.getUniqueId());
        Location destination = island != null ? plugin.islands().safeHome(island)
            : plugin.getServer().getWorlds().get(0).getSpawnLocation();
        plugin.getLogger().info(player.getName() + " entrou sobre o vazio em " + world.getName() + " (" + x + ", "
            + at.getBlockY() + ", " + z + "); levado para " + (island != null ? "a ilha." : "o spawn."));
        plugin.teleports().teleportNow(player, destination);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        plugin.teleports().quit(id);
        plugin.islands().quit(id);
        protection.forget(id);
        standingOn.remove(id);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        Player player = event.getPlayer();
        if (plugin.teleports().isCharging(player.getUniqueId())) {
            plugin.teleports().moved(player, to);
        }
        if (from.getBlockX() != to.getBlockX() || from.getBlockZ() != to.getBlockZ()
            || from.getWorld() != to.getWorld()) {
            track(player, to, true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (plugin.teleports().isCharging(player.getUniqueId())) {
            plugin.teleports().cancel(player, "teleporte.cancelado-movimento");
        }
        if (event.getTo() != null) {
            track(player, event.getTo(), true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onFall(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && event.getEntity() instanceof Player player
            && plugin.teleports().isFallShielded(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            plugin.teleports().damaged(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (plugin.islands().takeArrivalOnRespawn(player.getUniqueId())) {
            Island fresh = plugin.registry().main(player.getUniqueId());
            if (fresh != null) {
                event.setRespawnLocation(plugin.islands().safeHome(fresh));
                return;
            }
        }
        if (!plugin.settings().respawnOnIsland() || event.isBedSpawn()
            || !plugin.isIslandWorld(player.getWorld())) {
            return;
        }
        // Dying on a teammate's island brings you back there; elsewhere, to your own (or first) island.
        UUID lastIsland = standingOn.get(player.getUniqueId());
        Island island = lastIsland == null ? null : plugin.registry().byId(lastIsland);
        if (island == null || !island.canBuild(player.getUniqueId())) {
            island = plugin.registry().primary(player.getUniqueId());
        }
        if (island != null && !plugin.islands().isCreating(island.owner())) {
            event.setRespawnLocation(plugin.islands().safeHome(island));
        }
    }

    /** Updates which island the player stands on and, with {@code notify}, says so above the hotbar. */
    private void track(Player player, Location at, boolean notify) {
        Island island = plugin.isIslandWorld(at.getWorld())
            ? plugin.registry().at(plugin.grid(), at.getBlockX(), at.getBlockZ())
            : null;
        UUID now = island == null ? null : island.id();
        UUID before = now == null ? standingOn.remove(player.getUniqueId()) : standingOn.put(player.getUniqueId(), now);
        if (!notify || !plugin.settings().effects().islandEnterNotice() || Objects.equals(before, now)) {
            return;
        }
        if (island != null) {
            plugin.hud().actionBar(player, island.canBuild(player.getUniqueId())
                ? plugin.messages().text("ilha.entrou-propria")
                : plugin.messages().text("ilha.entrou", "dono", island.ownerName()), false);
        } else {
            Island left = plugin.registry().byId(before);
            if (left != null && !left.canBuild(player.getUniqueId())) {
                plugin.hud().actionBar(player, plugin.messages().text("ilha.saiu", "dono", left.ownerName()), false);
            }
        }
    }
}
