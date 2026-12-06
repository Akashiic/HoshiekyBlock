package com.akashic.hoshiekyblock.island;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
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
import com.akashic.hoshiekyblock.grid.GridPosition;
import com.akashic.hoshiekyblock.grid.IslandGrid;
import com.akashic.hoshiekyblock.grid.SpiralGrid;
import com.akashic.hoshiekyblock.invite.Invite;
import com.akashic.hoshiekyblock.teleport.SafeLocations;
import com.akashic.hoshiekyblock.teleport.TeleportService;
import com.akashic.hoshiekyblock.text.ChatCenter;
import com.akashic.hoshiekyblock.text.Components;

/**
 * What players do with islands: create, go home, invite, accept, refuse, remove, leave, move the home point. Each
 * action checks its rules, changes the registry, saves, and tells everyone involved (chat, title, action bar,
 * effects).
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
        World world = plugin.islandWorld().world();
        IslandGrid grid = plugin.grid();
        ResolvedBlueprint blueprint = plugin.blueprint();

        long index = registry().nextIndex();
        GridPosition cell = SpiralGrid.position(index);
        int cx = grid.centerX(cell);
        int cz = grid.centerZ(cell);
        int y = grid.height();
        Blueprint source = blueprint.source();
        HomePoint home = source.home()
            .map(h -> new HomePoint(cx + h.dx() + 0.5, y + h.dy(), cz + h.dz() + 0.5, source.homeYaw(), 0f))
            .orElse(new HomePoint(cx + 0.5, y + 1, cz + 0.5, source.homeYaw(), 0f));
        Island island = new Island(UUID.randomUUID(), index, id, player.getName(), home, System.currentTimeMillis());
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
        } else if (registry().owned(id) != null) {
            island = registry().owned(id);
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
                plugin.hud().actionBar(player, now.isOwner(id)
                    ? msg().text("casa.chegou-dono")
                    : msg().text("casa.chegou-membro", "dono", now.ownerName()), false);
            }
        });
    }

    /** The island, if the player still belongs to it (they may have been removed while the teleport charged). */
    private Island stillTeam(UUID islandId, UUID player) {
        Island island = registry().byId(islandId);
        return island != null && island.isTeam(player) ? island : null;
    }

    /** Asks which island: one button per island, each running {@code /ilha <sub> <owner>}. */
    void pick(Player player, String headerKey, String sub, List<Island> islands) {
        msg().chat(player, headerKey);
        List<BaseComponent[]> pieces = new ArrayList<>();
        for (Island island : islands) {
            pieces.add(Components.legacy("   "));
            pieces.add(Components.button(
                msg().text(island.isOwner(player.getUniqueId()) ? "escolha.botao-propria" : "escolha.botao",
                    "dono", island.ownerName()),
                msg().text("escolha.dica-" + sub, "dono", island.ownerName()),
                "/ilha " + sub + " " + island.ownerName(), true));
        }
        player.spigot().sendMessage(Components.join(pieces.toArray(BaseComponent[][]::new)));
    }

    /** The island's home, or the nearest safe spot, or an emergency block when the island has been dug away. */
    public Location safeHome(Island island) {
        World world = plugin.islandWorld().world();
        Location safe = SafeLocations.find(world, island, plugin.grid());
        if (safe != null) {
            return safe;
        }
        plugin.getLogger().warning("A ilha #" + island.index() + " de " + island.ownerName()
            + " não tem onde pisar; colocando um bloco de emergência no centro.");
        return SafeLocations.emergencyPlatform(world, island, plugin.grid());
    }

    // ---------------------------------------------------------------- definircasa

    public void setHome(Player player) {
        Island island = requireOwned(player, "casa.definir-so-dono");
        if (island == null) {
            return;
        }
        Location here = player.getLocation();
        if (here.getWorld() != plugin.islandWorld().world()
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

    // ---------------------------------------------------------------- adicionar (convite)

    public void invite(Player player, String targetName) {
        Island island = requireOwned(player, "convite.so-dono");
        if (island == null) {
            return;
        }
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
        // Having an island of their own, or being in other islands, is fine: friends can play together anywhere.
        if (island.isTeam(target.getUniqueId())) {
            msg().chat(player, "convite.ja-membro", "jogador", target.getName());
            plugin.effects().error(player);
            return;
        }
        Invite pending = plugin.invites().get(target.getUniqueId());
        if (pending != null && pending.islandId().equals(island.id())) {
            msg().chat(player, "convite.ja-convidado", "jogador", target.getName());
            return;
        }
        int limit = plugin.settings().memberLimit();
        if (island.members().size() + plugin.invites().pendingFor(island.id()) >= limit) {
            msg().chat(player, "convite.equipe-cheia", "limite", String.valueOf(limit));
            plugin.effects().error(player);
            return;
        }

        int seconds = plugin.settings().inviteSeconds();
        Invite invite = new Invite(island.id(), player.getUniqueId(), player.getName(), target.getUniqueId(),
            target.getName(), System.currentTimeMillis() + seconds * 1000L);
        plugin.invites().put(invite, this::expired);

        msg().chat(player, "convite.enviado", "jogador", target.getName(), "segundos", String.valueOf(seconds));
        plugin.effects().success(player);

        for (String line : msg().lines("convite.recebido", "dono", player.getName(), "segundos",
            String.valueOf(seconds))) {
            target.sendMessage(line);
        }
        target.spigot().sendMessage(Components.join(
            Components.legacy("   "),
            Components.button(msg().text("convite.botao-aceitar"), msg().text("convite.dica-aceitar", "dono",
                player.getName()), "/ilha aceitar", true),
            Components.legacy("   "),
            Components.button(msg().text("convite.botao-recusar"), msg().text("convite.dica-recusar"),
                "/ilha recusar", true)));
        plugin.hud().title(target, msg().text("convite.titulo"), msg().text("convite.subtitulo", "dono",
            player.getName()), 10, 50, 15);
        plugin.effects().inviteReceived(target);
    }

    private void expired(Invite invite) {
        Player inviter = Bukkit.getPlayer(invite.inviter());
        if (inviter != null) {
            msg().chat(inviter, "convite.expirou-dono", "jogador", invite.targetName());
        }
        Player target = Bukkit.getPlayer(invite.target());
        if (target != null) {
            msg().chat(target, "convite.expirou", "dono", invite.inviterName());
        }
    }

    public void accept(Player player) {
        UUID id = player.getUniqueId();
        Invite invite = plugin.invites().get(id);
        Island island = invite == null ? null : registry().byId(invite.islandId());
        if (island == null) {
            plugin.invites().remove(id);
            msg().chat(player, "convite.nenhum");
            plugin.effects().error(player);
            return;
        }
        plugin.invites().remove(id);
        if (island.isTeam(id)) {
            msg().chat(player, "convite.ja-faz-parte", "dono", island.ownerName());
            plugin.effects().error(player);
            return;
        }
        if (island.members().size() >= plugin.settings().memberLimit()) {
            msg().chat(player, "convite.equipe-cheia-aceitar", "dono", island.ownerName());
            plugin.effects().error(player);
            return;
        }
        registry().addMember(island, id, player.getName());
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

    public void deny(Player player) {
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

    public void remove(Player player, String name) {
        Island island = requireOwned(player, "remover.so-dono");
        if (island == null) {
            return;
        }
        if (name.equalsIgnoreCase(player.getName())) {
            msg().chat(player, "remover.voce-mesmo");
            plugin.effects().error(player);
            return;
        }
        UUID member = island.memberByName(name);
        if (member == null) {
            Player online = onlineExact(name);
            if (online != null && island.members().containsKey(online.getUniqueId())) {
                member = online.getUniqueId();
            }
        }
        if (member == null) {
            msg().chat(player, "remover.nao-membro", "jogador", name);
            plugin.effects().error(player);
            return;
        }
        String memberName = island.nameOf(member);
        registry().removeMember(island, member);
        plugin.storage().save(island);

        msg().chat(player, "remover.removido", "jogador", memberName);
        plugin.effects().success(player);
        Player removed = Bukkit.getPlayer(member);
        if (removed != null) {
            msg().chat(removed, "remover.voce-foi-removido", "dono", island.ownerName());
            plugin.hud().title(removed, msg().text("remover.titulo"), msg().text("remover.subtitulo", "dono",
                island.ownerName()), 10, 50, 15);
            plugin.effects().farewell(removed);
            leaveIslandArea(removed, island);
        }
        notifyTeam(island, player.getUniqueId(), "equipe.removido", "jogador", memberName);
    }

    // ---------------------------------------------------------------- sair

    /** Leaves an island the player is a member of: {@code ownerName} picks it, needed only with several. */
    public void leave(Player player, String ownerName) {
        UUID id = player.getUniqueId();
        Island owned = registry().owned(id);
        List<Island> memberships = registry().memberships(id);
        Island island;
        if (ownerName != null) {
            island = IslandRegistry.byOwnerName(memberships, ownerName);
            if (island == null) {
                boolean own = owned != null && owned.ownerName().equalsIgnoreCase(ownerName);
                msg().chat(player, own ? "sair.dono" : "sair.nao-membro", "dono", ownerName);
                plugin.effects().error(player);
                return;
            }
        } else if (memberships.size() == 1) {
            island = memberships.get(0);
        } else if (memberships.isEmpty()) {
            if (owned == null) {
                requireIsland(player);
            } else {
                msg().chat(player, "sair.dono");
                plugin.effects().error(player);
            }
            return;
        } else {
            pick(player, "sair.escolher", "sair", memberships);
            return;
        }
        long now = System.currentTimeMillis();
        LeaveRequest request = leaveConfirm.get(id);
        if (request == null || now > request.until() || !request.island().equals(island.id())) {
            leaveConfirm.put(id, new LeaveRequest(island.id(), now + LEAVE_CONFIRM_MILLIS));
            msg().chat(player, "sair.confirmar", "dono", island.ownerName());
            player.spigot().sendMessage(Components.join(Components.legacy("   "),
                Components.button(msg().text("sair.botao-confirmar"), msg().text("sair.dica-confirmar"),
                    "/ilha sair " + island.ownerName(), true)));
            return;
        }
        leaveConfirm.remove(id);
        registry().removeMember(island, id);
        plugin.storage().save(island);
        msg().chat(player, "sair.saiu", "dono", island.ownerName());
        plugin.effects().farewell(player);
        leaveIslandArea(player, island);
        notifyTeam(island, id, "equipe.saiu", "jogador", player.getName());
    }

    // ---------------------------------------------------------------- equipe

    /** Shows an island's team: who is online, who owns it, whether visits are open. */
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
        } else if (registry().owned(id) != null) {
            island = registry().owned(id);
        } else if (islands.size() == 1) {
            island = islands.get(0);
        } else {
            pick(player, "equipe.escolher", "equipe", islands);
            return;
        }
        boolean owner = island.isOwner(id);
        player.sendMessage(msg().text("ajuda.linha"));
        player.sendMessage(ChatCenter.center(msg().text("equipe.titulo", "dono", island.ownerName())));
        player.sendMessage("");
        player.sendMessage(memberLine(island.owner(), island.ownerName(), msg().text("equipe.cargo-dono")));
        String memberRole = msg().text("equipe.cargo-membro");
        for (Map.Entry<UUID, String> member : island.members().entrySet()) {
            String line = memberLine(member.getKey(), member.getValue(), memberRole);
            if (!owner) {
                player.sendMessage(line);
                continue;
            }
            // The owner manages the team from here: the buttons type the command, Enter confirms.
            player.spigot().sendMessage(Components.join(Components.legacy(line + "  "),
                Components.button(msg().text("equipe.botao-remover"), msg().text("equipe.dica-remover", "jogador",
                    member.getValue()), "/ilha remover " + member.getValue(), false),
                Components.legacy(" "),
                Components.button(msg().text("equipe.botao-transferir"), msg().text("equipe.dica-transferir",
                    "jogador", member.getValue()), "/ilha transferir " + member.getValue(), false)));
        }
        if (island.members().isEmpty()) {
            player.sendMessage(msg().text("equipe.sem-membros"));
        }
        player.sendMessage("");
        player.sendMessage(ChatCenter.center(msg().text("equipe.resumo",
            "membros", String.valueOf(island.members().size()),
            "limite", String.valueOf(plugin.settings().memberLimit()),
            "visitas", msg().text(island.locked() ? "equipe.visitas-trancadas" : "equipe.visitas-abertas"))));
        player.sendMessage(ChatCenter.center(msg().text("equipe.gerador", "nivel",
            String.valueOf(island.generatorLevel()), "maximo",
            String.valueOf(plugin.settings().generator().table().maxLevel()))));
        if (owner) {
            player.spigot().sendMessage(Components.join(Components.legacy("   "),
                Components.button(msg().text("equipe.botao-convidar"), msg().text("equipe.dica-convidar"),
                    "/ilha adicionar ", false),
                Components.legacy("   "),
                Components.button(msg().text(island.locked() ? "equipe.botao-destrancar" : "equipe.botao-trancar"),
                    msg().text("equipe.dica-trancar"), "/ilha trancar", true)));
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

    /** Hands the island to a member (asks for confirmation first); the old owner stays on as a member. */
    public void transfer(Player player, String name) {
        Island island = requireOwned(player, "transferir.so-dono");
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
        UUID member = island.memberByName(name);
        if (member == null) {
            Player online = onlineExact(name);
            if (online != null && island.members().containsKey(online.getUniqueId())) {
                member = online.getUniqueId();
            }
        }
        if (member == null) {
            msg().chat(player, "transferir.nao-membro", "jogador", name);
            plugin.effects().error(player);
            return;
        }
        String memberName = island.nameOf(member);
        if (registry().owned(member) != null) {
            msg().chat(player, "transferir.ja-tem-ilha", "jogador", memberName);
            plugin.effects().error(player);
            return;
        }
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
        for (UUID teammate : teamOf(island)) {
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
     * The island the player owns, or {@code null} after telling them: {@code notOwnerKey} (with {@code {dono}}) when
     * they are only a member somewhere, the "no island" notice when they belong nowhere.
     */
    Island requireOwned(Player player, String notOwnerKey) {
        UUID id = player.getUniqueId();
        Island owned = registry().owned(id);
        if (owned != null) {
            return owned;
        }
        List<Island> memberships = registry().memberships(id);
        if (memberships.isEmpty()) {
            requireIsland(player);
        } else {
            msg().chat(player, notOwnerKey, "dono", memberships.get(0).ownerName());
            plugin.effects().error(player);
        }
        return null;
    }

    /** A player who no longer belongs to the island, standing on it, goes to the spawn. */
    private void leaveIslandArea(Player player, Island island) {
        plugin.teleports().cancel(player, null);
        Location at = player.getLocation();
        if (plugin.isIslandWorld(at.getWorld())
            && registry().at(plugin.grid(), at.getBlockX(), at.getBlockZ()) == island) {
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

    private void notifyTeam(Island island, UUID except, String key, String... pairs) {
        for (UUID member : teamOf(island)) {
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

    private static List<UUID> teamOf(Island island) {
        ArrayList<UUID> team = new ArrayList<>(island.teamSize());
        team.add(island.owner());
        team.addAll(island.members().keySet());
        return team;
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
