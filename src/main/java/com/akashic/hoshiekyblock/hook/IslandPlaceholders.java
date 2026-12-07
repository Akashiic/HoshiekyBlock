package com.akashic.hoshiekyblock.hook;

import java.util.List;

import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.mission.MissionBook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;

/**
 * The player's island as PlaceholderAPI placeholders ({@code %ilha_etapa%}, {@code %ilha_gerador%}...), for TAB's
 * name tags and below-name line, scoreboards and chat. Only loaded when PlaceholderAPI is on the server
 * ({@link #register(HoshiekyBlockPlugin)}). The island is the player's own (owned or team), else the first they help
 * on; a player with none gets empty texts and zeros, so numeric slots still read as numbers.
 */
public final class IslandPlaceholders extends PlaceholderExpansion {

    static final List<String> NAMES = List.of("dono", "cargo", "etapa", "etapa_nome", "etapas", "gerador", "missoes",
        "missoes_total", "time", "ajudantes", "trancada", "no_skyblock", "tem_ilha", "nivel", "pontos", "posicao",
        "desafios", "bioma");

    private final HoshiekyBlockPlugin plugin;

    private IslandPlaceholders(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    /** Registers the placeholders if PlaceholderAPI is enabled; true when it worked. */
    public static boolean register(HoshiekyBlockPlugin plugin) {
        return new IslandPlaceholders(plugin).register();
    }

    @Override
    public String getIdentifier() {
        return "ilha";
    }

    @Override
    public String getAuthor() {
        return "Akashic";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true; // Survives /papi reload: the placeholders belong to this plugin, not to a downloaded expansion.
    }

    @Override
    public List<String> getPlaceholders() {
        return NAMES.stream().map(name -> "%ilha_" + name + "%").toList();
    }

    @Override
    public String onRequest(OfflinePlayer player, String name) {
        if (player == null) {
            return "";
        }
        Island island = plugin.registry().primary(player.getUniqueId());
        String key = name.toLowerCase(java.util.Locale.ROOT);
        if (key.equals("no_skyblock")) {
            Player online = player.getPlayer();
            return online != null && plugin.isIslandWorld(online.getWorld()) ? "sim" : "nao";
        }
        if (key.equals("tem_ilha")) {
            return island != null ? "sim" : "nao";
        }
        MissionBook book = plugin.missionBook();
        switch (key) {
            case "etapas":
                return String.valueOf(book.stages().size());
            case "missoes_total":
                return String.valueOf(book.stages().stream().mapToInt(stage -> stage.missions().size()).sum());
            default:
                break;
        }
        if (island == null) {
            return switch (key) {
                case "etapa", "gerador", "missoes", "time", "ajudantes", "nivel", "pontos", "posicao", "desafios" -> "0";
                case "dono", "cargo", "etapa_nome", "trancada", "bioma" -> "";
                default -> null;
            };
        }
        return switch (key) {
            case "dono" -> island.ownerName();
            case "cargo" -> plugin.messages().text(island.isOwner(player.getUniqueId()) ? "equipe.cargo-dono"
                : island.inTeam(player.getUniqueId()) ? "equipe.cargo-time" : "equipe.cargo-ajudante");
            case "etapa" -> String.valueOf(Math.min(book.currentIndex(island.missionsDone()) + 1,
                Math.max(1, book.stages().size())));
            case "etapa_nome" -> {
                int index = book.currentIndex(island.missionsDone());
                yield book.stages().isEmpty() ? "" : book.stages().get(Math.min(index, book.stages().size() - 1))
                    .name();
            }
            case "gerador" -> String.valueOf(island.generatorLevel());
            case "missoes" -> String.valueOf(island.missionsDone().size());
            case "time" -> String.valueOf(island.teamWithOwner().size());
            case "ajudantes" -> String.valueOf(island.helpers().size());
            case "trancada" -> island.locked() ? "sim" : "nao";
            case "nivel" -> String.valueOf(plugin.levelTable().level(island.levelPoints()));
            case "pontos" -> String.valueOf(island.levelPoints());
            case "posicao" -> String.valueOf(plugin.levels().position(island));
            case "bioma" -> plugin.biomes().nameOf(island);
            case "desafios" -> String.valueOf(island.challenges().values().stream()
                .mapToInt(Island.ChallengeRecord::times).sum());
            default -> null;
        };
    }
}
