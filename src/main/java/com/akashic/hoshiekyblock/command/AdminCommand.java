package com.akashic.hoshiekyblock.command;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.config.Messages;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.island.IslandService;

/** {@code /hoshiekyblock}: staff tools (reload, island info, visit an island). */
public final class AdminCommand implements TabExecutor {

    public static final String PERMISSION = "hoshiekyblock.admin";
    private static final List<String> SUBS = List.of("recarregar", "info", "ir", "gerador", "apagar", "status");
    /** How long "/hb apagar" waits for the confirmation. */
    private static final long DELETE_CONFIRM_MILLIS = 15_000;

    /** Who asked to delete which island, and until when the confirmation counts. */
    private final Map<String, Long> deleteConfirm = new HashMap<>();

    private final HoshiekyBlockPlugin plugin;

    public AdminCommand(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages msg = plugin.messages();
        if (!sender.hasPermission(PERMISSION)) {
            msg.chat(sender, "geral.sem-permissao");
            return true;
        }
        String sub = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "recarregar", "reload" -> {
                List<String> problems = plugin.reload();
                msg.chat(sender, "admin.recarregado");
                for (String problem : problems) {
                    sender.sendMessage(msg.prefix() + "§e" + problem);
                }
            }
            case "info" -> {
                if (args.length < 2) {
                    msg.chat(sender, "geral.uso", "uso", "/" + label + " info <jogador>");
                    return true;
                }
                Island island = islandOf(args[1]);
                if (island == null) {
                    msg.chat(sender, "admin.sem-ilha", "jogador", args[1]);
                    return true;
                }
                info(sender, island);
            }
            case "ir", "tp" -> {
                if (!(sender instanceof Player player)) {
                    msg.chat(sender, "geral.so-jogadores");
                    return true;
                }
                if (args.length < 2) {
                    msg.chat(sender, "geral.uso", "uso", "/" + label + " ir <jogador>");
                    return true;
                }
                Island island = islandOf(args[1]);
                if (island == null) {
                    msg.chat(sender, "admin.sem-ilha", "jogador", args[1]);
                    return true;
                }
                if (plugin.teleports().teleportNow(player, plugin.islands().safeHome(island))) {
                    plugin.effects().teleportArrived(player);
                    msg.chat(sender, "admin.teleportado", "dono", island.ownerName());
                } else {
                    msg.chat(sender, "teleporte.bloqueado");
                }
            }
            case "gerador", "generator" -> {
                if (args.length < 2) {
                    msg.chat(sender, "geral.uso", "uso", "/" + label + " gerador <jogador> [nível]");
                    return true;
                }
                Island island = islandOf(args[1]);
                if (island == null) {
                    msg.chat(sender, "admin.sem-ilha", "jogador", args[1]);
                    return true;
                }
                String max = String.valueOf(plugin.settings().generator().table().maxLevel());
                if (args.length < 3) {
                    msg.chat(sender, "admin.gerador", "dono", island.ownerName(), "nivel",
                        String.valueOf(island.generatorLevel()), "maximo", max);
                    return true;
                }
                int level;
                try {
                    level = Integer.parseInt(args[2]);
                } catch (NumberFormatException e) {
                    level = 0;
                }
                if (level < 1 || level > plugin.settings().generator().table().maxLevel()) {
                    msg.chat(sender, "admin.gerador-nivel-invalido", "maximo", max);
                    return true;
                }
                island.setGeneratorLevel(level);
                plugin.storage().save(island);
                msg.chat(sender, "admin.gerador-definido", "dono", island.ownerName(), "nivel", String.valueOf(level));
            }
            case "apagar", "delete" -> {
                if (args.length < 2) {
                    msg.chat(sender, "geral.uso", "uso", "/" + label + " apagar <jogador>");
                    return true;
                }
                Island island = mainOf(args[1]); // never an island the player only helps on
                if (island == null) {
                    msg.chat(sender, "admin.sem-ilha", "jogador", args[1]);
                    return true;
                }
                String key = sender.getName() + "|" + island.id();
                long now = System.currentTimeMillis();
                Long until = deleteConfirm.remove(key);
                boolean confirmed = args.length >= 3 && args[2].equalsIgnoreCase("confirmar");
                if (!confirmed || until == null || now > until) {
                    deleteConfirm.put(key, now + DELETE_CONFIRM_MILLIS);
                    msg.chat(sender, "admin.apagar-confirmar", "dono", island.ownerName(), "pessoas",
                        String.valueOf(1 + island.memberCount()), "comando",
                        "/" + label + " apagar " + args[1] + " confirmar");
                    return true;
                }
                if (plugin.islands().delete(island, "apagada pela staff (" + sender.getName() + ")", null)) {
                    msg.chat(sender, "admin.apagada", "dono", island.ownerName());
                } else {
                    msg.chat(sender, "casa.criando");
                }
            }
            case "status" -> {
                for (String line : msg.lines("admin.status",
                    "versao", plugin.getDescription().getVersion(),
                    "ilhas", String.valueOf(plugin.registry().size()),
                    "mundo", plugin.islandWorld().name(),
                    "modelo", plugin.blueprint().source().name(),
                    "particulas", plugin.effects().particles().engineName(),
                    "hud", plugin.hud().nativeHud() ? "NecroTempus" : "chat",
                    "distancia", String.valueOf(plugin.grid().spacing()),
                    "raio", String.valueOf(plugin.grid().radius()),
                    "altura", String.valueOf(plugin.grid().height()),
                    "apagando", String.valueOf(plugin.eraser().pending()))) {
                    sender.sendMessage(line);
                }
            }
            default -> msg.chat(sender, "geral.uso", "uso",
                "/" + label + " <recarregar|info|ir|gerador|apagar|status>");
        }
        return true;
    }

    private void info(CommandSender sender, Island island) {
        Messages msg = plugin.messages();
        String team = names(island.team());
        String helpers = names(island.helpers());
        String created = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.of("pt", "BR"))
            .format(new Date(island.createdAt()));
        for (String line : msg.lines("admin.info",
            "dono", island.ownerName(),
            "indice", String.valueOf(island.index()),
            "x", String.valueOf(island.centerX()),
            "y", String.valueOf(island.centerY()),
            "z", String.valueOf(island.centerZ()),
            "time", team.isEmpty() ? msg.text("admin.nenhum-membro") : team,
            "ajudantes", helpers.isEmpty() ? msg.text("admin.nenhum-membro") : helpers,
            "criada", created,
            "bioma", plugin.biomes().nameOf(island),
            "bioma_mundo", plugin.biomes().biomeAtCenter(island),
            "id", island.id().toString())) {
            sender.sendMessage(line);
        }
    }

    /** Names, green when online, separated by commas. */
    private static String names(Map<UUID, String> players) {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<UUID, String> player : players.entrySet()) {
            if (!out.isEmpty()) {
                out.append("§7, ");
            }
            out.append(Bukkit.getPlayer(player.getKey()) != null ? "§a" : "§f").append(player.getValue());
        }
        return out.toString();
    }

    /** The island the player owns or is in the team of, by name; {@code null} if none. */
    @SuppressWarnings("deprecation") // Offline lookup by name: staff type names, not UUIDs.
    private Island mainOf(String name) {
        Player online = IslandService.onlineExact(name);
        if (online != null) {
            return plugin.registry().main(online.getUniqueId());
        }
        Island byName = plugin.registry().mainByName(name);
        if (byName != null) {
            return byName;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
        return offline == null ? null : plugin.registry().main(offline.getUniqueId());
    }

    @SuppressWarnings("deprecation") // Offline lookup by name: staff type names, not UUIDs.
    private Island islandOf(String name) {
        Player online = IslandService.onlineExact(name);
        if (online != null) {
            return plugin.registry().primary(online.getUniqueId());
        }
        for (Island island : plugin.registry().all()) {
            if (island.ownerName().equalsIgnoreCase(name)) {
                return island;
            }
        }
        Island byTeam = plugin.registry().mainByName(name);
        if (byTeam != null) {
            return byTeam;
        }
        for (Island island : plugin.registry().all()) {
            if (island.helperByName(name) != null) {
                return island;
            }
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
        return offline == null ? null : plugin.registry().primary(offline.getUniqueId());
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!sender.hasPermission(PERMISSION)) {
            return out;
        }
        if (args.length == 1) {
            for (String sub : SUBS) {
                if (sub.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(sub);
                }
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("info") || args[0].equalsIgnoreCase("ir")
            || args[0].equalsIgnoreCase("gerador") || args[0].equalsIgnoreCase("apagar"))) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    out.add(online.getName());
                }
            }
        }
        return out;
    }
}
