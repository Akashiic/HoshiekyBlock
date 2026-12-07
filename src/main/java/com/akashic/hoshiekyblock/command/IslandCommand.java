package com.akashic.hoshiekyblock.command;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.mission.MissionBook;

/** {@code /ilha}: the players' command. Every subcommand has a Portuguese name and an English alias. */
public final class IslandCommand implements TabExecutor {

    /** Subcommands, in the order the help shows them. */
    enum Sub {
        CRIAR(true, "criar", "create"),
        CASA(true, "casa", "home", "h"),
        TIME(true, "time", "equipe", "team", "membros", "members"),
        MISSOES(true, "missoes", "missões", "missions", "quests"),
        DESAFIOS(true, "desafios", "desafio", "challenges", "challenge"),
        NIVEL(true, "nivel", "nível", "level", "lvl"),
        TOP(true, "top", "ranking", "rank"),
        BIOMA(true, "bioma", "biomas", "biome", "biomes"),
        VISITAR(true, "visitar", "visit", "v"),
        ADICIONAR(true, "adicionar", "add", "convidar", "invite"),
        REMOVER(true, "remover", "remove", "expulsar", "kick"),
        TRANSFERIR(true, "transferir", "transfer"),
        TRANCAR(true, "trancar", "lock", "destrancar", "unlock"),
        SAIR(true, "sair", "leave"),
        DEFINIRCASA(true, "definircasa", "sethome"),
        AJUDA(true, "ajuda", "help", "?"),
        ACEITAR(false, "aceitar", "accept"),
        RECUSAR(false, "recusar", "deny", "decline");

        final boolean listed;
        final String[] names;

        Sub(boolean listed, String... names) {
            this.listed = listed;
            this.names = names;
        }

        String primary() {
            return names[0];
        }

        static Sub of(String name) {
            String lower = name.toLowerCase(Locale.ROOT);
            for (Sub sub : values()) {
                for (String n : sub.names) {
                    if (n.equals(lower)) {
                        return sub;
                    }
                }
            }
            return null;
        }
    }

    /** Base permission of every /ilha subcommand. */
    public static final String PERMISSION = "hoshiekyblock.ilha";

    private final HoshiekyBlockPlugin plugin;
    private final HelpMenu help;

