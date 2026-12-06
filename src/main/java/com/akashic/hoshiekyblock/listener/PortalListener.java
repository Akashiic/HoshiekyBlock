package com.akashic.hoshiekyblock.listener;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.island.VisitService;
import com.akashic.hoshiekyblock.world.Dimension;
import com.akashic.hoshiekyblock.world.EndPortals;
import com.akashic.hoshiekyblock.world.PortalFrames;

/**
 * The portals of the islands. Crucible does not light nether portals outside dimension 0 ({@code allowNetherPortal:
 * false}) and 1.7.10 removes end portal blocks there, so in the island worlds the plugin lights them itself: fire
 * inside a complete obsidian frame, or the twelfth eye in an end portal ring. It also does the travelling: a player
 * who stays in a nether portal for two seconds (or steps into an end portal) goes to the island's piece of the other
 * dimension, and back. The game's own portal travel (to the server's regular nether and end) is cancelled there.
 */
public final class PortalListener implements Listener {

    /** How long a player stays in a nether portal before crossing (vanilla takes four seconds). */
    static final int NETHER_CHARGE_TICKS = 40;
    /** After a crossing (or a refusal), portals are ignored this long: no bouncing back, no repeated messages. */
    static final long COOLDOWN_MILLIS = 3000;

    private final HoshiekyBlockPlugin plugin;
    private final Map<UUID, Integer> charging = new HashMap<>();
    private final Map<UUID, Long> cooldown = new HashMap<>();
    private BukkitTask ticker;

