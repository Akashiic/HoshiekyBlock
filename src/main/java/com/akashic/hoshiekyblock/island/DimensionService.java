package com.akashic.hoshiekyblock.island;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.blueprint.Blueprint;
import com.akashic.hoshiekyblock.config.Messages;
import com.akashic.hoshiekyblock.config.Settings;
import com.akashic.hoshiekyblock.mission.MissionBook;
import com.akashic.hoshiekyblock.teleport.SafeLocations;
import com.akashic.hoshiekyblock.world.Dimension;
import com.akashic.hoshiekyblock.world.IslandWorld;

/**
 * The islands' nether and end: whether an island has opened them (a mission stage), building the island's piece of
 * a dimension the first time someone goes there, and taking players between the island and its dimensions.
 */
public final class DimensionService {

    private final HoshiekyBlockPlugin plugin;
    /** Builds running, by island; whoever arrives meanwhile waits for the same build. */
    private final Map<UUID, EnumMap<Dimension, CreationSequence>> building = new HashMap<>();
    private boolean shuttingDown;

    public DimensionService(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    private Messages msg() {
        return plugin.messages();
    }

    /** The colored name of a dimension, for messages. */
    public String nameOf(Dimension dimension) {
        return msg().text("dimensoes.nome." + dimension.key());
    }

    /** Whether the dimension is on (its world was created at startup). */
    public boolean enabled(Dimension dimension) {
        return plugin.dimensionWorld(dimension) != null;
    }

    /** Whether the island's team has done the mission stage that opens the dimension. */
    public boolean opened(Island island, Dimension dimension) {
        Settings.DimensionSettings settings = plugin.settings().dimensions().of(dimension);
        return settings.stage() <= 0
            || plugin.missionBook().stageNumberDone(settings.stage(), island.missionsDone());
    }

    /** The dimensions whose stage is this one, for the stage's prize and its card. */
    public List<Dimension> openedBy(int stageNumber) {
        return java.util.Arrays.stream(Dimension.values())
            .filter(d -> enabled(d) && plugin.settings().dimensions().of(d).stage() == stageNumber)
            .toList();
    }

    /**
     * Takes the player to the island's piece of {@code target} ({@code null}: the island itself), saying why not when
     * it cannot. Builds the piece first if nobody has been there yet.
     */
    public void travel(Player player, Island island, Dimension target) {
        if (target == null) {
            arrive(player, island, null, plugin.islands().safeHome(island));
            return;
        }
        if (!enabled(target)) {
            refuse(player, msg().text("dimensoes.desligada", "dimensao", nameOf(target)));
            return;
        }
        if (!opened(island, target)) {
            int number = plugin.settings().dimensions().of(target).stage();
            MissionBook.Stage stage = plugin.missionBook().stageNumbered(number);
            refuse(player, msg().text("dimensoes.trancada", "dimensao", nameOf(target), "etapa",
                stage == null ? String.valueOf(number) : stage.name()));
            return;
        }
        if (island.built(target)) {
            arrive(player, island, target, homeIn(island, target));
            return;
        }
        CreationSequence running = building.getOrDefault(island.id(), new EnumMap<>(Dimension.class)).get(target);
        if (running != null) {
            plugin.hud().actionBar(player, msg().text("dimensoes.construindo", "dimensao", nameOf(target)), true);
            return;
        }
        build(player, island, target);
    }

    private void refuse(Player player, String text) {
        plugin.hud().actionBar(player, text, true);
        plugin.effects().error(player);
    }

    private void build(Player player, Island island, Dimension dimension) {
        World world = plugin.dimensionWorld(dimension).world();
        int cx = island.centerX();
        int cz = island.centerZ();
        int y = island.centerY();
        island.markBuilt(dimension); // saved when the build completes; a stop halfway completes it at once
        msg().chat(player, "dimensoes.criando", "dimensao", nameOf(dimension));
        plugin.effects().creationStarted(player);
        UUID islandId = island.id();
        UUID playerId = player.getUniqueId();
        CreationSequence[] holder = new CreationSequence[1];
        CreationSequence sequence = new CreationSequence(plugin, island, player, plugin.dimensionBlueprint(dimension),
            world, cx, y, cz, plugin.settings().creationTicks(), "dimensoes.estagio." + dimension.key(),
            msg().text("dimensoes.bossbar-pronta", "dimensao", nameOf(dimension)), () -> {
                EnumMap<Dimension, CreationSequence> forIsland = building.get(islandId);
                if (forIsland != null) {
                    forIsland.remove(dimension);
                    if (forIsland.isEmpty()) {
                        building.remove(islandId);
                    }
                }
                if (shuttingDown) {
                    return; // finishNow closes the bar; nothing may be scheduled now
                }
                plugin.getServer().getScheduler().runTaskLater(plugin, holder[0].bar()::close, 40);
                plugin.getLogger().info("Ilha #" + island.index() + " de " + island.ownerName() + ": "
                    + dimension.key() + " construído em (" + cx + ", " + y + ", " + cz + ").");
                Player online = Bukkit.getPlayer(playerId);
                if (online != null && !online.isDead() && plugin.registry().byId(islandId) == island) {
                    arrive(online, island, dimension, homeIn(island, dimension));
                }
            });
        holder[0] = sequence;
        building.computeIfAbsent(islandId, k -> new EnumMap<>(Dimension.class)).put(dimension, sequence);
        sequence.runTaskTimer(plugin, 10, 1);
    }

    private void arrive(Player player, Island island, Dimension dimension, Location destination) {
        if (!plugin.teleports().teleportNow(player, destination)) {
            if (!player.isDead()) {
                msg().chat(player, "teleporte.bloqueado");
            }
            return;
        }
        plugin.effects().dimensionArrived(player, dimension);
        boolean own = island.canBuild(player.getUniqueId());
        String subtitle = dimension == null
            ? own ? msg().text("dimensoes.volta-propria") : msg().text("dimensoes.volta", "dono", island.ownerName())
            : own ? msg().text("dimensoes.subtitulo-propria")
            : msg().text("dimensoes.subtitulo", "dono", island.ownerName());
        plugin.hud().title(player, dimension == null ? msg().text("dimensoes.titulo-ilha") : nameOf(dimension),
            subtitle, 5, 40, 15);
    }

    /** Where players arrive in the island's piece of the dimension: the model's {@code @}, or a safe spot near. */
    public Location homeIn(Island island, Dimension dimension) {
        IslandWorld islandWorld = plugin.dimensionWorld(dimension);
        World world = islandWorld.world();
        int cx = island.centerX();
        int cz = island.centerZ();
        int y = island.centerY();
        Blueprint source = plugin.dimensionBlueprint(dimension).source();
        Location home = source.home()
            .map(h -> new Location(world, cx + h.dx() + 0.5, y + h.dy(), cz + h.dz() + 0.5, source.homeYaw(), 0f))
            .orElse(new Location(world, cx + 0.5, y + 1, cz + 0.5, source.homeYaw(), 0f));
        Location safe = SafeLocations.find(home, cx, cz, y);
        return safe != null ? safe : SafeLocations.emergencyPlatform(world, island);
    }

    /** Whether a piece of the island is being built right now. */
    public boolean isBuilding(UUID islandId) {
        return building.containsKey(islandId);
    }

    /** Completes every build still running (the plugin is stopping). */
    public void shutdown() {
        shuttingDown = true;
        for (EnumMap<Dimension, CreationSequence> forIsland : List.copyOf(building.values())) {
            for (CreationSequence sequence : List.copyOf(forIsland.values())) {
                sequence.finishNow();
            }
        }
        building.clear();
    }
}
