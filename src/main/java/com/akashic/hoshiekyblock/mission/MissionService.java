package com.akashic.hoshiekyblock.mission;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.config.Messages;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.text.ChatCenter;
import com.akashic.hoshiekyblock.text.Components;

import net.md_5.bungee.api.chat.BaseComponent;

/**
 * {@code /ilha missoes}: the island's stages and missions. A mission takes the items it asks for from the player's
 * inventory and gives its reward; the missions belong to the island, so the whole team progresses together. Finishing
 * a stage raises the generator and opens the crafts locked behind it.
 */
public final class MissionService {

    /** Squares in the progress bar of the panel. */
    static final int BAR_SQUARES = 20;

    /** Crafts named one by one when a stage opens them. */
    static final int LISTED_CRAFTS = 5;

    private final HoshiekyBlockPlugin plugin;

    public MissionService(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    private Messages msg() {
        return plugin.messages();
    }

    private MissionBook book() {
        return plugin.missionBook();
    }

    /** The island whose missions the player works on: the one they stand on if it is theirs, else their main one. */
    public Island islandFor(Player player) {
        UUID id = player.getUniqueId();
        Location at = player.getLocation();
        if (at.getWorld() == plugin.islandWorld().world()) {
            Island here = plugin.registry().at(plugin.grid(), at.getBlockX(), at.getBlockZ());
            if (here != null && here.isTeam(id)) {
                return here;
            }
        }
        return plugin.registry().primary(id);
    }

    // ---------------------------------------------------------------- the panel

    public void show(Player player) {
        Island island = islandFor(player);
        if (island == null) {
            msg().chat(player, "geral.sem-ilha");
            plugin.effects().error(player);
            return;
        }
        MissionBook book = book();
        if (book.stages().isEmpty()) {
            msg().chat(player, "missoes.nenhuma");
            return;
        }
        int current = book.currentIndex(island.missionsDone());
        int total = 0;
        int done = 0;
        for (MissionBook.Stage stage : book.stages()) {
            for (MissionBook.Mission mission : stage.missions()) {
                total++;
                if (island.missionsDone().contains(mission.id())) {
                    done++;
                }
            }
        }
        player.sendMessage(msg().text("ajuda.linha"));
        player.sendMessage(ChatCenter.center(msg().text("missoes.titulo", "dono", island.ownerName())));
        player.sendMessage(ChatCenter.center(bar(done, total)));
        player.sendMessage("");
        if (current >= book.stages().size()) {
            for (String line : msg().lines("missoes.todas-feitas")) {
                player.sendMessage(ChatCenter.center(line));
            }
        } else {
            MissionBook.Stage stage = book.stages().get(current);
            player.sendMessage(ChatCenter.center(msg().text("missoes.etapa", "numero", String.valueOf(current + 1),
                "total", String.valueOf(book.stages().size()), "nome", stage.name())));
            if (!stage.description().isEmpty()) {
                player.sendMessage(ChatCenter.center(msg().text("missoes.etapa-descricao", "descricao",
                    stage.description())));
            }
            player.sendMessage("");
            for (MissionBook.Mission mission : stage.missions()) {
                player.spigot().sendMessage(missionLine(player, island, mission));
            }
            player.sendMessage("");
            if (stage.generatorLevel() > island.generatorLevel()) {
                player.sendMessage(ChatCenter.center(msg().text("missoes.premio-etapa", "nivel",
                    String.valueOf(stage.generatorLevel()))));
            }
        }
        player.sendMessage(ChatCenter.center(msg().text("missoes.rodape")));
        player.sendMessage(msg().text("ajuda.linha"));
        plugin.effects().sounds().play(player, Sound.CLICK, 0.4f, 1.6f);
    }

    private String bar(int done, int total) {
        int full = total == 0 ? BAR_SQUARES : Math.round(BAR_SQUARES * done / (float) total);
        return msg().text("missoes.barra", "cheia", "■".repeat(full), "vazia", "■".repeat(BAR_SQUARES - full),
            "feitas", String.valueOf(done), "total", String.valueOf(total));
    }

    private BaseComponent[] missionLine(Player player, Island island, MissionBook.Mission mission) {
        if (island.missionsDone().contains(mission.id())) {
            return Components.button(msg().text("missoes.linha-feita", "nome", mission.name()),
                msg().text("missoes.dica-feita", "descricao", mission.description()), "/ilha missoes", true);
        }
        boolean ready = missing(player.getInventory(), mission).isEmpty();
        StringBuilder hover = new StringBuilder(msg().text("missoes.dica-titulo", "nome", mission.name()));
        if (!mission.description().isEmpty()) {
            hover.append('\n').append(msg().text("missoes.dica-descricao", "descricao", mission.description()));
        }
        hover.append('\n').append('\n').append(msg().text(mission.keep() ? "missoes.dica-ter" : "missoes.dica-entregar"));
        for (MissionBook.Amount amount : mission.deliver()) {
            int have = count(player.getInventory(), amount.item());
            hover.append('\n').append(msg().text(have >= amount.amount() ? "missoes.item-ok" : "missoes.item-falta",
                "quantidade", String.valueOf(amount.amount()), "item", itemName(amount.item()), "tem",
                String.valueOf(Math.min(have, amount.amount()))));
        }
        String reward = rewardText(mission.reward());
        if (!reward.isEmpty()) {
            hover.append('\n').append('\n').append(msg().text("missoes.dica-recompensa")).append('\n').append(reward);
        }
        hover.append('\n').append('\n').append(msg().text(ready ? "missoes.dica-clique" : "missoes.dica-faltando"));
        return Components.button(msg().text(ready ? "missoes.linha-pronta" : "missoes.linha", "nome", mission.name(),
            "descricao", mission.description()), hover.toString(), "/ilha missoes " + mission.id(), true);
    }

    private String rewardText(MissionBook.Reward reward) {
        List<String> parts = new ArrayList<>();
        for (MissionBook.Amount amount : reward.items()) {
            parts.add(msg().text("missoes.recompensa-item", "quantidade", String.valueOf(amount.amount()), "item",
                itemName(amount.item())));
        }
        if (reward.xp() > 0) {
            parts.add(msg().text("missoes.recompensa-xp", "xp", String.valueOf(reward.xp())));
        }
        return String.join("\n", parts);
    }

    /** The item's name from {@code missoes.itens}, or its Bukkit name in lower case. */
    public String itemName(ItemKey item) {
        String key = "missoes.itens." + item.key();
        if (msg().has(key)) {
            return msg().text(key);
        }
        String plain = "missoes.itens." + item.material().name();
        if (item.data() > 0 && msg().has(plain)) {
            return msg().text(plain);
        }
        return item.material().name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    // ---------------------------------------------------------------- completing

    public void complete(Player player, String id) {
        Island island = islandFor(player);
        if (island == null) {
            msg().chat(player, "geral.sem-ilha");
            plugin.effects().error(player);
            return;
        }
        MissionBook book = book();
        MissionBook.Mission mission = book.mission(id);
        if (mission == null) {
            msg().chat(player, "missoes.nao-existe", "missao", id);
            plugin.effects().error(player);
            return;
        }
        if (island.missionsDone().contains(mission.id())) {
            msg().chat(player, "missoes.ja-feita", "nome", mission.name());
            return;
        }
        int stageIndex = book.stageIndexOf(mission.id());
        int current = book.currentIndex(island.missionsDone());
        if (stageIndex > current) {
            msg().chat(player, "missoes.bloqueada", "nome", mission.name(), "etapa",
                book.stages().get(current).name());
            plugin.effects().error(player);
            return;
        }
        PlayerInventory inventory = player.getInventory();
        List<String> lacking = new ArrayList<>();
        for (MissionBook.Amount amount : missing(inventory, mission)) {
            lacking.add(msg().text("missoes.falta-item", "quantidade", String.valueOf(amount.amount()
                - count(inventory, amount.item())), "item", itemName(amount.item())));
        }
        if (!lacking.isEmpty()) {
            msg().chat(player, "missoes.faltam", "itens", String.join(msg().text("missoes.separador"), lacking));
            plugin.effects().error(player);
            return;
        }
        if (!mission.keep()) {
            for (MissionBook.Amount amount : mission.deliver()) {
                take(inventory, amount.item(), amount.amount());
            }
        }
        island.completeMission(mission.id());
        plugin.storage().save(island);
        give(player, island, mission.reward());
        plugin.getLogger().info(player.getName() + " completou a missão '" + mission.id() + "' da ilha #"
            + island.index() + ".");

        msg().chat(player, "missoes.completa", "nome", mission.name());
        String reward = rewardText(mission.reward());
        if (!reward.isEmpty()) {
            for (String line : reward.split("\n")) {
                player.sendMessage(msg().text("missoes.recompensa-linha", "recompensa", line));
            }
        }
        plugin.effects().missionDone(player);
        for (UUID teammate : team(island)) {
            Player online = Bukkit.getPlayer(teammate);
            if (online != null && !online.equals(player)) {
                msg().chat(online, "missoes.equipe-completou", "jogador", player.getName(), "nome", mission.name());
                plugin.effects().teamChime(online);
            }
        }
        if (book.stageDone(stageIndex, island.missionsDone()) && stageIndex == current) {
            stageFinished(island, book, stageIndex);
        } else {
            player.spigot().sendMessage(Components.join(Components.legacy("   "),
                Components.button(msg().text("missoes.botao-ver"), msg().text("missoes.dica-ver"), "/ilha missoes",
                    true)));
        }
    }

    private void stageFinished(Island island, MissionBook book, int index) {
        MissionBook.Stage stage = book.stages().get(index);
        boolean raised = stage.generatorLevel() > island.generatorLevel();
        if (raised) {
            island.setGeneratorLevel(stage.generatorLevel());
            plugin.storage().save(island);
        }
        MissionBook.Stage next = index + 1 < book.stages().size() ? book.stages().get(index + 1) : null;
        for (UUID teammate : team(island)) {
            Player online = Bukkit.getPlayer(teammate);
            if (online == null) {
                continue;
            }
            plugin.hud().title(online, msg().text("missoes.titulo-etapa"), msg().text("missoes.subtitulo-etapa",
                "nome", stage.name()), 10, 70, 20);
            msg().chat(online, "missoes.etapa-concluida", "nome", stage.name());
            if (raised) {
                msg().chat(online, "missoes.gerador-subiu", "nivel", String.valueOf(stage.generatorLevel()));
            }
            if (next != null) {
                msg().chat(online, "missoes.proxima-etapa", "nome", next.name());
            } else {
                msg().chat(online, "missoes.ultima-etapa");
            }
            List<MissionBook.CraftLock> opened = book.locksOf(stage.number());
            if (!opened.isEmpty()) {
                msg().chat(online, "missoes.crafts-liberados", "itens", craftList(opened));
            }
            online.spigot().sendMessage(Components.join(Components.legacy("   "),
                Components.button(msg().text("missoes.botao-ver"), msg().text("missoes.dica-ver"), "/ilha missoes",
                    true)));
            plugin.effects().memberJoined(online);
        }
    }

    /** The names of the opened crafts; past {@link #LISTED_CRAFTS}, the rest is counted ("e mais 12"). */
    private String craftList(List<MissionBook.CraftLock> opened) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < opened.size() && i < LISTED_CRAFTS; i++) {
            names.add(itemName(opened.get(i).item()));
        }
        String list = String.join(msg().text("missoes.separador"), names);
        int rest = opened.size() - names.size();
        return rest > 0 ? list + msg().text("missoes.crafts-e-mais", "quantidade", String.valueOf(rest)) : list;
    }