    public PortalListener(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        ticker = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    public void shutdown() {
        if (ticker != null) {
            ticker.cancel();
            ticker = null;
        }
    }

    private boolean anyDimension() {
        for (Dimension dimension : Dimension.values()) {
            if (plugin.dimensionWorld(dimension) != null) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- crossing

    private void tick() {
        if (!anyDimension()) {
            return;
        }
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            if (!plugin.isIslandWorld(player.getWorld()) || player.isDead()) {
                charging.remove(id);
                continue;
            }
            Location feet = player.getLocation();
            Material body = feet.getBlock().getType();
            Material head = feet.getBlock().getRelative(0, 1, 0).getType();
            boolean end = body == Material.ENDER_PORTAL;
            boolean nether = !end && (body == Material.PORTAL || head == Material.PORTAL);
            if (!end && !nether) {
                charging.remove(id);
                continue;
            }
            Long until = cooldown.get(id);
            if (until != null && System.currentTimeMillis() < until) {
                charging.remove(id);
                continue;
            }
            if (end) {
                cross(player, true);
                continue;
            }
            int ticks = charging.merge(id, 1, Integer::sum);
            int needed = player.getGameMode() == GameMode.CREATIVE ? 1 : NETHER_CHARGE_TICKS;
            plugin.effects().teleportCharging(player, ticks, Math.min(1, ticks / (double) needed));
            if (ticks >= needed) {
                charging.remove(id);
                cross(player, false);
            }
        }
    }

    private void cross(Player player, boolean endPortal) {
        cooldown.put(player.getUniqueId(), System.currentTimeMillis() + COOLDOWN_MILLIS);
        Location at = player.getLocation();
        Island island = plugin.registry().at(plugin.grid(), at.getBlockX(), at.getBlockZ());
        if (island == null) {
            plugin.hud().actionBar(player, plugin.messages().text("dimensoes.fora-da-ilha"), true);
            plugin.effects().error(player);
            return;
        }
        if (!VisitService.mayEnter(player, island)) {
            plugin.hud().actionBar(player, plugin.messages().text("visitar.trancada-aviso", "dono",
                island.ownerName()), true);
            plugin.effects().error(player);
            return;
        }
        plugin.dimensions().travel(player, island, route(plugin.dimensionOf(at.getWorld()), endPortal));
    }

    /**
     * Where a portal leads: from the island, a nether portal to the nether and an end portal to the end; from the
     * nether, a nether portal back to the island and an end portal to the end; from the end, back to the island.
     * {@code null} is the island.
     */
    static Dimension route(Dimension from, boolean endPortal) {
        if (from == null) {
            return endPortal ? Dimension.END : Dimension.NETHER;
        }
        if (from == Dimension.NETHER) {
            return endPortal ? Dimension.END : null;
        }
        return null;
    }

    /** The game's own travel would go to the server's regular nether and end: the plugin travels instead. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerPortal(PlayerPortalEvent event) {
        if (event.getFrom() != null && plugin.isIslandWorld(event.getFrom().getWorld()) && anyDimension()) {
            event.setCancelled(true);
        }
    }

    /** Items and mobs do not go through (they would land in the regular nether, or be duplicated). */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntityPortal(EntityPortalEvent event) {
        if (plugin.isIslandWorld(event.getEntity().getWorld()) && anyDimension()) {
            event.setCancelled(true);
        }
    }

    /** No dragon in the islands' end. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (event.getEntityType() == EntityType.ENDER_DRAGON && plugin.isIslandWorld(event.getLocation().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        charging.remove(event.getPlayer().getUniqueId());
        cooldown.remove(event.getPlayer().getUniqueId());
    }

    // ---------------------------------------------------------------- lighting

    /** Flint and steel inside a complete obsidian frame: the fire becomes a portal on the next tick. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        Block block = event.getBlock();
        if (event.getCause() != BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL || !plugin.isIslandWorld(block.getWorld())
            || plugin.dimensionWorld(Dimension.NETHER) == null) {
            return;
        }
        World world = block.getWorld();
        int x = block.getX();
        int y = block.getY();
        int z = block.getZ();
        plugin.getServer().getScheduler().runTask(plugin, () -> lightNether(world, x, y, z));
    }

    @SuppressWarnings("deprecation") // Portal data (1: along x, 2: along z) is how 1.7.10 orients it.
    private void lightNether(World world, int x, int y, int z) {
        PortalFrames.NetherPortal portal = PortalFrames.netherFrame(blocks(world), x, y, z);
        if (portal == null) {
            return;
        }
        byte data = (byte) (portal.alongX() ? 1 : 2);
        double sx = 0;
        double sy = 0;
        double sz = 0;
        for (PortalFrames.Pos p : portal.inside()) {
            world.getBlockAt(p.x(), p.y(), p.z()).setTypeIdAndData(Material.PORTAL.getId(), data, false);
            sx += p.x();
            sy += p.y();
            sz += p.z();
        }
        int n = portal.inside().size();
        plugin.effects().portalLit(new Location(world, sx / n + 0.5, sy / n + 0.5, sz / n + 0.5), false);
    }

    /** An eye put in an end portal frame: when it completes the ring, the plugin opens the portal. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        Block clicked = event.getClickedBlock();
        ItemStack item = event.getItem();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || clicked == null
            || clicked.getType() != Material.ENDER_PORTAL_FRAME || item == null
            || item.getType() != Material.EYE_OF_ENDER || !plugin.isIslandWorld(clicked.getWorld())
            || plugin.dimensionWorld(Dimension.END) == null
            || event.useInteractedBlock() == org.bukkit.event.Event.Result.DENY
            && event.useItemInHand() == org.bukkit.event.Event.Result.DENY) {
            return;
        }
        World world = clicked.getWorld();
        int x = clicked.getX();
        int y = clicked.getY();
        int z = clicked.getZ();
        plugin.getServer().getScheduler().runTask(plugin, () -> openEnd(world, x, y, z));
    }

    @SuppressWarnings("deprecation") // Ids: the end portal block is placed by id, with the flag that keeps it.
    private void openEnd(World world, int x, int y, int z) {
        PortalFrames.Pos center = PortalFrames.endRingCenter(blocks(world), x, y, z);
        if (center == null) {
            return;
        }
        boolean opened = false;
        for (PortalFrames.Pos p : PortalFrames.endOpening(center)) {
            Block block = world.getBlockAt(p.x(), p.y(), p.z());
            if (block.getType() != Material.ENDER_PORTAL) {
                EndPortals.keep(() -> block.setTypeId(Material.ENDER_PORTAL.getId(), false));
                opened = true;
            }
        }
        if (opened) {
            plugin.effects().portalLit(new Location(world, center.x() + 0.5, center.y() + 0.5, center.z() + 0.5),
                true);
        }
    }

    @SuppressWarnings("deprecation") // Block data: the eye bit of an end portal frame.
    private static PortalFrames.Blocks blocks(World world) {
        int max = world.getMaxHeight();
        return new PortalFrames.Blocks() {
            @Override
            public Material type(int x, int y, int z) {
                return y < 0 || y >= max ? Material.AIR : world.getBlockAt(x, y, z).getType();
            }

            @Override
            public int data(int x, int y, int z) {
                return y < 0 || y >= max ? 0 : world.getBlockAt(x, y, z).getData();
            }
        };
    }
}
