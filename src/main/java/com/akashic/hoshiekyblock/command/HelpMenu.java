package com.akashic.hoshiekyblock.command;

import org.bukkit.Sound;
import org.bukkit.entity.Player;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.config.Messages;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.text.ChatCenter;
import com.akashic.hoshiekyblock.text.Components;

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
        Island island = plugin.registry().ofPlayer(player.getUniqueId());
        player.sendMessage(msg.text("ajuda.linha"));
        for (String line : msg.lines("ajuda.cabecalho")) {
            player.sendMessage(ChatCenter.center(line));
        }
        String status;
        if (island == null) {
            status = msg.text("ajuda.status-sem-ilha");
        } else if (island.isOwner(player.getUniqueId())) {
            status = msg.text("ajuda.status-dono", "membros", String.valueOf(island.members().size()), "limite",
                String.valueOf(plugin.settings().memberLimit()));
        } else {
            status = msg.text("ajuda.status-membro", "dono", island.ownerName());
        }
        player.sendMessage(ChatCenter.center(status));
        player.sendMessage("");
        for (IslandCommand.Sub sub : IslandCommand.Sub.values()) {
            if (!sub.listed || sub == IslandCommand.Sub.AJUDA) {
                continue;
            }
            String key = sub.primary();
            boolean takesPlayer = sub == IslandCommand.Sub.ADICIONAR || sub == IslandCommand.Sub.REMOVER;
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