    private void give(Player player, Island island, MissionBook.Reward reward) {
        for (MissionBook.Amount amount : reward.items()) {
            int left = amount.amount();
            int max = Math.max(1, amount.item().material().getMaxStackSize());
            while (left > 0) {
                ItemStack stack = amount.item().stack(Math.min(left, max));
                left -= stack.getAmount();
                for (ItemStack overflow : player.getInventory().addItem(stack).values()) {
                    player.getWorld().dropItem(player.getLocation(), overflow);
                }
            }
        }
        if (reward.xp() > 0) {
            player.giveExp(reward.xp());
        }
        for (String command : reward.commands()) {
            String line = command.replace("{jogador}", player.getName()).replace("{dono}", island.ownerName());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), line.startsWith("/") ? line.substring(1) : line);
        }
    }

    // ---------------------------------------------------------------- inventory

    private static List<MissionBook.Amount> missing(PlayerInventory inventory, MissionBook.Mission mission) {
        List<MissionBook.Amount> out = new ArrayList<>();
        for (MissionBook.Amount amount : mission.deliver()) {
            if (count(inventory, amount.item()) < amount.amount()) {
                out.add(amount);
            }
        }
        return out;
    }

    private static int count(PlayerInventory inventory, ItemKey item) {
        int total = 0;
        for (ItemStack stack : inventory.getContents()) {
            if (item.matches(stack)) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    private static void take(PlayerInventory inventory, ItemKey item, int amount) {
        ItemStack[] contents = inventory.getContents();
        int left = amount;
        for (int slot = 0; slot < contents.length && left > 0; slot++) {
            ItemStack stack = contents[slot];
            if (!item.matches(stack)) {
                continue;
            }
            int used = Math.min(left, stack.getAmount());
            left -= used;
            if (used == stack.getAmount()) {
                inventory.setItem(slot, null);
            } else {
                stack.setAmount(stack.getAmount() - used);
                inventory.setItem(slot, stack);
            }
        }
    }

    private static List<UUID> team(Island island) {
        List<UUID> team = new ArrayList<>();
        team.add(island.owner());
        team.addAll(island.members().keySet());
        return team;
    }
}
