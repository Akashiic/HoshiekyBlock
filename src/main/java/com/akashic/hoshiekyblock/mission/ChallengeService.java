package com.akashic.hoshiekyblock.mission;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.config.Messages;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.text.ChatCenter;
import com.akashic.hoshiekyblock.text.Components;
import com.akashic.hoshiekyblock.text.Text;

import net.md_5.bungee.api.chat.BaseComponent;

/**
 * {@code /ilha desafios}: challenges the island can do again and again ({@code desafios.yml}). Like the missions they
 * belong to the island: when one player of the team does a challenge, it waits for its next reset for the whole team.
 */
public final class ChallengeService {

    /** What a challenge looks like to an island right now. */
    enum State { LOCKED, SPENT, WAITING, READY, MISSING }

    private final HoshiekyBlockPlugin plugin;

    public ChallengeService(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    private Messages msg() {
        return plugin.messages();
    }

    private ChallengeBook book() {
        return plugin.challengeBook();
    }

    private MissionService missions() {
        return plugin.missions();
    }

    State state(Island island, ChallengeBook.Challenge challenge, PlayerInventory inventory, long now) {
        if (!plugin.missionBook().stageNumberDone(challenge.stage(), island.missionsDone())) {
            return State.LOCKED;
        }
        Island.ChallengeRecord record = island.challenges().get(challenge.id());
        if (record != null && challenge.limit() > 0 && record.times() >= challenge.limit()) {
            return State.SPENT;
        }
        if (record != null && book().availableAt(challenge, record.last()) > now) {
            return State.WAITING;
        }
        return missing(inventory, challenge).isEmpty() ? State.READY : State.MISSING;
    }

    /** Challenges the island could do now with the player's items. */
    public int readyCount(Player player, Island island) {
        long now = System.currentTimeMillis();
        int ready = 0;
        for (ChallengeBook.Challenge challenge : book().challenges()) {
            if (state(island, challenge, player.getInventory(), now) == State.READY) {
                ready++;
            }
        }
        return ready;
    }

    /** The ids a player may type after {@code /ilha desafios}: the ones open to their island and not waiting. */
    public List<String> available(Player player) {
        List<String> out = new ArrayList<>();
        Island island = missions().islandFor(player);
        long now = System.currentTimeMillis();
        for (ChallengeBook.Challenge challenge : book().challenges()) {
            State state = island == null ? State.MISSING : state(island, challenge, player.getInventory(), now);
            if (state == State.READY || state == State.MISSING) {
                out.add(challenge.id());
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- the panel

    public void show(Player player) {
        Island island = missions().islandFor(player);
        if (island == null) {
            msg().chat(player, "geral.sem-ilha");
            plugin.effects().error(player);
            return;
        }
        ChallengeBook book = book();
        if (book.challenges().isEmpty()) {
            msg().chat(player, "desafios.nenhum");
            return;
        }
        long now = System.currentTimeMillis();
        int total = 0;
        for (Island.ChallengeRecord record : island.challenges().values()) {
            total += record.times();
        }
        player.sendMessage(msg().text("ajuda.linha"));
        MissionService.centered(player, msg().text("desafios.titulo"));
        MissionService.centered(player, msg().text("desafios.subtitulo", "dono", island.ownerName(), "feitos",
            String.valueOf(total)));
        player.sendMessage("");
        for (ChallengeBook.Challenge challenge : book.challenges()) {
            player.spigot().sendMessage(row(player, island, challenge, now));
        }
        player.sendMessage("");
        MissionService.centered(player, msg().text("desafios.rodape", "hora", hour(book.resetAt())));
        String missionsButton = msg().text("desafios.botao-missoes");
        player.spigot().sendMessage(Components.join(
            Components.legacy(" ".repeat(ChatCenter.centerPadding(missionsButton))),
            Components.button(missionsButton, msg().text("desafios.dica-missoes"), "/ilha missoes", true)));
        player.sendMessage(msg().text("ajuda.linha"));
        plugin.effects().sounds().play(player, Sound.CLICK, 0.4f, 1.6f);
    }

    /** A row: a mark and the name on the left, the state lined up on the right; the tooltip has the details. */
    private BaseComponent[] row(Player player, Island island, ChallengeBook.Challenge challenge, long now) {
        PlayerInventory inventory = player.getInventory();
        State state = state(island, challenge, inventory, now);
        Island.ChallengeRecord record = island.challenges().get(challenge.id());
        long back = record == null ? 0 : book().availableAt(challenge, record.last());
        String left;
        String right;
        switch (state) {
            case LOCKED -> {
                left = msg().text("desafios.linha-trancada", "nome", challenge.name());
                right = msg().text("desafios.estado-trancado", "etapa", String.valueOf(challenge.stage()));
            }
            case SPENT -> {
                left = msg().text("desafios.linha-esgotada", "nome", challenge.name());
                right = msg().text("desafios.estado-esgotado");
            }
            case WAITING -> {
                left = msg().text("desafios.linha-espera", "nome", challenge.name());
                right = msg().text("desafios.estado-espera", "tempo", duration(back - now));
            }
            case READY -> {
                left = msg().text("desafios.linha-pronta", "nome", challenge.name());
                right = msg().text("desafios.estado-pronto");
            }
            default -> {
                left = msg().text("desafios.linha", "nome", challenge.name());
                right = progress(inventory, challenge);
            }
        }
        int leftEnd = MissionService.ROW_LEFT + ChatCenter.width(left);
        String line = ChatCenter.padTo(0, MissionService.ROW_LEFT) + left + Text.SECTION + "r"
            + ChatCenter.padTo(leftEnd, MissionService.ROW_RIGHT - ChatCenter.width(right)) + right;

        StringBuilder hover = new StringBuilder(msg().text("desafios.dica-titulo", "nome", challenge.name(),
            "recarga", resetName(challenge)));
        if (!challenge.description().isEmpty()) {
            hover.append('\n').append(msg().text("desafios.dica-descricao", "descricao", challenge.description()));
        }
        hover.append('\n').append('\n').append(msg().text("desafios.dica-entregar"));
        for (MissionBook.Amount amount : challenge.deliver()) {
            int have = MissionService.count(inventory, amount.item());
            hover.append('\n').append(msg().text(have >= amount.amount() ? "missoes.item-ok" : "missoes.item-falta",
                "quantidade", String.valueOf(amount.amount()), "item", missions().itemName(amount.item()), "tem",
                String.valueOf(Math.min(have, amount.amount()))));
        }
        String reward = missions().rewardText(challenge.reward());
        if (!reward.isEmpty()) {
            hover.append('\n').append('\n').append(msg().text("missoes.dica-recompensa")).append('\n').append(reward);
        }
        hover.append('\n').append('\n');
        int times = record == null ? 0 : record.times();
        hover.append(challenge.limit() > 0
            ? msg().text("desafios.dica-vezes-limite", "vezes", String.valueOf(times), "limite",
                String.valueOf(challenge.limit()))
            : msg().text("desafios.dica-vezes", "vezes", String.valueOf(times)));
        hover.append('\n').append(switch (state) {
            case LOCKED -> msg().text("desafios.dica-trancado", "etapa", String.valueOf(challenge.stage()));
            case SPENT -> msg().text("desafios.dica-esgotado");
            case WAITING -> msg().text("desafios.dica-espera", "tempo", duration(back - now));
            case READY -> msg().text("desafios.dica-clique");
            default -> msg().text("desafios.dica-faltando");
        });
        String command = state == State.READY || state == State.MISSING ? "/ilha desafios " + challenge.id()
            : "/ilha desafios";
        return Components.button(line, hover.toString(), command, true);
    }

    private String progress(PlayerInventory inventory, ChallengeBook.Challenge challenge) {
        if (challenge.deliver().size() == 1) {
            MissionBook.Amount only = challenge.deliver().get(0);
            return msg().text("missoes.progresso", "tem", String.valueOf(Math.min(MissionService.count(inventory,
                only.item()), only.amount())), "precisa", String.valueOf(only.amount()));
        }
        int ok = 0;
        for (MissionBook.Amount amount : challenge.deliver()) {
            if (MissionService.count(inventory, amount.item()) >= amount.amount()) {
                ok++;
            }
        }
        return msg().text("missoes.progresso-itens", "tem", String.valueOf(ok), "precisa",
            String.valueOf(challenge.deliver().size()));
    }

    private String resetName(ChallengeBook.Challenge challenge) {
        return switch (challenge.reset()) {
            case DAILY -> msg().text("desafios.recarga-diaria");
            case WEEKLY -> msg().text("desafios.recarga-semanal");
            case HOURS -> msg().text("desafios.recarga-horas", "horas", String.valueOf(challenge.hours()));
        };
    }

    /** {@code 00h}, {@code 06h30}: the reset hour. */
    static String hour(LocalTime time) {
        return String.format("%02dh", time.getHour()) + (time.getMinute() == 0 ? ""
            : String.format("%02d", time.getMinute()));
    }

    /** {@code 2d 5h}, {@code 5h 12min}, {@code 12min}: rounded up to the minute. */
    public String duration(long millis) {
        long minutes = Math.max(1, (millis + 59_999) / 60_000);
        long days = minutes / 1440;
        long hours = minutes % 1440 / 60;
        long mins = minutes % 60;
        if (days > 0) {
            return msg().text("desafios.tempo-dias", "dias", String.valueOf(days), "horas", String.valueOf(hours));
        }
        if (hours > 0) {
            return msg().text("desafios.tempo-horas", "horas", String.valueOf(hours), "minutos",
                String.valueOf(mins));
        }
        return msg().text("desafios.tempo-minutos", "minutos", String.valueOf(mins));
    }

    // ---------------------------------------------------------------- doing one

    public void complete(Player player, String id) {
        Island island = missions().islandFor(player);
        if (island == null) {
            msg().chat(player, "geral.sem-ilha");
            plugin.effects().error(player);
            return;
        }
        ChallengeBook.Challenge challenge = book().challenge(id);
        if (challenge == null) {
            msg().chat(player, "desafios.nao-existe", "desafio", id);
            plugin.effects().error(player);
            return;
        }
        long now = System.currentTimeMillis();
        PlayerInventory inventory = player.getInventory();
        State state = state(island, challenge, inventory, now);
        switch (state) {
            case LOCKED -> {
                msg().chat(player, "desafios.trancado", "nome", challenge.name(), "etapa",
                    String.valueOf(challenge.stage()));
                plugin.effects().error(player);
                return;
            }
            case SPENT -> {
                msg().chat(player, "desafios.esgotado", "nome", challenge.name());
                plugin.effects().error(player);
                return;
            }
            case WAITING -> {
                Island.ChallengeRecord record = island.challenges().get(challenge.id());
                msg().chat(player, "desafios.espera", "nome", challenge.name(), "tempo",
                    duration(book().availableAt(challenge, record.last()) - now));
                plugin.effects().error(player);
                return;
            }
            case MISSING -> {
                msg().chat(player, "missoes.faltam", "nome", challenge.name());
                for (MissionBook.Amount amount : missing(inventory, challenge)) {
                    player.sendMessage(msg().text("missoes.falta-item", "quantidade", String.valueOf(amount.amount()
                        - MissionService.count(inventory, amount.item())), "item",
                        missions().itemName(amount.item())));
                }
                plugin.effects().error(player);
                return;
            }
            default -> {
                // READY: carry on.
            }
        }
        for (MissionBook.Amount amount : challenge.deliver()) {
            MissionService.take(inventory, amount.item(), amount.amount());
        }
        island.recordChallenge(challenge.id(), now);
        plugin.storage().save(island);
        missions().give(player, island, challenge.reward());
        Island.ChallengeRecord record = island.challenges().get(challenge.id());
        plugin.getLogger().info(player.getName() + " fez o desafio '" + challenge.id() + "' da ilha #"
            + island.index() + " (" + record.times() + "ª vez).");

        msg().chat(player, "desafios.feito", "nome", challenge.name(), "vezes", String.valueOf(record.times()));
        plugin.hud().actionBar(player, msg().text("desafios.feito-barra", "nome", challenge.name()), false);
        String reward = missions().rewardText(challenge.reward());
        if (!reward.isEmpty()) {
            for (String line : reward.split("\n")) {
                player.sendMessage(msg().text("missoes.recompensa-linha", "recompensa", line));
            }
        }
        if (challenge.limit() > 0 && record.times() >= challenge.limit()) {
            msg().chat(player, "desafios.ultimo");
        } else {
            msg().chat(player, "desafios.volta", "tempo", duration(book().availableAt(challenge, now) - now));
        }
        plugin.effects().missionDone(player);
        for (UUID teammate : island.teamWithOwner()) {
            Player online = Bukkit.getPlayer(teammate);
            if (online != null && !online.equals(player)) {
                msg().chat(online, "desafios.equipe-fez", "jogador", player.getName(), "nome", challenge.name());
                plugin.effects().teamChime(online);
            }
        }
        player.spigot().sendMessage(Components.join(Components.legacy("   "),
            Components.button(msg().text("desafios.botao-ver"), msg().text("desafios.dica-ver"), "/ilha desafios",
                true)));
    }

    private static List<MissionBook.Amount> missing(PlayerInventory inventory, ChallengeBook.Challenge challenge) {
        List<MissionBook.Amount> out = new ArrayList<>();
        for (MissionBook.Amount amount : challenge.deliver()) {
            if (MissionService.count(inventory, amount.item()) < amount.amount()) {
                out.add(amount);
            }
        }
        return out;
    }
}
