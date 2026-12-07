package com.akashic.hoshiekyblock.level;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.config.Messages;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.mission.ItemKey;
import com.akashic.hoshiekyblock.text.ChatCenter;
import com.akashic.hoshiekyblock.text.Components;
import com.akashic.hoshiekyblock.text.Text;

import net.md_5.bungee.api.chat.BaseComponent;

/**
 * {@code /ilha nivel} and {@code /ilha top}: centered cards for the 320px chat, rows with the name on the left and
 * the number lined up on the right, tooltips with the details; and the moment an island goes up a level.
 */
public final class LevelPanels {

    /** Squares in the progress bar. */
    static final int BAR_SQUARES = 20;
    /** Islands in the ranking. */
    static final int TOP = 10;
    /** Where a row starts and where its right column ends, in pixels. */
    static final int ROW_LEFT = 16;
    static final int ROW_RIGHT = ChatCenter.LIMIT - 16;

    private final HoshiekyBlockPlugin plugin;

    public LevelPanels(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    private Messages msg() {
        return plugin.messages();
    }

    private IslandLevels levels() {
        return plugin.levels();
    }

    // ---------------------------------------------------------------- /ilha nivel

    /** {@code /ilha nivel [jogador]}: calculates if it may, then shows the card; else shows the last result. */
    @SuppressWarnings("deprecation") // getPlayerExact: the name typed is all we have.
    public void level(Player player, String name) {
        Island island;
        if (name == null) {
            island = plugin.registry().primary(player.getUniqueId());
            if (island == null) {
                msg().chat(player, "geral.sem-ilha");
                plugin.effects().error(player);
                return;
            }
        } else {
            island = plugin.registry().mainByName(name);
            Player online = Bukkit.getPlayerExact(name);
            if (island == null && online != null) {
                island = plugin.registry().primary(online.getUniqueId());
            }
            if (island == null) {
                msg().chat(player, "nivel.sem-ilha-jogador", "jogador", name);
                plugin.effects().error(player);
                return;
            }
        }
        Island target = island;
        long wait = levels().cooldownLeft(island);
        if (levels().busy(island) || wait == 0) {
            plugin.hud().actionBar(player, msg().text("nivel.calculando", "dono", island.ownerName()), true);
            UUID viewer = player.getUniqueId();
            java.util.function.Consumer<IslandLevels.Result> show = result -> {
                Player now = Bukkit.getPlayer(viewer);
                if (now != null) {
                    card(now, target);
                }
            };
            if (levels().busy(island)) {
                levels().calculate(island, show);
            } else {
                levels().ask(island, show);
            }
            return;
        }
        if (island.levelAt() == 0) {
            msg().chat(player, "nivel.nunca");
        } else {
            msg().chat(player, "nivel.espera", "dono", island.ownerName(), "segundos", String.valueOf(wait));
        }
        card(player, island);
    }

    /** The card with the island's last calculation. */
    public void card(Player player, Island island) {
        LevelTable table = plugin.levelTable();
        long points = island.levelPoints();
        int level = table.level(points);
        long per = table.pointsPerLevel();
        long into = points - level * per;
        int position = levels().position(island);

        player.sendMessage(msg().text("ajuda.linha"));
        centered(player, msg().text("nivel.titulo"));
        centered(player, msg().text("nivel.ilha", "dono", island.ownerName(), "posicao", position > 0
            ? msg().text("nivel.posicao", "posicao", String.valueOf(position)) : msg().text("nivel.sem-posicao")));
        player.sendMessage("");
        centered(player, msg().text("nivel.nivel", "nivel", number(level)));
        int full = (int) Math.min(BAR_SQUARES, BAR_SQUARES * into / per);
        centered(player, msg().text("nivel.barra", "cheia", "■".repeat(full), "vazia",
            "■".repeat(BAR_SQUARES - full), "pontos", number(points)));
        centered(player, msg().text("nivel.falta", "faltam", number(per - into), "proximo", number(level + 1L)));
        player.sendMessage("");

        IslandLevels.Result last = levels().last(island);
        if (last == null) {
            centered(player, msg().text(island.levelAt() == 0 ? "nivel.nunca" : "nivel.sem-detalhes"));
        } else if (last.top().isEmpty()) {
            centered(player, msg().text("nivel.sem-blocos"));
        } else {
            centered(player, msg().text("nivel.blocos-titulo"));
            for (LevelTable.Contribution block : last.top()) {
                player.spigot().sendMessage(blockRow(block));
            }
        }
        player.sendMessage("");

        long wait = levels().cooldownLeft(island);
        String owner = island.ownerName();
        String recalc = wait > 0 ? msg().text("nivel.botao-espera") : msg().text("nivel.botao-recalcular");
        String recalcHover = wait > 0 ? msg().text("nivel.dica-espera", "segundos", String.valueOf(wait))
            : msg().text("nivel.dica-recalcular");
        buttons(player, Components.button(msg().text("nivel.botao-top"), msg().text("nivel.dica-top"), "/ilha top",
            true), Components.button(recalc, recalcHover, "/ilha nivel " + owner, true));
        if (island.levelAt() > 0) {
            centered(player, msg().text("nivel.quando", "quando", ago(island.levelAt())));
        }
        player.sendMessage(msg().text("ajuda.linha"));
        plugin.effects().sounds().play(player, Sound.CLICK, 0.4f, 1.6f);
    }

    private BaseComponent[] blockRow(LevelTable.Contribution block) {
        String name = blockName(block.id(), block.data());
        String left = msg().text("nivel.bloco", "bloco", name, "quantidade", number(block.count()));
        String right = msg().text("nivel.bloco-pontos", "pontos", number(block.points()));
        int leftEnd = ROW_LEFT + ChatCenter.width(left);
        String row = ChatCenter.padTo(0, ROW_LEFT) + left + Text.SECTION + "r"
            + ChatCenter.padTo(leftEnd, ROW_RIGHT - ChatCenter.width(right)) + right;
        int each = plugin.levelTable().value(block.id(), block.data());
        StringBuilder hover = new StringBuilder(msg().text("nivel.bloco-dica", "bloco", name, "quantidade",
            number(block.count()), "valor", number(each)));
        if (block.counted() < block.count()) {
            hover.append('\n').append(msg().text("nivel.bloco-dica-limite", "contados", number(block.counted()),
                "limite", number(plugin.levelTable().limit(block.id()))));
        }
        return Components.button(row, hover.toString(), "/ilha nivel", true);
    }

    // ---------------------------------------------------------------- /ilha top

    public void top(Player player) {
        List<Island> ranked = levels().ranking();
        player.sendMessage(msg().text("ajuda.linha"));
        centered(player, msg().text("top.titulo"));
        centered(player, msg().text("top.subtitulo"));
        player.sendMessage("");
        Island mine = plugin.registry().primary(player.getUniqueId());
        if (ranked.isEmpty()) {
            centered(player, msg().text("top.vazio"));
        } else {
            for (int i = 0; i < Math.min(TOP, ranked.size()); i++) {
                player.spigot().sendMessage(topRow(player, ranked.get(i), i + 1, ranked.get(i) == mine));
            }
        }
        player.sendMessage("");
        if (mine != null) {
            int position = mine.levelAt() > 0 ? ranked.indexOf(mine) + 1 : 0;
            if (position > TOP) {
                centered(player, msg().text("top.sua", "posicao", String.valueOf(position), "nivel",
                    number(plugin.levelTable().level(mine.levelPoints()))));
            } else if (position == 0) {
                centered(player, msg().text("top.sua-fora"));
            }
        }
        int minutes = plugin.levelTable().refreshMinutes();
        centered(player, minutes > 0 ? msg().text("top.rodape", "minutos", String.valueOf(minutes))
            : msg().text("top.rodape-manual"));
        player.sendMessage(msg().text("ajuda.linha"));
        plugin.effects().sounds().play(player, Sound.CLICK, 0.4f, 1.6f);
    }

    private BaseComponent[] topRow(Player viewer, Island island, int position, boolean mine) {
        String place = position <= 3 ? msg().text("top.lugar-" + position)
            : msg().text("top.lugar", "posicao", String.valueOf(position));
        int level = plugin.levelTable().level(island.levelPoints());
        String left = msg().text(mine ? "top.linha-sua" : "top.linha", "lugar", place, "dono", island.ownerName());
        String right = msg().text("top.nivel", "nivel", number(level));
        int leftEnd = ROW_LEFT + ChatCenter.width(left);
        String row = ChatCenter.padTo(0, ROW_LEFT) + left + Text.SECTION + "r"
            + ChatCenter.padTo(leftEnd, ROW_RIGHT - ChatCenter.width(right)) + right;
        List<String> team = new ArrayList<>();
        for (UUID member : island.teamWithOwner()) {
            team.add(island.nameOf(member));
        }
        StringBuilder hover = new StringBuilder(msg().text("top.dica", "dono", island.ownerName(), "nivel",
            number(level), "pontos", number(island.levelPoints()), "time", String.join(", ", team), "gerador",
            String.valueOf(island.generatorLevel())));
        String command;
        if (island.canBuild(viewer.getUniqueId())) {
            hover.append('\n').append('\n').append(msg().text("top.dica-sua"));
            command = "/ilha casa " + island.ownerName();
        } else if (island.locked()) {
            hover.append('\n').append('\n').append(msg().text("top.dica-trancada"));
            command = "/ilha top";
        } else {
            hover.append('\n').append('\n').append(msg().text("top.dica-visitar"));
            command = "/ilha visitar " + island.ownerName();
        }
        return Components.button(row, hover.toString(), command, true);
    }

    // ---------------------------------------------------------------- level up

    /** The island went up a level: a title, a line in the chat and the effect for its team online. */
    void leveledUp(IslandLevels.Result result) {
        Island island = result.island();
        String level = number(result.level());
        for (UUID member : island.teamWithOwner()) {
            Player online = Bukkit.getPlayer(member);
            if (online == null) {
                continue;
            }
            plugin.hud().title(online, msg().text("nivel.subiu-titulo", "nivel", level),
                msg().text("nivel.subiu-subtitulo", "nivel", level), 10, 50, 20);
            msg().chat(online, "nivel.subiu", "nivel", level);
            plugin.effects().islandLevelUp(online);
        }
    }

    // ---------------------------------------------------------------- helpers

    /** The text centered, on as many rows as it needs to never wrap in the client. */
    private static void centered(Player player, String text) {
        for (String row : ChatCenter.wrapWords(text, ChatCenter.LIMIT - 24)) {
            player.sendMessage(ChatCenter.center(row));
        }
    }

    /** Buttons on one centered row, two spaces apart. */
    private static void buttons(Player player, BaseComponent[]... buttons) {
        StringBuilder plain = new StringBuilder();
        List<BaseComponent[]> parts = new ArrayList<>();
        for (BaseComponent[] button : buttons) {
            if (!parts.isEmpty()) {
                parts.add(Components.legacy("   "));
                plain.append("   ");
            }
            parts.add(button);
            for (BaseComponent piece : button) {
                plain.append(piece.toLegacyText());
            }
        }
        parts.add(0, Components.legacy(" ".repeat(ChatCenter.centerPadding(plain.toString()))));
        player.spigot().sendMessage(Components.join(parts.toArray(BaseComponent[][]::new)));
    }

    /** {@code 1.240}: Brazilian thousands. */
    static String number(long value) {
        return String.format(Locale.ROOT, "%,d", value).replace(',', '.');
    }

    private String ago(long at) {
        long minutes = Math.max(0, (System.currentTimeMillis() - at) / 60_000L);
        if (minutes < 1) {
            return msg().text("nivel.agora");
        }
        if (minutes < 60) {
            return msg().text("nivel.minutos", "minutos", String.valueOf(minutes));
        }
        if (minutes < 60 * 24) {
            return msg().text("nivel.horas", "horas", String.valueOf(minutes / 60));
        }
        return msg().text("nivel.dias", "dias", String.valueOf(minutes / (60 * 24)));
    }

    /** The block's name from {@code nivel.blocos}, then {@code missoes.itens}, then its Bukkit name. */
    @SuppressWarnings("deprecation") // Material#getMaterial(int): chunks store numeric ids on 1.7.10.
    String blockName(int id, int data) {
        Material material = Material.getMaterial(id);
        if (material == null) {
            return "#" + id + (data > 0 ? ":" + data : "");
        }
        String exact = "nivel.blocos." + material.name() + "_" + data;
        if (data > 0 && msg().has(exact)) {
            return msg().text(exact);
        }
        if (msg().has("nivel.blocos." + material.name())) {
            return msg().text("nivel.blocos." + material.name());
        }
        return plugin.missions().itemName(new ItemKey(material, data));
    }
}
