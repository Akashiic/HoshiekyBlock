package com.akashic.hoshiekyblock.command;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Sound;
import org.bukkit.entity.Player;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.config.Messages;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.text.ChatCenter;
import com.akashic.hoshiekyblock.text.Components;

import net.md_5.bungee.api.chat.BaseComponent;

/**
 * The /ilha panel: a centered header, the player's island status, and one line per command; hovering a line
 * explains it, clicking it types the command.
 */
final class HelpMenu {

    private final HoshiekyBlockPlugin plugin;

    HelpMenu(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    void show(Player player) {
        Messages msg = plugin.messages();
        Island island = plugin.registry().main(player.getUniqueId());
        List<Island> memberships = plugin.registry().helping(player.getUniqueId());
        player.sendMessage(msg.text("ajuda.linha"));
        for (String line : msg.lines("ajuda.cabecalho")) {
            player.sendMessage(ChatCenter.center(line));
        }
        if (island != null) {
            player.sendMessage(ChatCenter.center(msg.text(island.isOwner(player.getUniqueId()) ? "ajuda.status-dono"
                : "ajuda.status-time", "membros", String.valueOf(island.memberCount()), "limite",
                String.valueOf(plugin.settings().memberLimit()), "dono", island.ownerName())));
        } else if (memberships.isEmpty()) {
            player.sendMessage(ChatCenter.center(msg.text("ajuda.status-sem-ilha")));
        }
        if (!memberships.isEmpty()) {
            // The islands of friends, each a button that goes there; the whole line centered like the others.
            String label = msg.text("ajuda.status-amigos");
            StringBuilder whole = new StringBuilder(label);
            List<BaseComponent[]> buttons = new ArrayList<>();
            for (Island each : memberships) {
                String text = msg.text("ajuda.ilha-amigo", "dono", each.ownerName());
                whole.append(' ').append(text);
                buttons.add(Components.legacy(" "));
                buttons.add(Components.button(text, msg.text("escolha.dica-casa", "dono", each.ownerName()),
                    "/ilha casa " + each.ownerName(), true));
            }
            String centered = ChatCenter.center(whole.toString());
            String padding = centered.substring(0, centered.length() - whole.length());
            buttons.add(0, Components.legacy(padding + label));
            player.spigot().sendMessage(Components.join(buttons.toArray(BaseComponent[][]::new)));
        }
        player.sendMessage("");
        for (IslandCommand.Sub sub : IslandCommand.Sub.values()) {
            if (!sub.listed || sub == IslandCommand.Sub.AJUDA) {
                continue;
            }
            String key = sub.primary();
            boolean takesPlayer = sub == IslandCommand.Sub.ADICIONAR || sub == IslandCommand.Sub.REMOVER
                || sub == IslandCommand.Sub.VISITAR || sub == IslandCommand.Sub.TRANSFERIR
                || sub == IslandCommand.Sub.TIME;
            // Clicking types the command in the chat box (never runs it): the player confirms with Enter.
            player.spigot().sendMessage(Components.button(msg.text("ajuda.comando." + key),
                msg.text("ajuda.dica." + key), "/ilha " + key + (takesPlayer ? " " : ""), false));
        }
        player.sendMessage("");
        player.sendMessage(ChatCenter.center(msg.text("ajuda.rodape")));
        player.sendMessage(msg.text("ajuda.linha"));
        plugin.effects().sounds().play(player, Sound.CLICK, 0.4f, 1.6f);
    }
}
