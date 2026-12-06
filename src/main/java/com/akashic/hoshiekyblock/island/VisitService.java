package com.akashic.hoshiekyblock.island;

import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.config.Messages;
import com.akashic.hoshiekyblock.teleport.TeleportService;
import com.akashic.hoshiekyblock.text.Components;

/**
 * Visiting other islands ({@code /ilha visitar}) and closing one's own to visitors ({@code /ilha trancar}). Visitors
 * only look: the protection already keeps everyone but the team from touching an island.
 */
public final class VisitService {

    /** Visits locked islands and is never pushed out of them. */
    public static final String BYPASS_PERMISSION = "hoshiekyblock.admin.visitar";

    private final HoshiekyBlockPlugin plugin;

    public VisitService(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    private Messages msg() {
        return plugin.messages();
    }

    private IslandRegistry registry() {
        return plugin.registry();
    }

    /** Whether the player may stand on the island: its team, anyone while it is open, staff always. */
    public static boolean mayEnter(Player player, Island island) {
        return !island.locked() || island.isTeam(player.getUniqueId()) || player.hasPermission(BYPASS_PERMISSION);
    }

    // ---------------------------------------------------------------- visitar

    public void visit(Player player, String name) {
        Island island = registry().ownedByName(name);
        if (island == null) {
            Player online = IslandService.onlineExact(name);
            island = online == null ? null : registry().owned(online.getUniqueId());
        }
        if (island == null) {
            msg().chat(player, "visitar.sem-ilha", "jogador", name);
            plugin.effects().error(player);
            return;
        }
        UUID id = player.getUniqueId();
        if (island.isTeam(id)) {
            plugin.islands().home(player, island.ownerName());
            return;
        }
        if (plugin.islands().isCreating(island.owner())) {
            msg().chat(player, "visitar.criando", "dono", island.ownerName());
            return;
        }
        if (!mayEnter(player, island)) {
            msg().chat(player, "visitar.trancada", "dono", island.ownerName());
            plugin.effects().error(player);
            return;
        }
        boolean instant = plugin.settings().warmupSeconds() <= 0
            || player.hasPermission(TeleportService.BYPASS_PERMISSION);
        if (!instant) {
            msg().chat(player, "visitar.teleportando", "dono", island.ownerName(), "segundos",
                String.valueOf(plugin.settings().warmupSeconds()));
        }
        UUID islandId = island.id();
        plugin.teleports().teleport(player, () -> {
            // Checked again on arrival: the owner may have locked it while the visitor waited.
            Island now = registry().byId(islandId);
            return now == null || !mayEnter(player, now) ? null : plugin.islands().safeHome(now);
        }, () -> {
            Island now = registry().byId(islandId);
            if (now == null) {
                return;
            }
            plugin.hud().actionBar(player, msg().text("visitar.chegou", "dono", now.ownerName()), false);
            for (UUID teammate : now.members().keySet()) {
                tellVisit(teammate, player);
            }
            tellVisit(now.owner(), player);
        });
    }

    private void tellVisit(UUID teammate, Player visitor) {
        Player online = Bukkit.getPlayer(teammate);
        if (online != null && online.canSee(visitor)) {
            plugin.hud().actionBar(online, msg().text("visitar.aviso-equipe", "jogador", visitor.getName()), false);
            plugin.effects().teamChime(online);
        }
    }

    // ---------------------------------------------------------------- trancar

    /** Opens or closes the player's island to visitors; closing sends the visitors on it to the spawn. */
    public void toggleLock(Player player) {
        Island island = plugin.islands().requireOwned(player, "trancar.so-dono");
        if (island == null) {
            return;
        }
        boolean locked = !island.locked();
        island.setLocked(locked);
        plugin.storage().save(island);
        if (locked) {
            int sent = 0;
            for (Player online : Bukkit.getOnlinePlayers()) {
                Location at = online.getLocation();
                if (at.getWorld() == plugin.islandWorld().world()
                    && registry().at(plugin.grid(), at.getBlockX(), at.getBlockZ()) == island
                    && !mayEnter(online, island)) {
                    msg().chat(online, "trancar.expulso", "dono", island.ownerName());
                    plugin.effects().farewell(online);
                    plugin.islands().sendToSpawn(online);
                    sent++;
                }
            }
            msg().chat(player, "trancar.trancada");
            if (sent > 0) {
                msg().chat(player, "trancar.visitantes-sairam", "quantos", String.valueOf(sent));
            }
            plugin.effects().sounds().play(player, Sound.DOOR_CLOSE, 0.8f, 0.9f);
        } else {
            msg().chat(player, "trancar.destrancada");
            plugin.effects().sounds().play(player, Sound.DOOR_OPEN, 0.8f, 1.1f);
        }
        plugin.effects().success(player);
        player.spigot().sendMessage(Components.join(Components.legacy("   "),
            Components.button(msg().text(locked ? "trancar.botao-destrancar" : "trancar.botao-trancar"),
                msg().text("trancar.dica"), "/ilha trancar", true)));
    }
}
