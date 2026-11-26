package com.akashic.hoshiekyblock.listener;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.island.Island;

/**
 * In the island world, only an island's team touches it: breaking, placing, using blocks, buckets, item frames,
 * animals and dropped items. Outside every island's protected square nobody builds. Staff with
 * {@value #BYPASS_PERMISSION} are not restricted.
 */
public final class ProtectionListener implements Listener {

    public static final String BYPASS_PERMISSION = "hoshiekyblock.admin.protecao";
    /** Minimum time between two "you can't" notices to the same player. */
    static final long NOTICE_COOLDOWN_MILLIS = 1_200;

    private final HoshiekyBlockPlugin plugin;
    private final Map<UUID, Long> lastNotice = new HashMap<>();

    public ProtectionListener(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    /** Whether {@code player} may change things at {@code at}. */
    public boolean allowed(Player player, Location at) {
        if (at.getWorld() != plugin.islandWorld().world() || player.hasPermission(BYPASS_PERMISSION)) {
            return true;
        }
        Island island = plugin.registry().at(plugin.grid(), at.getBlockX(), at.getBlockZ());
        return island != null && island.isTeam(player.getUniqueId());
    }

    private boolean deny(Player player, Location at, boolean notify) {
        if (allowed(player, at)) {
            return false;
        }
        if (notify) {
            long now = System.currentTimeMillis();
            Long last = lastNotice.get(player.getUniqueId());
            if (last == null || now - last >= NOTICE_COOLDOWN_MILLIS) {
                lastNotice.put(player.getUniqueId(), now);
                Island island = plugin.registry().at(plugin.grid(), at.getBlockX(), at.getBlockZ());
                plugin.hud().actionBar(player, island == null
                    ? plugin.messages().text("protecao.fora-de-ilha")
                    : plugin.messages().text("protecao.ilha-alheia", "dono", island.ownerName()), true);
                plugin.effects().denied(player, at.getBlock().getLocation());
            }
        }
        return true;
    }

    public void forget(UUID player) {
        lastNotice.remove(player);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (deny(event.getPlayer(), event.getBlock().getLocation(), true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (deny(event.getPlayer(), event.getBlock().getLocation(), true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            if (deny(event.getPlayer(), block.getLocation(), true)) {
                event.setCancelled(true);
            }
        } else if (event.getAction() == Action.PHYSICAL) {
            // Pressure plates, tripwires, trampling crops: silently.
            if (deny(event.getPlayer(), block.getLocation(), false)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        Block target = event.getBlockClicked().getRelative(event.getBlockFace());
        if (deny(event.getPlayer(), target.getLocation(), true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        Block target = event.getBlockClicked().getRelative(event.getBlockFace());
        if (deny(event.getPlayer(), target.getLocation(), true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent event) {
        Player player = playerBehind(event.getRemover());
        if (player != null && deny(player, event.getEntity().getLocation(), true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent event) {
        if (event.getPlayer() != null && deny(event.getPlayer(), event.getEntity().getLocation(), true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof Player) {
            return;
        }
        if (deny(event.getPlayer(), event.getRightClicked().getLocation(), true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamageEntity(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player) {
            return; // PvP is the world's (or another plugin's) business.
        }
        Player player = playerBehind(event.getDamager());
        if (player != null && deny(player, event.getEntity().getLocation(), true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPickup(PlayerPickupItemEvent event) {
        if (deny(event.getPlayer(), event.getItem().getLocation(), false)) {
            event.setCancelled(true);
        }
    }

    private static Player playerBehind(Entity entity) {
        if (entity instanceof Player player) {
            return player;
        }
        if (entity instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }
}