    public IslandCommand(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
        this.help = new HelpMenu(plugin);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().chat(sender, "geral.so-jogadores");
            return true;
        }
        if (!player.hasPermission(PERMISSION)) {
            plugin.messages().chat(player, "geral.sem-permissao");
            return true;
        }
        if (args.length == 0) {
            help.show(player);
            return true;
        }
        Sub sub = Sub.of(args[0]);
        if (sub == null) {
            plugin.messages().chat(player, "geral.subcomando-desconhecido", "subcomando", args[0]);
            plugin.effects().error(player);
            return true;
        }
        switch (sub) {
            case CRIAR -> plugin.islands().create(player);
            case CASA -> plugin.islands().home(player, args.length >= 2 ? args[1] : null);
            case ADICIONAR -> {
                if (args.length < 2) {
                    plugin.messages().chat(player, "geral.uso", "uso", "/ilha adicionar <jogador>");
                } else {
                    plugin.islands().invite(player, args[1]);
                }
            }
            case TIME -> plugin.islands().teamCommand(player, args);
            case VISITAR -> {
                if (args.length < 2) {
                    plugin.messages().chat(player, "geral.uso", "uso", "/ilha visitar <jogador>");
                } else {
                    plugin.visits().visit(player, args[1]);
                }
            }
            case TRANSFERIR -> {
                if (args.length < 2) {
                    plugin.messages().chat(player, "geral.uso", "uso", "/ilha transferir <membro>");
                } else {
                    plugin.islands().transfer(player, args[1]);
                }
            }
            case TRANCAR -> plugin.visits().toggleLock(player);
            case NIVEL -> plugin.levelPanels().level(player, args.length >= 2 ? args[1] : null);
            case TOP -> plugin.levelPanels().top(player);
            case BIOMA -> {
                if (args.length >= 2) {
                    plugin.biomes().choose(player, args[1]);
                } else {
                    plugin.biomes().show(player);
                }
            }
            case DESAFIOS -> {
                if (args.length >= 2) {
                    plugin.challenges().complete(player, args[1]);
                } else {
                    plugin.challenges().show(player);
                }
            }
            case MISSOES -> {
                if (args.length >= 2) {
                    plugin.missions().complete(player, args[1]);
                } else {
                    plugin.missions().show(player);
                }
            }
            case REMOVER -> {
                if (args.length < 2) {
                    plugin.messages().chat(player, "geral.uso", "uso", "/ilha remover <jogador>");
                } else {
                    plugin.islands().remove(player, args[1]);
                }
            }
            case SAIR -> plugin.islands().leave(player, args.length >= 2 ? args[1] : null);
            case DEFINIRCASA -> plugin.islands().setHome(player);
            case AJUDA -> help.show(player);
            case ACEITAR -> plugin.islands().accept(player,
                args.length >= 2 && args[1].equalsIgnoreCase("confirmar"));
            case RECUSAR -> plugin.islands().deny(player);
        }
        return true;
    }

    private static void addNames(List<String> out, Collection<String> names, String prefix) {
        for (String name : names) {
            if (name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                out.add(name);
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!(sender instanceof Player player) || !player.hasPermission(PERMISSION)) {
            return out;
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            for (Sub sub : Sub.values()) {
                if (sub.primary().startsWith(prefix)) {
                    out.add(sub.primary());
                }
            }
            return out;
        }
        if (args.length == 3 && Sub.of(args[0]) == Sub.TIME) {
            String action = args[1].toLowerCase(Locale.ROOT);
            String prefix = args[2].toLowerCase(Locale.ROOT);
            Island owned = plugin.registry().owned(player.getUniqueId());
            if (owned == null) {
                return out;
            }
            if (action.equals("add") || action.equals("adicionar") || action.equals("convidar")) {
                for (Player online : Bukkit.getOnlinePlayers()) {
                    if (!online.equals(player) && player.canSee(online) && !owned.inTeam(online.getUniqueId())
                        && online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(online.getName());
                    }
                }
            } else if (action.equals("remover") || action.equals("expulsar")) {
                addNames(out, owned.team().values(), prefix);
            }
            return out;
        }
        if (args.length == 2) {
            Sub sub = Sub.of(args[0]);
            String prefix = args[1].toLowerCase(Locale.ROOT);
            UUID id = player.getUniqueId();
            Island main = plugin.registry().main(id);
            Island owned = plugin.registry().owned(id);
            if (sub == Sub.ADICIONAR && main != null) {
                for (Player online : Bukkit.getOnlinePlayers()) {
                    if (!online.equals(player) && player.canSee(online)
                        && online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)
                        && !main.canBuild(online.getUniqueId())) {
                        out.add(online.getName());
                    }
                }
            } else if (sub == Sub.TIME) {
                for (String action : List.of("add", "remover", "lista")) {
                    if (action.startsWith(prefix) && (owned != null || action.equals("lista"))) {
                        out.add(action);
                    }
                }
            } else if (sub == Sub.VISITAR || sub == Sub.NIVEL) {
                for (Player online : Bukkit.getOnlinePlayers()) {
                    Island theirs = plugin.registry().main(online.getUniqueId());
                    if (!online.equals(player) && player.canSee(online) && theirs != null
                        && online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(online.getName());
                    }
                }
            } else if (sub == Sub.CASA || sub == Sub.SAIR) {
                for (Island each : plugin.registry().islandsOf(id)) {
                    if (each.ownerName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(each.ownerName());
                    }
                }
            } else if (sub == Sub.MISSOES) {
                Island working = plugin.missions().islandFor(player);
                MissionBook book = plugin.missionBook();
                int current = working == null ? 0 : book.currentIndex(working.missionsDone());
                if (current < book.stages().size()) {
                    for (MissionBook.Mission mission : book.stages().get(current).missions()) {
                        if ((working == null || !working.missionsDone().contains(mission.id()))
                            && mission.id().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                            out.add(mission.id());
                        }
                    }
                }
            } else if (sub == Sub.BIOMA) {
                for (String biome : plugin.biomes().ids()) {
                    if (biome.startsWith(prefix)) {
                        out.add(biome);
                    }
                }
            } else if (sub == Sub.DESAFIOS) {
                for (String challenge : plugin.challenges().available(player)) {
                    if (challenge.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(challenge);
                    }
                }
            } else if (sub == Sub.REMOVER && main != null) {
                addNames(out, main.helpers().values(), prefix);
            } else if (sub == Sub.TRANSFERIR && owned != null) {
                addNames(out, owned.team().values(), prefix);
            } else if (sub == Sub.ACEITAR) {
                if ("confirmar".startsWith(prefix)) {
                    out.add("confirmar");
                }
            }
        }
        return out;
    }
}
