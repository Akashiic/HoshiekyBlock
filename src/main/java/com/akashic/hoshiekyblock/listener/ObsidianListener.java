package com.akashic.hoshiekyblock.listener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.fx.Holograms;
import com.akashic.hoshiekyblock.island.Island;

/**
 * Lava that turns to obsidian by accident (water touching the starting lava) is not lost: an empty bucket clicked on
 * that obsidian takes it back as lava. When it happens on an island a hologram floats over the new obsidian saying
 * so (in the chat for players without the Kunftig mod).
 *
 * <p>1.7.10 fires no event when lava hardens, so the lava sources next to every water placement or flow on the
 * islands are remembered and looked at again two ticks later.
 */
public final class ObsidianListener implements Listener {

    /** Obsidian with another obsidian this close (any direction) is not scooped: it may be a portal. */
    static final int NEIGHBOR_RADIUS = 2;
    /** At most this many holograms per island at once (a whole lava lake can harden in one go). */
    static final int MAX_TIPS_PER_ISLAND = 3;
    /** Team players this close to new obsidian are told about the bucket. */
    static final double TELL_RADIUS = 16;
    /** The chat explanation reaches the same player at most this often. */
    static final long CHAT_COOLDOWN_MILLIS = 120_000;
    /**
     * After the click on the block, the 1.7.10 client also sends "use the item in hand"; by then the hand holds the
     * lava bucket, which would pour the lava right back. Item use is refused for this long after a scoop.
     */
    static final long FOLLOW_UP_MILLIS = 300;
    /** Where lava sees water: the four sides and above (so the water sits beside or above the lava). */
    private static final BlockFace[] LAVA_SIDES = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST,
        BlockFace.DOWN};

    private record Pos(int x, int y, int z) {
        static Pos of(Block block) {
            return new Pos(block.getX(), block.getY(), block.getZ());
        }
    }

    private record Tip(UUID island, Holograms.Handle hologram, long until) {
        void remove() {
            if (hologram != null) {
                hologram.remove();
            }
        }
    }

    private final HoshiekyBlockPlugin plugin;
    private final Map<Pos, Tip> tips = new HashMap<>();
    private final Map<UUID, Long> lastChat = new HashMap<>();
    private final Map<UUID, Long> justScooped = new HashMap<>();
    private BukkitTask ticker;

    public ObsidianListener(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    private World world() {
        return plugin.islandWorld().world();
    }

    // ---------------------------------------------------------------- lava turning to obsidian

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        Block placed = event.getBlockClicked().getRelative(event.getBlockFace());
        if (placed.getWorld() != world()) {
            return;
        }
        List<Block> watch = new ArrayList<>();
        if (event.getBucket() == Material.LAVA_BUCKET) {
            watch.add(placed); // lava poured next to water hardens at once
        } else if (event.getBucket() == Material.WATER_BUCKET) {
            addLavaSources(placed, watch);
        }
        lookAgain(watch);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        Block from = event.getBlock();
        if (from.getWorld() != world()) {
            return;
        }
        Material liquid = from.getType();
        if (liquid != Material.WATER && liquid != Material.STATIONARY_WATER) {
            return;
        }
        List<Block> watch = new ArrayList<>(2);
        addLavaSources(event.getToBlock(), watch);
        lookAgain(watch);
    }

    private static void addLavaSources(Block water, List<Block> into) {
        for (BlockFace face : LAVA_SIDES) {
            Block near = water.getRelative(face);
            if (isLavaSource(near)) {
                into.add(near);
            }
        }
    }

    @SuppressWarnings("deprecation") // Block data: 0 is a source block, as 1.7.10 has no BlockData.
    private static boolean isLavaSource(Block block) {
        Material type = block.getType();
        return (type == Material.LAVA || type == Material.STATIONARY_LAVA) && block.getData() == 0;
    }

    /** Two ticks later, every remembered lava source that became obsidian on an island gets its tip. */
    private void lookAgain(List<Block> watch) {
        if (watch.isEmpty()) {
            return;
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            for (Block block : watch) {
                if (block.getType() == Material.OBSIDIAN) {
                    hardened(block);
                }
            }
        }, 2);
    }

    private void hardened(Block block) {
        Island island = plugin.registry().at(plugin.grid(), block.getX(), block.getZ());
        Pos pos = Pos.of(block);
        if (island == null || tips.containsKey(pos) || !plugin.settings().obsidian().bucketScoop()) {
            return;
        }
        long sameIsland = tips.values().stream().filter(t -> t.island().equals(island.id())).count();
        if (sameIsland >= MAX_TIPS_PER_ISLAND) {
            return;
        }
        Holograms.Handle hologram = null;
        if (plugin.settings().obsidian().hologram()) {
            hologram = plugin.holograms().show(block.getLocation().add(0.5, 2.3, 0.5),
                plugin.messages().lines("obsidiana.holograma"));
        }
        long seconds = plugin.settings().obsidian().hologramSeconds();
        tips.put(pos, new Tip(island.id(), hologram, System.currentTimeMillis() + seconds * 1000));
        startTicker();

        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        plugin.effects().obsidianFormed(block.getLocation());
        long now = System.currentTimeMillis();
        for (Player player : world().getPlayers()) {
            if (!island.canBuild(player.getUniqueId()) || player.getLocation().distanceSquared(center)
                > TELL_RADIUS * TELL_RADIUS) {
                continue;
            }
            plugin.hud().actionBar(player, plugin.messages().text("obsidiana.dica-actionbar"), false);
            plugin.effects().obsidianTip(player);
            boolean seesHologram = hologram != null && plugin.holograms().drawsFor(player);
            Long last = lastChat.get(player.getUniqueId());
            if (!seesHologram && (last == null || now - last >= CHAT_COOLDOWN_MILLIS)) {
                lastChat.put(player.getUniqueId(), now);
                for (String line : plugin.messages().lines("obsidiana.dica-chat")) {
                    player.sendMessage(line);
                }
            }
        }
    }

    /** Once a second: tips whose time ran out, or whose obsidian is gone, disappear. */
    private void startTicker() {
        if (ticker != null) {
            return;
        }
        ticker = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            long now = System.currentTimeMillis();
            World world = world();
            for (Iterator<Map.Entry<Pos, Tip>> it = tips.entrySet().iterator(); it.hasNext();) {
                Map.Entry<Pos, Tip> entry = it.next();
                Pos pos = entry.getKey();
                boolean gone = world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)
                    && world.getBlockAt(pos.x(), pos.y(), pos.z()).getType() != Material.OBSIDIAN;
                if (gone || now > entry.getValue().until()) {
                    entry.getValue().remove();
                    it.remove();
                }
            }
            if (tips.isEmpty()) {
                ticker.cancel();
                ticker = null;
            }
        }, 20, 20);
    }

    // ---------------------------------------------------------------- the bucket takes the lava back

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        ItemStack hand = event.getItem();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || block.getType() != Material.OBSIDIAN
            || hand == null || hand.getType() != Material.BUCKET || block.getWorld() != world()
            || !plugin.settings().obsidian().bucketScoop()) {
            return;
        }
        Player player = event.getPlayer();
        Island island = plugin.registry().at(plugin.grid(), block.getX(), block.getZ());
        if (island == null || !island.canBuild(player.getUniqueId())) {
            return; // Outside islands, or someone else's (the protection already said no).
        }
        if (obsidianNear(block)) {
            plugin.hud().actionBar(player, plugin.messages().text("obsidiana.perto-de-outra"), true);
            plugin.effects().error(player);
            return;
        }
        event.setCancelled(true);
        justScooped.put(player.getUniqueId(), System.currentTimeMillis());
        block.setType(Material.AIR);
        giveLava(player, hand);
        Tip tip = tips.remove(Pos.of(block));
        if (tip != null) {
            tip.remove();
        }
        plugin.effects().obsidianScooped(player, block.getLocation());
        plugin.hud().actionBar(player, plugin.messages().text("obsidiana.lava-de-volta"), false);
    }

    /** The client's "use item" that follows the scoop click must not pour the lava it just got. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onFollowUp(PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_AIR && rightAfterScoop(event.getPlayer())) {
            event.setUseItemInHand(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onFollowUpBucket(PlayerBucketEmptyEvent event) {
        if (rightAfterScoop(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    private boolean rightAfterScoop(Player player) {
        Long at = justScooped.get(player.getUniqueId());
        if (at == null) {
            return false;
        }
        if (System.currentTimeMillis() - at < FOLLOW_UP_MILLIS) {
            return true;
        }
        justScooped.remove(player.getUniqueId());
        return false;
    }

    private static boolean obsidianNear(Block block) {
        for (int dx = -NEIGHBOR_RADIUS; dx <= NEIGHBOR_RADIUS; dx++) {
            for (int dy = -NEIGHBOR_RADIUS; dy <= NEIGHBOR_RADIUS; dy++) {
                for (int dz = -NEIGHBOR_RADIUS; dz <= NEIGHBOR_RADIUS; dz++) {
                    if ((dx != 0 || dy != 0 || dz != 0)
                        && block.getRelative(dx, dy, dz).getType() == Material.OBSIDIAN) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @SuppressWarnings("deprecation") // updateInventory: the 1.7.10 client does not see the hand change otherwise.
    private static void giveLava(Player player, ItemStack hand) {
        ItemStack lava = new ItemStack(Material.LAVA_BUCKET);
        if (hand.getAmount() <= 1) {
            player.setItemInHand(lava);
        } else {
            hand.setAmount(hand.getAmount() - 1);
            player.setItemInHand(hand);
            for (ItemStack left : player.getInventory().addItem(lava).values()) {
                player.getWorld().dropItem(player.getLocation(), left);
            }
        }
        player.updateInventory();
    }

    // ---------------------------------------------------------------- housekeeping

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        lastChat.remove(event.getPlayer().getUniqueId());
        justScooped.remove(event.getPlayer().getUniqueId());
    }

    /** Removes every hologram still shown (the plugin is stopping). */
    public void shutdown() {
        for (Tip tip : tips.values()) {
            tip.remove();
        }
        tips.clear();
        if (ticker != null) {
            ticker.cancel();
            ticker = null;
        }
    }
}
