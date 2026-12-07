package com.akashic.hoshiekyblock.island;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import net.md_5.bungee.api.chat.BaseComponent;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.blueprint.Blueprint;
import com.akashic.hoshiekyblock.blueprint.ResolvedBlueprint;
import com.akashic.hoshiekyblock.config.Messages;
import com.akashic.hoshiekyblock.grid.IslandGrid;
import com.akashic.hoshiekyblock.grid.IslandPlacer;
import com.akashic.hoshiekyblock.invite.Invite;
import com.akashic.hoshiekyblock.teleport.SafeLocations;
import com.akashic.hoshiekyblock.teleport.TeleportService;
import com.akashic.hoshiekyblock.text.ChatCenter;
import com.akashic.hoshiekyblock.text.Components;

/**
 * What players do with islands: create, go home, build a team, call helpers, accept, refuse, remove, leave, hand
 * over, delete, move the home point. Each action checks its rules, changes the registry, saves, and tells everyone
 * involved (chat, title, action bar, effects).
 *
 * <p>The owner and the team share the island and its progress; only the owner adds or removes team members and
 * hands the island over. Helpers ({@code /ilha adicionar}) only build there. Joining a team means giving up one's
 * own island; an island its last player leaves is deleted ({@link #delete}).
 */
public final class IslandService {

    /** How long "/ilha sair" waits for the confirmation. */
    static final long LEAVE_CONFIRM_MILLIS = 10_000;

    private final HoshiekyBlockPlugin plugin;
    private final Map<UUID, CreationSequence> creating = new HashMap<>();
    private final Map<UUID, LeaveRequest> leaveConfirm = new HashMap<>();
    private final Map<UUID, TransferRequest> transferConfirm = new HashMap<>();
    /** Owners whose island was finished while they were dead: they respawn on it. */
    private final Set<UUID> arriveOnRespawn = new HashSet<>();
    private boolean shuttingDown;

    /** How long the warning about losing one's island (accepting a team invite) waits for the confirmation. */
    static final long JOIN_CONFIRM_MILLIS = 30_000;

    private final Map<UUID, Long> joinConfirm = new HashMap<>();

    /** A "/ilha sair" waiting for its confirmation: which island, and until when. */
    private record LeaveRequest(UUID island, long until) {
    }

    /** A "/ilha transferir" waiting for its confirmation: which island, to whom, and until when. */
    private record TransferRequest(UUID island, UUID target, long until) {
    }

