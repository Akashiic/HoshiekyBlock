package com.akashic.hoshiekyblock.listener;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFromToEvent;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.generator.GeneratorTable;
import com.akashic.hoshiekyblock.island.Island;

/**
 * The cobblestone generator: when water and lava make cobblestone (or stone) on an island, the island's generator
 * level may turn it into an ore ({@link GeneratorTable}).
 *
 * <p>1.7.10 fires no event when lava hardens. Lava flowing somewhere, or water flowing next to flowing lava, is the
 * only moment cobblestone can appear, so those spots are remembered and looked at on the next tick: one that turned
 * into cobblestone or stone was made by the generator.
 */
public final class GeneratorListener implements Listener {

    /** Team players this close hear about a rare block. */
    static final double TELL_RADIUS = 16;
    /** Where flowing lava sees water: the four sides and above. */
    private static final BlockFace[] LAVA_SIDES = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST,
        BlockFace.DOWN};

    private record Pos(int x, int y, int z) {}

    private final HoshiekyBlockPlugin plugin;
    private final Set<Pos> watching = new LinkedHashSet<>();
    private boolean scheduled;

    public GeneratorListener(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        Block from = event.getBlock();
        if (from.getWorld() != plugin.islandWorld().world() || !plugin.settings().generator().enabled()) {
            return;
        }
        Material liquid = from.getType();
        Block to = event.getToBlock();
        if (liquid == Material.LAVA || liquid == Material.STATIONARY_LAVA) {
            watch(to); // new flowing lava next to water hardens as it lands (or turns the water below to stone)
        } else if (liquid == Material.WATER || liquid == Material.STATIONARY_WATER) {
            for (BlockFace face : LAVA_SIDES) {
                Block near = to.getRelative(face);
                if (isFlowingLava(near)) {
                    watch(near);
                }
            }
        }
    }

    @SuppressWarnings("deprecation") // Block data: above 0 is flowing lava (a source would become obsidian).
    private static boolean isFlowingLava(Block block) {
        Material type = block.getType();
        return (type == Material.LAVA || type == Material.STATIONARY_LAVA) && block.getData() != 0;
    }

    private void watch(Block block) {
        Material type = block.getType();
        if (type == Material.COBBLESTONE || type == Material.STONE) {
            return; // already solid before the flow: not made now
        }
        watching.add(new Pos(block.getX(), block.getY(), block.getZ()));
        if (!scheduled) {
            scheduled = true;
            plugin.getServer().getScheduler().runTask(plugin, this::look);
        }
    }

    private void look() {
        scheduled = false;
        World world = plugin.islandWorld().world();
        GeneratorTable table = plugin.settings().generator().table();
        for (Pos pos : watching) {
            Block block = world.getBlockAt(pos.x(), pos.y(), pos.z());
            Material type = block.getType();
            if (type != Material.COBBLESTONE && type != Material.STONE) {
                continue;
            }
            Island island = plugin.registry().at(plugin.grid(), pos.x(), pos.z());
            if (island == null) {
                continue;
            }
            GeneratorTable.Drop drop = table.roll(island.generatorLevel(), ThreadLocalRandom.current().nextDouble(100));
            if (drop != null) {
                place(block, drop.block());
                made(island, block, drop);
            }
        }
        watching.clear();
    }

    @SuppressWarnings("deprecation") // setTypeIdAndData: the 1.7.10 way to set a block with its metadata.
    private static void place(Block block, GeneratorTable.Block what) {
        block.setTypeIdAndData(what.material().getId(), (byte) what.data(), false);
    }

    private void made(Island island, Block block, GeneratorTable.Drop drop) {
        boolean rare = drop.chance() <= GeneratorTable.RARE_CHANCE;
        plugin.effects().oreGenerated(block.getLocation(), rare);
        if (!rare) {
            return;
        }
        String key = "gerador.nomes." + drop.block().key();
        String name = plugin.messages().has(key) ? plugin.messages().text(key)
            : drop.block().material().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        List<Player> players = block.getWorld().getPlayers();
        for (Player player : players) {
            if (island.canBuild(player.getUniqueId())
                && player.getLocation().distanceSquared(center) <= TELL_RADIUS * TELL_RADIUS) {
                plugin.hud().actionBar(player, plugin.messages().text("gerador.raro", "bloco", name), false);
                plugin.effects().rareOre(player);
            }
        }
    }
}
