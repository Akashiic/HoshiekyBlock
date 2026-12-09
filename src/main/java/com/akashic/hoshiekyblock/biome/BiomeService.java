package com.akashic.hoshiekyblock.biome;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitRunnable;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.config.Messages;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.mission.MissionBook;
import com.akashic.hoshiekyblock.mission.MissionService;
import com.akashic.hoshiekyblock.text.ChatCenter;
import com.akashic.hoshiekyblock.text.Components;
import com.akashic.hoshiekyblock.text.Text;
import com.akashic.hoshiekyblock.world.ChunkBiomes;

import net.md_5.bungee.api.chat.BaseComponent;

/**
 * {@code /ilha bioma}: the owner picks the biome of the island's protected square (weather, grass and leaf colors,
 * mob spawns). Loaded chunks are changed a few per tick and sent again to players; the others are changed when they
 * load ({@link ChunkLoadEvent}), so never-generated chunks are not touched and nothing depends on chunk saving.
 */
public final class BiomeService implements Listener {

    /** Chunks changed per tick while applying a new biome. */
    static final int CHUNKS_PER_TICK = 12;

    /** Where a row starts and where its state column ends, in pixels (the 320px chat). */
    static final int ROW_LEFT = 16;
    static final int ROW_RIGHT = ChatCenter.LIMIT - 16;

    private final HoshiekyBlockPlugin plugin;
    /** "island id@chunk x,z" that failed once: logged once, not painted again this session. */
    private final Set<String> failed = new java.util.HashSet<>();