    public IslandService(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    private Messages msg() {
        return plugin.messages();
    }

    private IslandRegistry registry() {
        return plugin.registry();
    }

    public boolean isCreating(UUID player) {
        return creating.containsKey(player);
    }

    // ---------------------------------------------------------------- criar

    public void create(Player player) {
        UUID id = player.getUniqueId();
        if (registry().owned(id) != null) {
            msg().chat(player, "criar.ja-tem");
            plugin.effects().error(player);
            return;
        }
        Island team = registry().teamOf(id);
        if (team != null) {
            msg().chat(player, "criar.no-time", "dono", team.ownerName());
            plugin.effects().error(player);
            return;
        }
        World world = plugin.islandWorld().world();
        IslandGrid grid = plugin.grid();
        ResolvedBlueprint blueprint = plugin.blueprint();

        long index = registry().nextIndex();
        int[] center = IslandPlacer.next(grid.spacing(),
            (x, z, d) -> !registry().near(x, z, d).isEmpty() || plugin.eraser().pendingNear(x, z, d));
        int cx = center[0];
        int cz = center[1];
        int y = grid.height();
        Blueprint source = blueprint.source();
        HomePoint home = source.home()
            .map(h -> new HomePoint(cx + h.dx() + 0.5, y + h.dy(), cz + h.dz() + 0.5, source.homeYaw(), 0f))
            .orElse(new HomePoint(cx + 0.5, y + 1, cz + 0.5, source.homeYaw(), 0f));
        Island island = new Island(UUID.randomUUID(), index, cx, y, cz, id, player.getName(), home,
            System.currentTimeMillis());
        registry().add(island);
        plugin.getLogger().info(player.getName() + " criou a ilha #" + index + " em (" + cx + ", " + y + ", " + cz
            + ").");

        msg().chat(player, "criar.iniciando");
        plugin.hud().title(player, msg().text("criar.titulo"), msg().text("criar.subtitulo"), 10, 60, 10);
        plugin.effects().creationStarted(player);

        CreationSequence sequence = new CreationSequence(plugin, island, player, blueprint, world, cx, y, cz,
            plugin.settings().creationTicks(), "bossbar.estagio", msg().text("bossbar.ilha-pronta"),
            () -> created(id));
        creating.put(id, sequence);
        sequence.runTaskTimer(plugin, 10, 1);
    }

    /** The island is built and saved: bring its owner over with a fade to black. */
    private void created(UUID ownerId) {
        CreationSequence sequence = creating.remove(ownerId);
        if (sequence == null || shuttingDown) {
            return;
        }
        Island island = sequence.island();
        Player player = Bukkit.getPlayer(ownerId);
        if (player == null || player.isDead()) {
            plugin.getServer().getScheduler().runTaskLater(plugin, sequence.bar()::close, 40);
            if (player != null) {
                arriveOnRespawn.add(ownerId);
                msg().chat(player, "criar.pronta-renascer");
            }
            return;
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0, true), true);
        plugin.effects().sounds().play(player, Sound.PORTAL_TRIGGER, 0.4f, 1.8f);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                sequence.bar().close();
                return;
            }
            boolean moved = plugin.teleports().teleportNow(player, safeHome(island));
            player.removePotionEffect(PotionEffectType.BLINDNESS);
            if (!moved) {
                sequence.bar().close();
                if (player.isDead()) {
                    arriveOnRespawn.add(ownerId);
                    msg().chat(player, "criar.pronta-renascer");
                } else {
                    msg().chat(player, "teleporte.bloqueado");
                }
                return;
            }
            plugin.effects().islandBorn(player, sequence.origin());
            plugin.hud().title(player, msg().text("criar.titulo-pronta"),
                msg().text("criar.subtitulo-pronta", "jogador", player.getName()), 5, 70, 20);
            for (String line : msg().lines("criar.pronta", "jogador", player.getName())) {
                player.sendMessage(line);
            }
            player.spigot().sendMessage(Components.button(msg().text("criar.botao-ajuda"),
                msg().text("criar.dica-ajuda"), "/ilha ajuda", true));
            plugin.getServer().getScheduler().runTaskLater(plugin, sequence.bar()::close, 60);
        }, 14);
    }

    // ---------------------------------------------------------------- casa

    /** Goes to an island: {@code ownerName} picks one; without it, the player's own (or only) island. */
    public void home(Player player, String ownerName) {
        UUID id = player.getUniqueId();
        List<Island> islands = registry().islandsOf(id);
        if (islands.isEmpty()) {
            requireIsland(player);
            return;
        }
        Island island;
        if (ownerName != null) {
            island = IslandRegistry.byOwnerName(islands, ownerName);
            if (island == null) {
                msg().chat(player, "casa.nao-membro", "dono", ownerName);
                plugin.effects().error(player);
                return;
            }
        } else if (registry().main(id) != null) {
            island = registry().main(id);
        } else if (islands.size() == 1) {
            island = islands.get(0);
        } else {
            pick(player, "casa.escolher", "casa", islands);
            return;
        }
        if (creating.containsKey(island.owner())) {
            msg().chat(player, "casa.criando");
            return;
        }
        boolean instant = plugin.settings().warmupSeconds() <= 0
            || player.hasPermission(TeleportService.BYPASS_PERMISSION);
        if (!instant) {
            msg().chat(player, "casa.teleportando", "segundos", String.valueOf(plugin.settings().warmupSeconds()));
        }
        UUID islandId = island.id();
        plugin.teleports().teleport(player, () -> {
            Island now = stillTeam(islandId, id);
            return now == null ? null : safeHome(now);
        }, () -> {
            Island now = stillTeam(islandId, id);
            if (now != null) {
                plugin.hud().actionBar(player, now.inTeam(id)
                    ? msg().text("casa.chegou-dono")
                    : msg().text("casa.chegou-membro", "dono", now.ownerName()), false);
            }
        });
    }

    /** The island, if the player still belongs to it (they may have been removed while the teleport charged). */
    private Island stillTeam(UUID islandId, UUID player) {
        Island island = registry().byId(islandId);
        return island != null && island.canBuild(player) ? island : null;
    }

    /** Asks which island: one button per island, each running {@code /ilha <sub> <owner>}. */
    void pick(Player player, String headerKey, String sub, List<Island> islands) {
        msg().chat(player, headerKey);
        List<BaseComponent[]> pieces = new ArrayList<>();
        for (Island island : islands) {
            pieces.add(Components.legacy("   "));
            pieces.add(Components.button(
                msg().text(island.inTeam(player.getUniqueId()) ? "escolha.botao-propria" : "escolha.botao",
                    "dono", island.ownerName()),
                msg().text("escolha.dica-" + sub, "dono", island.ownerName()),
                "/ilha " + sub + " " + island.ownerName(), true));
        }
        player.spigot().sendMessage(Components.join(pieces.toArray(BaseComponent[][]::new)));
    }

    /** The island's home, or the nearest safe spot, or an emergency block when the island has been dug away. */
    public Location safeHome(Island island) {
        World world = plugin.islandWorld().world();
        Location safe = SafeLocations.find(world, island);
        if (safe != null) {
            return safe;
        }
        plugin.getLogger().warning("A ilha #" + island.index() + " de " + island.ownerName()
            + " não tem onde pisar; colocando um bloco de emergência no centro.");
        return SafeLocations.emergencyPlatform(world, island);
    }

    // ---------------------------------------------------------------- definircasa

    public void setHome(Player player) {
        Island island = requireMain(player, "casa.definir-so-dono");
        if (island == null) {
            return;
        }
        Location here = player.getLocation();
        if (!plugin.islandWorld().is(here.getWorld())
            || registry().at(plugin.grid(), here.getBlockX(), here.getBlockZ()) != island) {
            msg().chat(player, "casa.fora-da-ilha");
            plugin.effects().error(player);
            return;
        }
        if (!SafeLocations.isSafe(here)) {
            msg().chat(player, "casa.local-inseguro");
            plugin.effects().error(player);
            return;
        }
        island.setHome(HomePoint.of(here));
        plugin.storage().save(island);
        msg().chat(player, "casa.definida");
        plugin.effects().homeSet(player);
    }

    // ---------------------------------------------------------------- convites (ajudante e time)

    /** {@code /ilha adicionar}: invites a helper, who may build here and keeps their own island. */
    public void invite(Player player, String targetName) {
        Island island = requireMain(player, "convite.so-dono");
        if (island != null) {
            sendInvite(player, island, targetName, false);
        }
    }

    /** {@code /ilha time add}: invites someone to share the island (owner only). */
    public void inviteTeam(Player player, String targetName) {
        Island island = requireOwner(player, "time.so-dono");
        if (island != null) {
            sendInvite(player, island, targetName, true);
        }
    }

    private void sendInvite(Player player, Island island, String targetName, boolean team) {
        Player target = onlineExact(targetName);
        if (target == null) {
            msg().chat(player, "geral.jogador-offline", "jogador", targetName);
            plugin.effects().error(player);
            return;
        }
        if (target.equals(player)) {
            msg().chat(player, "convite.voce-mesmo");
            plugin.effects().error(player);
            return;
        }
        UUID targetId = target.getUniqueId();
        if (team ? island.inTeam(targetId) : island.canBuild(targetId)) {
            msg().chat(player, team ? "time.ja-no-time" : "convite.ja-membro", "jogador", target.getName());
            plugin.effects().error(player);
            return;
        }
        Invite pending = plugin.invites().get(targetId);
        if (pending != null && pending.islandId().equals(island.id()) && pending.team() == team) {
            msg().chat(player, "convite.ja-convidado", "jogador", target.getName());
            return;
        }
        int limit = plugin.settings().memberLimit();
        boolean alreadyCounted = team && island.helpers().containsKey(targetId);
        if (!alreadyCounted && island.memberCount() + plugin.invites().pendingFor(island.id()) >= limit) {
            msg().chat(player, "convite.equipe-cheia", "limite", String.valueOf(limit));
            plugin.effects().error(player);
            return;
        }

        int seconds = plugin.settings().inviteSeconds();
        Invite invite = new Invite(island.id(), player.getUniqueId(), player.getName(), targetId, target.getName(),
            System.currentTimeMillis() + seconds * 1000L, team);
        plugin.invites().put(invite, this::expired);
        joinConfirm.remove(targetId);

        String kind = team ? "time" : "convite";
        msg().chat(player, kind + ".enviado", "jogador", target.getName(), "segundos", String.valueOf(seconds));
        plugin.effects().success(player);

        for (String line : msg().lines(kind + ".recebido", "dono", player.getName(), "segundos",
            String.valueOf(seconds))) {
            target.sendMessage(line);
        }
        if (team) {
            // Say now what accepting costs; accepting asks once more.
            String warning = joinWarning(targetId);
            if (warning != null) {
                for (String line : msg().lines(warning, "dono", island.ownerName(), "herdeiro",
                    heirName(registry().owned(targetId)), "outro", ownerOfTeam(targetId))) {
                    target.sendMessage(line);
                }
            }
        }
        target.spigot().sendMessage(Components.join(
            Components.legacy("   "),
            Components.button(msg().text("convite.botao-aceitar"), msg().text(kind + ".dica-aceitar", "dono",
                player.getName()), "/ilha aceitar", true),
            Components.legacy("   "),
            Components.button(msg().text("convite.botao-recusar"), msg().text("convite.dica-recusar"),
                "/ilha recusar", true)));
        plugin.hud().title(target, msg().text(kind + ".titulo"), msg().text(kind + ".subtitulo", "dono",
            player.getName()), 10, 50, 15);
        plugin.effects().inviteReceived(target);
    }

    /**
     * What joining a team costs the player, as the key of the warning: their island is deleted, or passed to their
     * team, or they leave another team; {@code null} when it costs nothing.
     */
    private String joinWarning(UUID player) {
        Island own = registry().owned(player);
        if (own != null) {
            return own.team().isEmpty() ? "time.aviso-apaga" : "time.aviso-passa";
        }
        return registry().teamOf(player) != null ? "time.aviso-sai" : null;
    }

    /** Who would get the island if its owner left: the first who joined the team. */
    private static String heirName(Island island) {
        if (island == null || island.team().isEmpty()) {
            return "";
        }
        return island.team().values().iterator().next();
    }

    private String ownerOfTeam(UUID player) {
        Island other = registry().teamOf(player);
        return other == null ? "" : other.ownerName();
    }

    private void expired(Invite invite) {
        joinConfirm.remove(invite.target());
        Player inviter = Bukkit.getPlayer(invite.inviter());
        if (inviter != null) {
            msg().chat(inviter, "convite.expirou-dono", "jogador", invite.targetName());
        }
        Player target = Bukkit.getPlayer(invite.target());
        if (target != null) {
            msg().chat(target, "convite.expirou", "dono", invite.inviterName());
        }
    }

    /** {@code /ilha aceitar}; {@code confirmed} is the second click after the warning of a team invite. */
    public void accept(Player player, boolean confirmed) {
        UUID id = player.getUniqueId();
        Invite invite = plugin.invites().get(id);
        Island island = invite == null ? null : registry().byId(invite.islandId());
        if (island == null) {
            plugin.invites().remove(id);
            msg().chat(player, "convite.nenhum");
            plugin.effects().error(player);
            return;
        }
        if (invite.team()) {
            acceptTeam(player, invite, island, confirmed);
            return;
        }
        plugin.invites().remove(id);
        if (island.canBuild(id)) {
            msg().chat(player, "convite.ja-faz-parte", "dono", island.ownerName());
            plugin.effects().error(player);
            return;
        }
        if (island.memberCount() >= plugin.settings().memberLimit()) {
            msg().chat(player, "convite.equipe-cheia-aceitar", "dono", island.ownerName());
            plugin.effects().error(player);
            return;
        }
        registry().addHelper(island, id, player.getName());
        plugin.storage().save(island);

        msg().chat(player, "convite.aceito", "dono", island.ownerName());
        player.spigot().sendMessage(Components.join(Components.legacy("   "),
            Components.button(msg().text("convite.botao-ir"), msg().text("convite.dica-ir"),
                "/ilha casa " + island.ownerName(), true)));
        plugin.hud().title(player, msg().text("convite.titulo-bem-vindo"), msg().text("convite.subtitulo-bem-vindo",
            "dono", island.ownerName()), 10, 60, 20);
        plugin.effects().memberJoined(player);
        notifyTeam(island, id, "equipe.entrou", "jogador", player.getName());
    }

    private void acceptTeam(Player player, Invite invite, Island island, boolean confirmed) {
        UUID id = player.getUniqueId();
        if (island.inTeam(id)) {
            plugin.invites().remove(id);
            msg().chat(player, "convite.ja-faz-parte", "dono", island.ownerName());
            plugin.effects().error(player);
            return;
        }
        Island own = registry().owned(id);
        if (creating.containsKey(id) || own != null && plugin.dimensions().isBuilding(own.id())) {
            msg().chat(player, "casa.criando");
            return;
        }
        String warning = joinWarning(id);
        long now = System.currentTimeMillis();
        Long until = joinConfirm.get(id);
        if (warning != null && (!confirmed || until == null || now > until)) {
            joinConfirm.put(id, now + JOIN_CONFIRM_MILLIS);
            player.sendMessage(msg().text("ajuda.linha"));
            for (String line : msg().lines(warning, "dono", island.ownerName(), "herdeiro", heirName(own), "outro",
                ownerOfTeam(id))) {
                player.sendMessage(line);
            }
            player.spigot().sendMessage(Components.join(Components.legacy("   "),
                Components.button(msg().text(warning.equals("time.aviso-apaga") ? "time.botao-confirmar-apagar"
                    : "time.botao-confirmar"), msg().text("time.dica-confirmar"), "/ilha aceitar confirmar", true),
                Components.legacy("   "),
                Components.button(msg().text("convite.botao-recusar"), msg().text("convite.dica-recusar"),
                    "/ilha recusar", true)));
            player.sendMessage(msg().text("ajuda.linha"));
            plugin.effects().error(player);
            return;
        }
        joinConfirm.remove(id);
        plugin.invites().remove(id);
        if (!island.helpers().containsKey(id) && island.memberCount() >= plugin.settings().memberLimit()) {
            msg().chat(player, "convite.equipe-cheia-aceitar", "dono", island.ownerName());
            plugin.effects().error(player);
            return;
        }
        if (own != null) {
            giveUp(player, own, "entrou no time de " + island.ownerName());
        }
        Island other = registry().teamOf(id);
        if (other != null) {
            registry().removeTeam(other, id);
            plugin.storage().save(other);
            notifyTeam(other, id, "equipe.saiu", "jogador", player.getName());
        }
        registry().addTeam(island, id, player.getName());
        plugin.storage().save(island);
        plugin.getLogger().info(player.getName() + " entrou no time da ilha #" + island.index() + " de "
            + island.ownerName() + ".");

        msg().chat(player, "time.aceito", "dono", island.ownerName());
        plugin.hud().title(player, msg().text("time.titulo-bem-vindo"), msg().text("time.subtitulo-bem-vindo",
            "dono", island.ownerName()), 10, 60, 20);
        plugin.effects().memberJoined(player);
        notifyTeam(island, id, "time.entrou", "jogador", player.getName());
        UUID islandId = island.id();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Island fresh = registry().byId(islandId);
            if (player.isOnline() && fresh != null && fresh.inTeam(id)
                && plugin.teleports().teleportNow(player, safeHome(fresh))) {
                plugin.effects().teleportArrived(player);
            }
        }, 20);
    }

    public void deny(Player player) {
        joinConfirm.remove(player.getUniqueId());
        Invite invite = plugin.invites().remove(player.getUniqueId());
        if (invite == null) {
            msg().chat(player, "convite.nenhum");
            return;
        }
        msg().chat(player, "convite.recusado-voce", "dono", invite.inviterName());
        Player inviter = Bukkit.getPlayer(invite.inviter());
        if (inviter != null) {
            msg().chat(inviter, "convite.recusado-dono", "jogador", player.getName());
            plugin.effects().error(inviter);
        }
    }

    // ---------------------------------------------------------------- remover

    /** {@code /ilha remover}: takes a helper out (owner or team). */
    public void remove(Player player, String name) {
        Island island = requireMain(player, "remover.so-dono");
        if (island == null) {
            return;
        }
        if (name.equalsIgnoreCase(player.getName())) {
            msg().chat(player, "remover.voce-mesmo");
            plugin.effects().error(player);
            return;
        }
        UUID helper = find(island.helperByName(name), name, island.helpers());
        if (helper == null) {
            boolean teammate = island.teamByName(name) != null || island.ownerName().equalsIgnoreCase(name);
            msg().chat(player, teammate ? "remover.e-do-time" : "remover.nao-membro", "jogador", name);
            plugin.effects().error(player);
            return;
        }
        String helperName = island.nameOf(helper);
        registry().removeHelper(island, helper);
        plugin.storage().save(island);

        msg().chat(player, "remover.removido", "jogador", helperName);
        plugin.effects().success(player);
        Player removed = Bukkit.getPlayer(helper);
        if (removed != null) {
            msg().chat(removed, "remover.voce-foi-removido", "dono", island.ownerName());
            plugin.hud().title(removed, msg().text("remover.titulo"), msg().text("remover.subtitulo", "dono",
                island.ownerName()), 10, 50, 15);
            plugin.effects().farewell(removed);
            leaveIslandArea(removed, island);
        }
        notifyTeam(island, player.getUniqueId(), "equipe.removido", "jogador", helperName);
    }

    /** {@code /ilha time remover}: takes someone out of the team (owner only); they are left without an island. */
    public void removeTeam(Player player, String name) {
        Island island = requireOwner(player, "time.so-dono");
        if (island == null) {
            return;
        }
        if (name.equalsIgnoreCase(player.getName())) {
            msg().chat(player, "time.remover-voce-mesmo");
            plugin.effects().error(player);
            return;
        }
        UUID member = find(island.teamByName(name), name, island.team());
        if (member == null) {
            msg().chat(player, "time.nao-e-do-time", "jogador", name);
            plugin.effects().error(player);
            return;
        }
        String memberName = island.nameOf(member);
        registry().removeTeam(island, member);
        plugin.storage().save(island);
        plugin.getLogger().info(player.getName() + " tirou " + memberName + " do time da ilha #" + island.index()
            + ".");

        msg().chat(player, "time.removido", "jogador", memberName);
        plugin.effects().success(player);
        Player removed = Bukkit.getPlayer(member);
        if (removed != null) {
            msg().chat(removed, "time.voce-foi-removido", "dono", island.ownerName());
            plugin.hud().title(removed, msg().text("remover.titulo"), msg().text("time.subtitulo-removido", "dono",
                island.ownerName()), 10, 50, 15);
            plugin.effects().farewell(removed);
            offerCreate(removed);
            leaveIslandArea(removed, island);
        }
        notifyTeam(island, player.getUniqueId(), "time.saiu-aviso", "jogador", memberName);
    }

    /** The player named, by the last name we saw or, if they are online, by their current name. */
    private static UUID find(UUID byName, String name, Map<UUID, String> among) {
        if (byName != null) {
            return byName;
        }
        Player online = onlineExact(name);
        return online != null && among.containsKey(online.getUniqueId()) ? online.getUniqueId() : null;
    }

    // ---------------------------------------------------------------- sair

    /**
     * Leaves an island: one the player helps on, their team's, or their own (it goes to the team, or is deleted if
     * nobody is left). {@code ownerName} picks it, needed only with several. Always asks for confirmation.
     */
    public void leave(Player player, String ownerName) {
        UUID id = player.getUniqueId();
        List<Island> islands = registry().islandsOf(id);
        Island island;
        if (islands.isEmpty()) {
            requireIsland(player);
            return;
        } else if (ownerName != null) {
            island = IslandRegistry.byOwnerName(islands, ownerName);
            if (island == null) {
                msg().chat(player, "sair.nao-membro", "dono", ownerName);
                plugin.effects().error(player);
                return;
            }
        } else if (islands.size() == 1) {
            island = islands.get(0);
        } else {
            pick(player, "sair.escolher", "sair", islands);
            return;
        }
        boolean owner = island.isOwner(id);
        if (owner && (creating.containsKey(id) || plugin.dimensions().isBuilding(island.id()))) {
            msg().chat(player, "casa.criando");
            return;
        }
        String heir = heirName(island);
        String kind = !island.inTeam(id) ? "ajudante" : !owner ? "time" : heir.isEmpty() ? "apagar" : "passar";
        long now = System.currentTimeMillis();
        LeaveRequest request = leaveConfirm.get(id);
        if (request == null || now > request.until() || !request.island().equals(island.id())) {
            leaveConfirm.put(id, new LeaveRequest(island.id(), now + LEAVE_CONFIRM_MILLIS));
            for (String line : msg().lines("sair.confirmar-" + kind, "dono", island.ownerName(), "herdeiro", heir)) {
                player.sendMessage(line);
            }
            player.spigot().sendMessage(Components.join(Components.legacy("   "),
                Components.button(msg().text(kind.equals("apagar") ? "sair.botao-apagar" : "sair.botao-confirmar"),
                    msg().text("sair.dica-confirmar"), "/ilha sair " + island.ownerName(), true)));
            if (kind.equals("apagar")) {
                plugin.effects().error(player);
            }
            return;
        }
        leaveConfirm.remove(id);
        switch (kind) {
            case "ajudante" -> {
                registry().removeHelper(island, id);
                plugin.storage().save(island);
                msg().chat(player, "sair.saiu", "dono", island.ownerName());
                notifyTeam(island, id, "equipe.saiu", "jogador", player.getName());
            }
            case "time" -> {
                registry().removeTeam(island, id);
                plugin.storage().save(island);
                msg().chat(player, "sair.saiu-time", "dono", island.ownerName());
                offerCreate(player);
                notifyTeam(island, id, "time.saiu-aviso", "jogador", player.getName());
            }
            default -> {
                giveUp(player, island, "o dono saiu");
                msg().chat(player, kind.equals("apagar") ? "sair.apagou" : "sair.passou", "herdeiro", heir);
                offerCreate(player);
            }
        }
        plugin.effects().farewell(player);
        leaveIslandArea(player, island);
    }

    /**
     * The owner gives up their island: it goes to the first who joined its team, or, with no team, it is deleted.
     */
    private void giveUp(Player owner, Island island, String reason) {
        UUID id = owner.getUniqueId();
        if (island.team().isEmpty()) {
            delete(island, owner.getName() + ": " + reason, id);
            return;
        }
        UUID heir = island.team().keySet().iterator().next();
        String heirName = island.nameOf(heir);
        registry().transfer(island, heir);
        registry().removeTeam(island, id);
        plugin.storage().save(island);
        plugin.getLogger().info(owner.getName() + " saiu da ilha #" + island.index() + " (" + reason
            + "); agora ela é de " + heirName + ".");
        Player online = Bukkit.getPlayer(heir);
        if (online != null) {
            msg().chat(online, "transferir.recebeu", "dono", owner.getName());
            plugin.hud().title(online, msg().text("transferir.titulo"), msg().text("transferir.subtitulo", "dono",
                owner.getName()), 10, 60, 20);
            plugin.effects().memberJoined(online);
        }
        for (UUID other : island.everyone()) {
            Player each = Bukkit.getPlayer(other);
            if (each != null && !other.equals(heir)) {
                msg().chat(each, "equipe.novo-dono", "jogador", heirName, "dono", owner.getName());
                plugin.effects().teamChime(each);
            }
        }
    }

    /** A button to create a new island, for someone just left without one. */
    private void offerCreate(Player player) {
        if (registry().main(player.getUniqueId()) == null) {
            player.spigot().sendMessage(Components.join(Components.legacy("   "),
                Components.button(msg().text("geral.botao-criar"), msg().text("geral.dica-criar"), "/ilha criar",
                    true)));
        }
    }

    // ---------------------------------------------------------------- apagar

    /**
     * Deletes the island: nobody belongs to it any more, players on it go to the spawn, its file goes to
     * {@code dados/apagadas/} and its blocks are erased bit by bit. False (nothing done) while it is being built.
     *
     * @param except who caused it (not told again), or {@code null}
     */
    public boolean delete(Island island, String reason, UUID except) {
        if (creating.containsKey(island.owner()) || plugin.dimensions().isBuilding(island.id())) {
            return false;
        }
        List<UUID> told = island.everyone();
        plugin.invites().removeForIsland(island.id());
        registry().remove(island);
        plugin.storage().archive(island, reason);
        plugin.eraser().evacuate(island);
        plugin.eraser().erase(island);
        plugin.getLogger().info("Ilha #" + island.index() + " de " + island.ownerName() + " apagada (" + reason
            + "); os blocos somem aos poucos. O arquivo foi para dados/apagadas/" + island.id() + ".yml.");
        for (UUID player : told) {
            Player online = Bukkit.getPlayer(player);
            if (online != null && !player.equals(except)) {
                msg().chat(online, "apagar.aviso", "dono", island.ownerName());
                plugin.effects().farewell(online);
                offerCreate(online);
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- time / equipe

    /** {@code /ilha time}: {@code add|remover <jogador>}, {@code lista [dono]}, or a list with no arguments. */
    public void teamCommand(Player player, String[] args) {
        String action = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "lista";
        switch (action) {
            case "add", "adicionar", "convidar", "invite" -> {
                if (args.length < 3) {
                    msg().chat(player, "geral.uso", "uso", "/ilha time add <jogador>");
                } else {
                    inviteTeam(player, args[2]);
                }
            }
            case "remover", "remove", "expulsar", "kick" -> {
                if (args.length < 3) {
                    msg().chat(player, "geral.uso", "uso", "/ilha time remover <jogador>");
                } else {
                    removeTeam(player, args[2]);
                }
            }
            case "lista", "list", "ver" -> team(player, args.length >= 3 ? args[2] : null);
            default -> team(player, args[1]); // "/ilha equipe <dono>", as before
        }
    }

    /** Shows an island's people: owner, team, helpers, who is online, and the island's state. */
    public void team(Player player, String ownerName) {
        UUID id = player.getUniqueId();
        List<Island> islands = registry().islandsOf(id);
        if (islands.isEmpty()) {
            requireIsland(player);
            return;
        }
        Island island;
        if (ownerName != null) {
            island = IslandRegistry.byOwnerName(islands, ownerName);
            if (island == null) {
                msg().chat(player, "equipe.nao-membro", "dono", ownerName);
                plugin.effects().error(player);
                return;
            }
        } else if (registry().main(id) != null) {
            island = registry().main(id);
        } else if (islands.size() == 1) {
            island = islands.get(0);
        } else {
            pick(player, "equipe.escolher", "equipe", islands);
            return;
        }
        boolean owner = island.isOwner(id);
        boolean mine = island.inTeam(id);
        player.sendMessage(msg().text("ajuda.linha"));
        player.sendMessage(ChatCenter.center(msg().text("equipe.titulo", "dono", island.ownerName())));
        player.sendMessage("");
        player.sendMessage(memberLine(island.owner(), island.ownerName(), msg().text("equipe.cargo-dono")));
        String teamRole = msg().text("equipe.cargo-time");
        for (Map.Entry<UUID, String> member : island.team().entrySet()) {
            String line = memberLine(member.getKey(), member.getValue(), teamRole);
            if (!owner) {
                player.sendMessage(line);
                continue;
            }
            // The owner manages the team from here: the buttons type the command, Enter confirms.
            player.spigot().sendMessage(Components.join(Components.legacy(line + "  "),
                Components.button(msg().text("equipe.botao-remover"), msg().text("equipe.dica-remover-time",
                    "jogador", member.getValue()), "/ilha time remover " + member.getValue(), false),
                Components.legacy(" "),
                Components.button(msg().text("equipe.botao-transferir"), msg().text("equipe.dica-transferir",
                    "jogador", member.getValue()), "/ilha transferir " + member.getValue(), false)));
        }
        String helperRole = msg().text("equipe.cargo-ajudante");
        for (Map.Entry<UUID, String> helper : island.helpers().entrySet()) {
            String line = memberLine(helper.getKey(), helper.getValue(), helperRole);
            if (!mine) {
                player.sendMessage(line);
                continue;
            }
            player.spigot().sendMessage(Components.join(Components.legacy(line + "  "),
                Components.button(msg().text("equipe.botao-remover"), msg().text("equipe.dica-remover",
                    "jogador", helper.getValue()), "/ilha remover " + helper.getValue(), false)));
        }
        if (island.memberCount() == 0) {
            player.sendMessage(msg().text("equipe.sem-membros"));
        }
        player.sendMessage("");
        player.sendMessage(ChatCenter.center(msg().text("equipe.resumo",
            "membros", String.valueOf(island.memberCount()),
            "limite", String.valueOf(plugin.settings().memberLimit()),
            "visitas", msg().text(island.locked() ? "equipe.visitas-trancadas" : "equipe.visitas-abertas"))));
        player.sendMessage(ChatCenter.center(msg().text("equipe.gerador", "nivel",
            String.valueOf(island.generatorLevel()), "maximo",
            String.valueOf(plugin.settings().generator().table().maxLevel()))));
        if (mine) {
            List<BaseComponent[]> buttons = new ArrayList<>();
            if (owner) {
                buttons.add(Components.legacy("   "));
                buttons.add(Components.button(msg().text("equipe.botao-time"), msg().text("equipe.dica-time"),
                    "/ilha time add ", false));
            }
            buttons.add(Components.legacy("   "));
            buttons.add(Components.button(msg().text("equipe.botao-convidar"), msg().text("equipe.dica-convidar"),
                "/ilha adicionar ", false));
            buttons.add(Components.legacy("   "));
            buttons.add(Components.button(msg().text(island.locked() ? "equipe.botao-destrancar"
                : "equipe.botao-trancar"), msg().text("equipe.dica-trancar"), "/ilha trancar", true));
            player.spigot().sendMessage(Components.join(buttons.toArray(BaseComponent[][]::new)));
        }
        player.sendMessage(msg().text("ajuda.linha"));
        plugin.effects().sounds().play(player, Sound.CLICK, 0.4f, 1.6f);
    }

    private String memberLine(UUID player, String name, String role) {
        return msg().text("equipe.linha", "status",
            msg().text(Bukkit.getPlayer(player) != null ? "equipe.online" : "equipe.offline"), "nome", name, "cargo",
            role);
    }

    // ---------------------------------------------------------------- transferir

    /** Hands the island to someone in the team (asks for confirmation first); the old owner stays in the team. */
    public void transfer(Player player, String name) {
        Island island = requireOwner(player, "transferir.so-dono");
        if (island == null) {
            return;
        }
        UUID id = player.getUniqueId();
        if (creating.containsKey(id)) {
            msg().chat(player, "casa.criando");
            return;
        }
        if (name.equalsIgnoreCase(player.getName())) {
            msg().chat(player, "transferir.voce-mesmo");
            plugin.effects().error(player);
            return;
        }
        UUID member = find(island.teamByName(name), name, island.team());
        if (member == null) {
            msg().chat(player, "transferir.nao-membro", "jogador", name);
            plugin.effects().error(player);
            return;
        }
        String memberName = island.nameOf(member);
        long now = System.currentTimeMillis();
        TransferRequest request = transferConfirm.get(id);
        if (request == null || now > request.until() || !request.island().equals(island.id())
            || !request.target().equals(member)) {
            transferConfirm.put(id, new TransferRequest(island.id(), member, now + LEAVE_CONFIRM_MILLIS));
            msg().chat(player, "transferir.confirmar", "jogador", memberName);
            player.spigot().sendMessage(Components.join(Components.legacy("   "),
                Components.button(msg().text("transferir.botao-confirmar", "jogador", memberName),
                    msg().text("transferir.dica-confirmar", "jogador", memberName), "/ilha transferir " + memberName,
                    true)));
            return;
        }
        transferConfirm.remove(id);
        String oldName = island.ownerName();
        registry().transfer(island, member);
        plugin.storage().save(island);
        plugin.getLogger().info(oldName + " passou a ilha #" + island.index() + " para " + memberName + ".");

        msg().chat(player, "transferir.feito", "jogador", memberName);
        plugin.effects().success(player);
        Player heir = Bukkit.getPlayer(member);
        if (heir != null) {
            msg().chat(heir, "transferir.recebeu", "dono", oldName);
            plugin.hud().title(heir, msg().text("transferir.titulo"), msg().text("transferir.subtitulo", "dono",
                oldName), 10, 60, 20);
            plugin.effects().memberJoined(heir);
        }
        for (UUID teammate : island.everyone()) {
            Player online = Bukkit.getPlayer(teammate);
            if (online != null && !teammate.equals(id) && !teammate.equals(member)) {
                msg().chat(online, "equipe.novo-dono", "jogador", memberName, "dono", oldName);
                plugin.effects().teamChime(online);
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    /** Tells the player they have no island, with a button to create one. */
    void requireIsland(Player player) {
        msg().chat(player, "geral.sem-ilha");
        player.spigot().sendMessage(Components.join(Components.legacy("   "),
            Components.button(msg().text("geral.botao-criar"), msg().text("geral.dica-criar"), "/ilha criar",
                true)));
        plugin.effects().error(player);
    }

    /**
     * The player's own island (owned or team), or {@code null} after telling them: {@code notTeamKey} (with
     * {@code {dono}}) when they only help somewhere, the "no island" notice when they belong nowhere.
     */
    Island requireMain(Player player, String notTeamKey) {
        UUID id = player.getUniqueId();
        Island main = registry().main(id);
        if (main != null) {
            return main;
        }
        List<Island> helping = registry().helping(id);
        if (helping.isEmpty()) {
            requireIsland(player);
        } else {
            msg().chat(player, notTeamKey, "dono", helping.get(0).ownerName());
            plugin.effects().error(player);
        }
        return null;
    }

    /** The island the player owns, or {@code null} after telling them ({@code notOwnerKey} names the owner). */
    Island requireOwner(Player player, String notOwnerKey) {
        UUID id = player.getUniqueId();
        Island owned = registry().owned(id);
        if (owned != null) {
            return owned;
        }
        Island other = registry().primary(id);
        if (other == null) {
            requireIsland(player);
        } else {
            msg().chat(player, notOwnerKey, "dono", other.ownerName());
            plugin.effects().error(player);
        }
        return null;
    }

    /** A player who no longer belongs to the island, standing on it, goes to the spawn. */
    private void leaveIslandArea(Player player, Island island) {
        plugin.teleports().cancel(player, null);
        Location at = player.getLocation();
        if (plugin.isIslandWorld(at.getWorld())
            && registry().at(plugin.grid(), at.getBlockX(), at.getBlockZ()) == island
            && !island.canBuild(player.getUniqueId())) {
            sendToSpawn(player);
        }
    }

    public void sendToSpawn(Player player) {
        World world = null;
        String name = plugin.settings().spawnWorld();
        if (!name.isEmpty()) {
            world = Bukkit.getWorld(name);
        }
        if (world == null) {
            world = Bukkit.getWorlds().get(0);
        }
        Location spawn = world.getSpawnLocation().add(0.5, 0, 0.5);
        if (!plugin.teleports().teleportNow(player, spawn) && !player.isDead()) {
            plugin.getLogger().warning("Não foi possível levar " + player.getName() + " ao spawn (teleporte "
                + "cancelado por outro plugin).");
        }
    }

    /** Tells everyone of the island (owner, team, helpers) but {@code except}. */
    private void notifyTeam(Island island, UUID except, String key, String... pairs) {
        for (UUID member : island.everyone()) {
            if (member.equals(except)) {
                continue;
            }
            Player online = Bukkit.getPlayer(member);
            if (online != null) {
                msg().chat(online, key, pairs);
                plugin.effects().teamChime(online);
            }
        }
    }

    /** The online player with exactly this name (any case). */
    public static Player onlineExact(String name) {
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getName().equalsIgnoreCase(name)) {
                return online;
            }
        }
        return null;
    }

    public void quit(UUID player) {
        leaveConfirm.remove(player);
        transferConfirm.remove(player);
        joinConfirm.remove(player);
    }

    /** Whether the player should respawn on their new island (it was finished while they were dead). Clears it. */
    public boolean takeArrivalOnRespawn(UUID player) {
        return arriveOnRespawn.remove(player);
    }

    /** Completes every island still being built (the plugin is stopping). */
    public void shutdown() {
        shuttingDown = true;
        for (CreationSequence sequence : List.copyOf(creating.values())) {
            sequence.finishNow();
        }
        creating.clear();
    }
}
