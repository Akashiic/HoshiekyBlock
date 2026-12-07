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
import com.akashic.hoshiekyblock.generator.GeneratorTable;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.text.ChatCenter;
import com.akashic.hoshiekyblock.text.Components;
import com.akashic.hoshiekyblock.text.Text;
import com.akashic.hoshiekyblock.world.Dimension;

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
    static final int LISTED_CRAFTS = 6;

    private final HoshiekyBlockPlugin plugin;
    private final MissionTracker tracker;

    public MissionService(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
        this.tracker = new MissionTracker(plugin, this);
    }

    /** Shows mission progress in the action bar as players play; registered as a listener by the plugin. */
    public MissionTracker tracker() {
        return tracker;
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
        if (plugin.isIslandWorld(at.getWorld())) {
            Island here = plugin.registry().at(plugin.grid(), at.getBlockX(), at.getBlockZ());
            if (here != null && here.inTeam(id)) {
                return here;
            }
        }
        return plugin.registry().main(id);
    }

    // ---------------------------------------------------------------- the panel

    /** Where a mission row starts and where its progress column ends, in pixels (the 320px chat). */
    static final int ROW_LEFT = 16;
    static final int ROW_RIGHT = ChatCenter.LIMIT - 16;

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
        centered(player, msg().text("missoes.titulo"));
        String status = msg().text("missoes.status", "dono", island.ownerName(), "nivel",
            String.valueOf(island.generatorLevel()));
        player.spigot().sendMessage(Components.join(
            Components.legacy(" ".repeat(ChatCenter.centerPadding(status))),
            Components.button(status, generatorHover(island.generatorLevel()), "/ilha missoes", true)));
        centered(player, bar(done, total));
        player.sendMessage("");
        if (current >= book.stages().size()) {
            for (String line : msg().lines("missoes.todas-feitas")) {
                centered(player, line);
            }
        } else {
            MissionBook.Stage stage = book.stages().get(current);
            centered(player, msg().text("missoes.etapa", "numero", String.valueOf(current + 1), "total",
                String.valueOf(book.stages().size()), "nome", stage.name()));
            if (!stage.description().isEmpty()) {
                centered(player, msg().text("missoes.etapa-descricao", "descricao", stage.description()));
            }
            player.sendMessage("");
            for (MissionBook.Mission mission : stage.missions()) {
                player.spigot().sendMessage(missionLine(player, island, mission));
            }
            player.sendMessage("");
            String prize = stagePrize(island, book, stage);
            if (!prize.isEmpty()) {
                centered(player, msg().text("missoes.premio-etapa", "premios", prize));
            }
        }
        centered(player, msg().text("missoes.rodape"));
        if (!plugin.challengeBook().challenges().isEmpty()) {
            String button = msg().text("missoes.botao-desafios");
            player.spigot().sendMessage(Components.join(
                Components.legacy(" ".repeat(ChatCenter.centerPadding(button))),
                Components.button(button, msg().text("missoes.dica-desafios"), "/ilha desafios", true)));
        }
        player.sendMessage(msg().text("ajuda.linha"));
        plugin.effects().sounds().play(player, Sound.CLICK, 0.4f, 1.6f);
    }

    /** Sends the text centered, on as many rows as it needs to never wrap in the client. */
    static void centered(Player player, String text) {
        for (String row : ChatCenter.wrapWords(text, ChatCenter.LIMIT - 24)) {
            player.sendMessage(ChatCenter.center(row));
        }
    }

    private String bar(int done, int total) {
        int full = total == 0 ? BAR_SQUARES : Math.round(BAR_SQUARES * done / (float) total);
        return msg().text("missoes.barra", "cheia", "\u25a0".repeat(full), "vazia",
            "\u25a0".repeat(BAR_SQUARES - full), "feitas", String.valueOf(done), "total", String.valueOf(total));
    }

    /** Tooltip of the status line: the generator's chances at this level and what the next level adds. */
    private String generatorHover(int level) {
        GeneratorTable table = plugin.settings().generator().table();
        StringBuilder hover = new StringBuilder(msg().text("missoes.gerador-titulo", "nivel", String.valueOf(level),
            "maximo", String.valueOf(table.maxLevel())));
        List<GeneratorTable.Drop> drops = table.drops(level);
        for (GeneratorTable.Drop drop : drops) {
            hover.append('\n').append(msg().text("missoes.gerador-linha", "minerio", oreName(drop.block()),
                "chance", percent(drop.chance())));
        }
        hover.append('\n').append(msg().text("missoes.gerador-resto"));
        if (level < table.maxLevel()) {
            List<String> added = new ArrayList<>();
            java.util.Set<String> now = new java.util.HashSet<>();
            for (GeneratorTable.Drop drop : drops) {
                now.add(drop.block().key());
            }
            for (GeneratorTable.Drop drop : table.drops(level + 1)) {
                if (!now.contains(drop.block().key())) {
                    added.add(oreName(drop.block()));
                }
            }
            hover.append('\n').append('\n').append(msg().text(added.isEmpty() ? "missoes.gerador-proximo-mais"
                : "missoes.gerador-proximo", "nivel", String.valueOf(level + 1), "minerios",
                String.join(msg().text("missoes.separador"), added)));
        }
        return hover.toString();
    }

    private String oreName(GeneratorTable.Block block) {
        String key = "missoes.minerios." + block.key();
        return msg().has(key) ? msg().text(key)
            : block.material().name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    /** {@code 2,5%}, {@code 3%}, {@code 0,15%}: Brazilian decimals, no trailing zeros. */
    static String percent(double chance) {
        String text = java.math.BigDecimal.valueOf(chance).setScale(2, java.math.RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString();
        return text.replace('.', ',') + "%";
    }

    /** What finishing the stage gives: a higher generator and the crafts it opens. */
    private String stagePrize(Island island, MissionBook book, MissionBook.Stage stage) {
        List<String> parts = new ArrayList<>();
        if (stage.generatorLevel() > island.generatorLevel()) {
            parts.add(msg().text("missoes.premio-gerador", "nivel", String.valueOf(stage.generatorLevel())));
        }
        int crafts = book.locksOf(stage.number()).size();
        if (crafts > 0) {
            parts.add(msg().text("missoes.premio-crafts", "quantidade", String.valueOf(crafts)));
        }
        for (Dimension dimension : plugin.dimensions().openedBy(stage.number())) {
            parts.add(msg().text("missoes.premio-dimensao", "dimensao", plugin.dimensions().nameOf(dimension)));
        }
        return String.join(msg().text("missoes.premio-separador"), parts);
    }

    /**
     * One row of the panel: a mark and the name on the left, the progress lined up on the right; the whole row is a
     * button whose tooltip lists the items and the reward.
     */
    private BaseComponent[] missionLine(Player player, Island island, MissionBook.Mission mission) {
        boolean finished = island.missionsDone().contains(mission.id());
        PlayerInventory inventory = player.getInventory();
        boolean ready = !finished && missing(inventory, mission).isEmpty();
        String left = msg().text(finished ? "missoes.linha-feita" : ready ? "missoes.linha-pronta" : "missoes.linha",
            "nome", mission.name());
        String right = finished ? msg().text("missoes.progresso-feita")
            : ready ? msg().text("missoes.progresso-pronta") : progress(inventory, mission);
        int leftEnd = ROW_LEFT + ChatCenter.width(left);
        // §r before the padding: a struck-through or underlined name must not run on through the spaces.
        String row = ChatCenter.padTo(0, ROW_LEFT) + left + Text.SECTION + "r"
            + ChatCenter.padTo(leftEnd, ROW_RIGHT - ChatCenter.width(right)) + right;

        StringBuilder hover = new StringBuilder(msg().text("missoes.dica-titulo", "nome", mission.name()));
        if (!mission.description().isEmpty()) {
            hover.append('\n').append(msg().text("missoes.dica-descricao", "descricao", mission.description()));
        }
        if (finished) {
            hover.append('\n').append('\n').append(msg().text("missoes.dica-feita"));
            return Components.button(row, hover.toString(), "/ilha missoes", true);
        }
        hover.append('\n').append('\n').append(msg().text(mission.keep() ? "missoes.dica-ter" : "missoes.dica-entregar"));
        for (MissionBook.Amount amount : mission.deliver()) {
            int have = count(inventory, amount.item());
            hover.append('\n').append(msg().text(have >= amount.amount() ? "missoes.item-ok" : "missoes.item-falta",
                "quantidade", String.valueOf(amount.amount()), "item", itemName(amount.item()), "tem",
                String.valueOf(Math.min(have, amount.amount()))));
        }
        String reward = rewardText(mission.reward());
        if (!reward.isEmpty()) {
            hover.append('\n').append('\n').append(msg().text("missoes.dica-recompensa")).append('\n').append(reward);
        }
        hover.append('\n').append('\n').append(msg().text(ready ? "missoes.dica-clique" : "missoes.dica-faltando"));
        return Components.button(row, hover.toString(), "/ilha missoes " + mission.id(), true);
    }

    /** {@code 12/64} for one item, {@code 1/3 itens} when the mission asks for several. */
    private String progress(PlayerInventory inventory, MissionBook.Mission mission) {
        if (mission.deliver().size() == 1) {
            MissionBook.Amount only = mission.deliver().get(0);
            return msg().text("missoes.progresso", "tem", String.valueOf(Math.min(count(inventory, only.item()),
                only.amount())), "precisa", String.valueOf(only.amount()));
        }
        int ok = 0;
        for (MissionBook.Amount amount : mission.deliver()) {
            if (count(inventory, amount.item()) >= amount.amount()) {
                ok++;
            }
        }
        return msg().text("missoes.progresso-itens", "tem", String.valueOf(ok), "precisa",
            String.valueOf(mission.deliver().size()));
    }

    /** The missions of the island's current stage not done yet. */
    public List<MissionBook.Mission> pendingMissions(Island island) {
        MissionBook book = book();
        int current = book.currentIndex(island.missionsDone());
        List<MissionBook.Mission> out = new ArrayList<>();
        if (current < book.stages().size()) {
            for (MissionBook.Mission mission : book.stages().get(current).missions()) {
                if (!island.missionsDone().contains(mission.id())) {
                    out.add(mission);
                }
            }
        }
        return out;
    }

    /** The missions of the island's current stage that the player could hand in right now. */
    public List<MissionBook.Mission> readyMissions(Player player, Island island) {
        MissionBook book = book();
        int current = book.currentIndex(island.missionsDone());
        List<MissionBook.Mission> out = new ArrayList<>();
        if (current >= book.stages().size()) {
            return out;
        }
        for (MissionBook.Mission mission : book.stages().get(current).missions()) {
            if (!island.missionsDone().contains(mission.id()) && missing(player.getInventory(), mission).isEmpty()) {
                out.add(mission);
            }
        }
        return out;
    }

    String rewardText(MissionBook.Reward reward) {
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
            msg().chat(player, "missoes.bloqueada", "nome", mission.name(), "numero",
                String.valueOf(stageIndex + 1));
            plugin.effects().error(player);
            return;
        }
        PlayerInventory inventory = player.getInventory();
        List<MissionBook.Amount> lacking = missing(inventory, mission);
        if (!lacking.isEmpty()) {
            msg().chat(player, "missoes.faltam", "nome", mission.name());
            for (MissionBook.Amount amount : lacking) {
                player.sendMessage(msg().text("missoes.falta-item", "quantidade", String.valueOf(amount.amount()
                    - count(inventory, amount.item())), "item", itemName(amount.item())));
            }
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
        plugin.hud().actionBar(player, msg().text("missoes.completa-barra", "nome", mission.name()), false);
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
        List<MissionBook.CraftLock> opened = book.locksOf(stage.number());
        for (UUID teammate : team(island)) {
            Player online = Bukkit.getPlayer(teammate);
            if (online == null) {
                continue;
            }
            plugin.hud().title(online, msg().text("missoes.titulo-etapa"), msg().text("missoes.subtitulo-etapa",
                "nome", stage.name()), 10, 70, 20);
            // A small centered card in the chat, so the moment stays there after the title fades.
            online.sendMessage(msg().text("ajuda.linha"));
            centered(online, msg().text("missoes.etapa-concluida", "nome", stage.name()));
            if (raised) {
                centered(online, msg().text("missoes.gerador-subiu", "nivel", String.valueOf(stage.generatorLevel())));
            }
            if (!opened.isEmpty()) {
                centered(online, msg().text("missoes.crafts-liberados", "itens", craftList(opened)));
            }
            for (Dimension dimension : plugin.dimensions().openedBy(stage.number())) {
                centered(online, msg().text("dimensoes.liberado." + dimension.key()));
            }
            centered(online, next != null ? msg().text("missoes.proxima-etapa", "nome", next.name())
                : msg().text("missoes.ultima-etapa"));
            String button = msg().text("missoes.botao-ver");
            online.spigot().sendMessage(Components.join(
                Components.legacy(" ".repeat(ChatCenter.centerPadding(button))),
                Components.button(button, msg().text("missoes.dica-ver"), "/ilha missoes", true)));
            online.sendMessage(msg().text("ajuda.linha"));
            plugin.effects().stageComplete(online);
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

    void give(Player player, Island island, MissionBook.Reward reward) {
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

    static int count(PlayerInventory inventory, ItemKey item) {
        int total = 0;
        for (ItemStack stack : inventory.getContents()) {
            if (item.matches(stack)) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    public static void take(PlayerInventory inventory, ItemKey item, int amount) {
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
        return island.teamWithOwner();
    }
}