    public BiomeService(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    private Messages msg() {
        return plugin.messages();
    }

    private BiomeBook book() {
        return plugin.biomeBook();
    }

    /** The island's chosen biome, or null when it keeps the world's. */
    static Biome chosen(Island island) {
        if (island.biome() == null) {
            return null;
        }
        try {
            return Biome.valueOf(island.biome());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** The name players see: the option's, else the Bukkit name in lower case. */
    public String nameOf(Island island) {
        Biome biome = chosen(island);
        if (biome == null) {
            Biome world = worldBiome();
            BiomeBook.Option option = world == null ? null : book().of(world);
            return option != null ? option.name() : msg().text("bioma.padrao");
        }
        BiomeBook.Option option = book().of(biome);
        return option != null ? option.name() : biome.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    /** The biome new chunks of the island world get ({@code mundo.bioma}). */
    private Biome worldBiome() {
        try {
            return Biome.valueOf(plugin.settings().biome().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** The biome actually stored at the island's center (for staff). */
    public String biomeAtCenter(Island island) {
        World world = plugin.islandWorld().world();
        if (world == null || !world.isChunkLoaded(island.centerX() >> 4, island.centerZ() >> 4)) {
            return "?";
        }
        return world.getBiome(island.centerX(), island.centerZ()).name();
    }

    // ---------------------------------------------------------------- the panel

    enum State { CURRENT, LOCKED, MISSING, OPEN }

    private State state(Island island, BiomeBook.Option option, PlayerInventory inventory) {
        Biome current = chosen(island);
        if (current == null ? option.biome() == worldBiome() : option.biome() == current) {
            return State.CURRENT;
        }
        if (!plugin.missionBook().stageNumberDone(option.stage(), island.missionsDone())) {
            return State.LOCKED;
        }
        for (MissionBook.Amount amount : option.cost()) {
            if (count(inventory, amount) < amount.amount()) {
                return State.MISSING;
            }
        }
        return State.OPEN;
    }

    private static int count(PlayerInventory inventory, MissionBook.Amount amount) {
        int total = 0;
        for (org.bukkit.inventory.ItemStack stack : inventory.getContents()) {
            if (amount.item().matches(stack)) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    /** Milliseconds before the island may change again; 0 when it may. */
    private long cooldownLeft(Island island) {
        long until = island.biomeAt() + book().cooldownMinutes() * 60_000L;
        return Math.max(0, until - System.currentTimeMillis());
    }

    public void show(Player player) {
        Island island = plugin.missions().islandFor(player);
        if (island == null) {
            msg().chat(player, "geral.sem-ilha");
            plugin.effects().error(player);
            return;
        }
        if (book().options().isEmpty()) {
            msg().chat(player, "bioma.nenhum");
            return;
        }
        boolean owner = island.isOwner(player.getUniqueId());
        long wait = cooldownLeft(island);
        player.sendMessage(msg().text("ajuda.linha"));
        centered(player, msg().text("bioma.titulo"));
        centered(player, msg().text("bioma.subtitulo", "dono", island.ownerName(), "bioma", nameOf(island)));
        player.sendMessage("");
        for (BiomeBook.Option option : book().options()) {
            player.spigot().sendMessage(row(player, island, option, owner, wait));
        }
        player.sendMessage("");
        if (!owner) {
            centered(player, msg().text("bioma.rodape-time", "dono", island.ownerName()));
        } else if (wait > 0) {
            centered(player, msg().text("bioma.rodape-espera", "tempo", plugin.challenges().duration(wait)));
        } else {
            centered(player, msg().text("bioma.rodape"));
        }
        player.sendMessage(msg().text("ajuda.linha"));
        plugin.effects().sounds().play(player, Sound.CLICK, 0.4f, 1.6f);
    }

    private static void centered(Player player, String text) {
        for (String row : ChatCenter.wrapWords(text, ChatCenter.LIMIT - 24)) {
            player.sendMessage(ChatCenter.center(row));
        }
    }

    private BaseComponent[] row(Player player, Island island, BiomeBook.Option option, boolean owner, long wait) {
        State state = state(island, option, player.getInventory());
        String left = msg().text(switch (state) {
            case CURRENT -> "bioma.linha-atual";
            case LOCKED -> "bioma.linha-trancada";
            default -> "bioma.linha";
        }, "nome", option.name());
        String right = switch (state) {
            case CURRENT -> msg().text("bioma.estado-atual");
            case LOCKED -> msg().text("bioma.estado-trancado", "etapa", String.valueOf(option.stage()));
            case MISSING -> msg().text("bioma.estado-faltando");
            default -> msg().text(owner && wait == 0 ? "bioma.estado-escolher" : "bioma.estado-livre");
        };
        int leftEnd = ROW_LEFT + ChatCenter.width(left);
        String line = ChatCenter.padTo(0, ROW_LEFT) + left + Text.SECTION + "r"
            + ChatCenter.padTo(leftEnd, ROW_RIGHT - ChatCenter.width(right)) + right;
        StringBuilder hover = new StringBuilder(msg().text("bioma.dica-titulo", "nome", option.name()));
        if (!option.description().isEmpty()) {
            hover.append('\n').append(msg().text("bioma.dica-descricao", "descricao", option.description()));
        }
        if (!option.cost().isEmpty()) {
            hover.append('\n').append('\n').append(msg().text("bioma.dica-custo"));
            for (MissionBook.Amount amount : option.cost()) {
                int have = count(player.getInventory(), amount);
                hover.append('\n').append(msg().text(have >= amount.amount() ? "missoes.item-ok" : "missoes.item-falta",
                    "quantidade", String.valueOf(amount.amount()), "item", plugin.missions().itemName(amount.item()),
                    "tem", String.valueOf(Math.min(have, amount.amount()))));
            }
        }
        hover.append('\n').append('\n').append(switch (state) {
            case CURRENT -> msg().text("bioma.dica-atual");
            case LOCKED -> msg().text("bioma.dica-trancado", "etapa", String.valueOf(option.stage()));
            case MISSING -> msg().text("bioma.dica-faltando");
            default -> !owner ? msg().text("bioma.dica-so-dono", "dono", island.ownerName())
                : wait > 0 ? msg().text("bioma.dica-espera", "tempo", plugin.challenges().duration(wait))
                : msg().text("bioma.dica-clique");
        });
        String command = state == State.OPEN && owner ? "/ilha bioma " + option.id() : "/ilha bioma";
        return Components.button(line, hover.toString(), command, true);
    }

    // ---------------------------------------------------------------- choosing

    public void choose(Player player, String id) {
        Island island = plugin.missions().islandFor(player);
        if (island == null) {
            msg().chat(player, "geral.sem-ilha");
            plugin.effects().error(player);
            return;
        }
        if (!island.isOwner(player.getUniqueId())) {
            msg().chat(player, "bioma.so-dono", "dono", island.ownerName());
            plugin.effects().error(player);
            return;
        }
        BiomeBook.Option option = book().option(id.toLowerCase(Locale.ROOT));
        if (option == null) {
            msg().chat(player, "bioma.nao-existe", "bioma", id);
            plugin.effects().error(player);
            return;
        }
        PlayerInventory inventory = player.getInventory();
        switch (state(island, option, inventory)) {
            case CURRENT -> {
                msg().chat(player, "bioma.ja-e", "nome", option.name());
                return;
            }
            case LOCKED -> {
                msg().chat(player, "bioma.trancado", "nome", option.name(), "etapa", String.valueOf(option.stage()));
                plugin.effects().error(player);
                return;
            }
            case MISSING -> {
                msg().chat(player, "bioma.faltam", "nome", option.name());
                for (MissionBook.Amount amount : option.cost()) {
                    int have = count(inventory, amount);
                    if (have < amount.amount()) {
                        player.sendMessage(msg().text("missoes.falta-item", "quantidade",
                            String.valueOf(amount.amount() - have), "item", plugin.missions().itemName(amount.item())));
                    }
                }
                plugin.effects().error(player);
                return;
            }
            default -> {
                // OPEN: carry on.
            }
        }
        long wait = cooldownLeft(island);
        if (wait > 0) {
            msg().chat(player, "bioma.espera", "tempo", plugin.challenges().duration(wait));
            plugin.effects().error(player);
            return;
        }
        for (MissionBook.Amount amount : option.cost()) {
            MissionService.take(inventory, amount.item(), amount.amount());
        }
        island.setBiome(option.biome().name(), System.currentTimeMillis());
        plugin.storage().save(island);
        int chunks = apply(island);
        plugin.getLogger().info(player.getName() + " mudou o bioma da ilha #" + island.index() + " para "
            + option.biome().name() + " (" + chunks + " chunk(s) carregado(s) agora, o resto ao carregar).");
        for (UUID member : island.teamWithOwner()) {
            Player online = Bukkit.getPlayer(member);
            if (online == null) {
                continue;
            }
            if (online.equals(player)) {
                msg().chat(online, "bioma.mudou", "nome", option.name());
            } else {
                msg().chat(online, "bioma.mudou-time", "jogador", player.getName(), "nome", option.name());
            }
            if (plugin.isIslandWorld(online.getWorld()) && island.contains(plugin.grid().radius(),
                online.getLocation().getBlockX(), online.getLocation().getBlockZ())) {
                plugin.hud().title(online, msg().text("bioma.titulo-tela", "nome", option.name()),
                    msg().text("bioma.subtitulo-tela"), 10, 50, 20);
                plugin.effects().biomeChanged(online, option.color());
            }
        }
    }

    /**
     * Changes the loaded chunks of the island's square, a few per tick, and sends them again. Returns how many are
     * loaded now; the others change when they load.
     */
    int apply(Island island) {
        Biome biome = chosen(island);
        World world = plugin.islandWorld().world();
        if (biome == null || world == null) {
            return 0;
        }
        int radius = plugin.grid().radius();
        List<int[]> chunks = new ArrayList<>();
        for (int cx = (island.centerX() - radius) >> 4; cx <= (island.centerX() + radius) >> 4; cx++) {
            for (int cz = (island.centerZ() - radius) >> 4; cz <= (island.centerZ() + radius) >> 4; cz++) {
                if (world.isChunkLoaded(cx, cz)) {
                    chunks.add(new int[] {cx, cz});
                }
            }
        }
        new BukkitRunnable() {
            private int next;

            @Override
            public void run() {
                for (int i = 0; i < CHUNKS_PER_TICK && next < chunks.size(); i++) {
                    int[] c = chunks.get(next++); // Moved on first: a chunk that fails is never tried again.
                    if (world.isChunkLoaded(c[0], c[1])
                        && paint(world, world.getChunkAt(c[0], c[1]), island, biome, radius)) {
                        world.refreshChunk(c[0], c[1]);
                    }
                }
                if (next >= chunks.size()) {
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0, 1);
        return chunks.size();
    }

    /**
     * Sets the biome on the chunk's columns inside the island's square ({@link ChunkBiomes}, which EndlessIDs allows);
     * true if any changed. An error is logged once per island and chunk and reads as "nothing changed".
     */
    private boolean paint(World world, Chunk chunk, Island island, Biome biome, int radius) {
        int cx = chunk.getX();
        int cz = chunk.getZ();
        int minX = Math.max(cx << 4, island.centerX() - radius);
        int maxX = Math.min((cx << 4) + 15, island.centerX() + radius);
        int minZ = Math.max(cz << 4, island.centerZ() - radius);
        int maxZ = Math.min((cz << 4) + 15, island.centerZ() + radius);
        if (minX > maxX || minZ > maxZ) {
            return false;
        }
        try {
            return ChunkBiomes.paint(world, chunk, minX, maxX, minZ, maxZ, biome, plugin.getLogger());
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (failed.add(island.id() + "@" + cx + "," + cz)) {
                plugin.getLogger().log(Level.WARNING, "Erro ao mudar o bioma do chunk " + cx + "," + cz
                    + " da ilha #" + island.index() + "; ele fica como está.", e);
            }
            return false;
        }
    }

    /** A chunk of an island with its own biome loads (or is generated): give it that biome before players see it. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        World world = event.getWorld();
        if (!plugin.islandWorld().is(world)) {
            return;
        }
        Chunk chunk = event.getChunk();
        int x = chunk.getX() << 4;
        int z = chunk.getZ() << 4;
        // Island squares are wider than a chunk, so one that overlaps it covers one of its corners.
        Set<Island> islands = new LinkedHashSet<>();
        for (int[] corner : new int[][] {{x, z}, {x + 15, z}, {x, z + 15}, {x + 15, z + 15}}) {
            Island island = plugin.registry().at(plugin.grid(), corner[0], corner[1]);
            if (island != null && chosen(island) != null) {
                islands.add(island);
            }
        }
        if (islands.isEmpty()) {
            return;
        }
        int radius = plugin.grid().radius();
        for (Island island : islands) {
            Biome biome = chosen(island);
            paint(world, chunk, island, biome, radius);
            if (!failed.contains(island.id() + "@" + chunk.getX() + "," + chunk.getZ())
                && world.getBiome(Math.max(x, island.centerX() - radius), Math.max(z, island.centerZ() - radius))
                != biome) {
                // Not in the world's chunk list yet: try again next tick and send it again.
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (world.isChunkLoaded(chunk.getX(), chunk.getZ())
                        && paint(world, world.getChunkAt(chunk.getX(), chunk.getZ()), island, biome, radius)) {
                        world.refreshChunk(chunk.getX(), chunk.getZ());
                    }
                });
            }
        }
    }

    /** The ids a player may type after {@code /ilha bioma}. */
    public List<String> ids() {
        List<String> out = new ArrayList<>();
        for (BiomeBook.Option option : book().options()) {
            out.add(option.id());
        }
        return out;
    }
}
