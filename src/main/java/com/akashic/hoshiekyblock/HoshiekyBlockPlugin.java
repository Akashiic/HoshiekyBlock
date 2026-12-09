package com.akashic.hoshiekyblock;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.stream.Stream;

import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import com.akashic.hoshiekyblock.blueprint.BlueprintLoader;
import com.akashic.hoshiekyblock.blueprint.ResolvedBlueprint;
import com.akashic.hoshiekyblock.command.AdminCommand;
import com.akashic.hoshiekyblock.command.IslandCommand;
import com.akashic.hoshiekyblock.config.ConfigUpgrade;
import com.akashic.hoshiekyblock.config.Messages;
import com.akashic.hoshiekyblock.config.Settings;
import com.akashic.hoshiekyblock.fx.Effects;
import com.akashic.hoshiekyblock.fx.Holograms;
import com.akashic.hoshiekyblock.fx.Hud;
import com.akashic.hoshiekyblock.fx.Particles;
import com.akashic.hoshiekyblock.fx.Sounds;
import com.akashic.hoshiekyblock.grid.IslandGrid;
import com.akashic.hoshiekyblock.invite.InviteManager;
import com.akashic.hoshiekyblock.island.DimensionService;
import com.akashic.hoshiekyblock.island.Island;
import com.akashic.hoshiekyblock.island.IslandCodec;
import com.akashic.hoshiekyblock.island.IslandEraser;
import com.akashic.hoshiekyblock.island.IslandRegistry;
import com.akashic.hoshiekyblock.island.IslandService;
import com.akashic.hoshiekyblock.island.IslandStorage;
import com.akashic.hoshiekyblock.island.VisitService;
import com.akashic.hoshiekyblock.listener.CraftLockListener;
import com.akashic.hoshiekyblock.listener.GeneratorListener;
import com.akashic.hoshiekyblock.listener.ObsidianListener;
import com.akashic.hoshiekyblock.listener.PlayerListener;
import com.akashic.hoshiekyblock.listener.PortalListener;
import com.akashic.hoshiekyblock.listener.ProtectionListener;
import com.akashic.hoshiekyblock.listener.VisitGuard;
import com.akashic.hoshiekyblock.mission.MissionBook;
import com.akashic.hoshiekyblock.mission.MissionService;
import com.akashic.hoshiekyblock.teleport.TeleportService;
import com.akashic.hoshiekyblock.world.Dimension;
import com.akashic.hoshiekyblock.world.EndPortals;
import com.akashic.hoshiekyblock.world.IslandWorld;
import com.akashic.hoshiekyblock.world.VoidGenerator;

/**
 * HoshiekyBlock: SkyBlock for Crucible 1.7.10. Wires the pieces together and owns what {@code /hoshiekyblock
 * recarregar} can swap (settings, messages, model, effects); the world and the grid stay fixed while the server runs.
 */
public final class HoshiekyBlockPlugin extends JavaPlugin {

    /** The generator id for Multiverse ({@code -g HoshiekyBlock}) and {@code bukkit.yml}. */
    public static final String GENERATOR_ID = "HoshiekyBlock";

    private Settings settings;
    private Messages messages;
    private ResolvedBlueprint blueprint;
    private Hud hud;
    private Effects effects;
    private IslandGrid grid;
    private IslandWorld islandWorld;
    private com.akashic.hoshiekyblock.world.ModWorldGen modWorldGen;
    private IslandRegistry registry;
    private IslandStorage storage;
    private IslandEraser eraser;
    private TeleportService teleports;
    private InviteManager invites;
    private IslandService islands;
    private VisitService visits;
    private Holograms holograms;
    private ObsidianListener obsidian;
    private MissionBook missionBook = MissionBook.empty();
    private com.akashic.hoshiekyblock.level.LevelTable levelTable = com.akashic.hoshiekyblock.level.LevelTable.empty();
    private com.akashic.hoshiekyblock.level.IslandLevels levels;
    private com.akashic.hoshiekyblock.level.LevelPanels levelPanels;
    private MissionService missions;
    private com.akashic.hoshiekyblock.mission.ChallengeBook challengeBook =
        com.akashic.hoshiekyblock.mission.ChallengeBook.empty();
    private com.akashic.hoshiekyblock.mission.ChallengeService challenges;
    private com.akashic.hoshiekyblock.biome.BiomeBook biomeBook = com.akashic.hoshiekyblock.biome.BiomeBook.empty();
    private com.akashic.hoshiekyblock.biome.BiomeService biomes;
    private final EnumMap<Dimension, IslandWorld> dimensionWorlds = new EnumMap<>(Dimension.class);
    private final EnumMap<Dimension, ResolvedBlueprint> dimensionBlueprints = new EnumMap<>(Dimension.class);
    private DimensionService dimensions;
    private PortalListener portals;

    /**
     * MirrorProgress keeps one inventory per group of worlds. Its default config names only the island world, so the
     * islands' Nether and End fall in the main group: crossing a portal swaps the player's inventory for their
     * main-world one (the mission items seem gone) and what they gather there goes to the main world. Asked through
     * its own resolver (by reflection: it is optional), so globs and the default group count exactly as it sees them.
     */
    private void warnAboutMirrorProgress() {
        Plugin mirror = getServer().getPluginManager().getPlugin("MirrorProgress");
        if (mirror == null || !mirror.isEnabled() || dimensionWorlds.isEmpty()) {
            return;
        }
        try {
            Object settings = mirror.getClass().getMethod("settings").invoke(mirror);
            Object groups = settings.getClass().getField("groups").get(settings);
            java.lang.reflect.Method groupOf = groups.getClass().getMethod("groupOf", String.class);
            String home = mirrorGroup(groupOf, groups, islandWorld.name());
            List<String> apart = new ArrayList<>();
            for (IslandWorld world : dimensionWorlds.values()) {
                if (!java.util.Objects.equals(home, mirrorGroup(groupOf, groups, world.name()))) {
                    apart.add(world.name());
                }
            }
            if (!apart.isEmpty()) {
                getLogger().warning("O MirrorProgress põe " + String.join(", ", apart) + " num grupo diferente do"
                    + " mundo das ilhas (" + home + "): quem passa pelo portal da ilha recebe o inventário do outro"
                    + " grupo (os itens das missões parecem sumir). No plugins/MirrorProgress/config.yml, ponha \""
                    + islandWorld.name() + "/*\" nos mundos do grupo " + home + " e use /mp recarregar.");
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            getLogger().fine("Não deu para conferir os grupos do MirrorProgress: " + e);
        }
    }

    /** {@code %ilha_...%} placeholders for TAB and the like, when PlaceholderAPI is on the server. */
    private void hookPlaceholders() {
        Plugin papi = getServer().getPluginManager().getPlugin("PlaceholderAPI");
        if (papi == null || !papi.isEnabled()) {
            return;
        }
        try {
            if (com.akashic.hoshiekyblock.hook.IslandPlaceholders.register(this)) {
                getLogger().info("Placeholders %ilha_...% registrados no PlaceholderAPI.");
            }
        } catch (LinkageError | RuntimeException e) {
            getLogger().warning("Não deu para registrar os placeholders no PlaceholderAPI: " + e);
        }
    }

    private static String mirrorGroup(java.lang.reflect.Method groupOf, Object groups, String world)
        throws ReflectiveOperationException {
        Object group = groupOf.invoke(groups, world);
        return group == null ? null : (String) group.getClass().getMethod("id").invoke(group);
    }

    @Override
    public void onEnable() {
        try {
            start();
        } catch (Exception | LinkageError e) {
            getLogger().log(Level.SEVERE, "O HoshiekyBlock não pôde iniciar: " + e.getMessage()
                + " (o plugin foi desligado; as ilhas gravadas não foram tocadas)", e);
            if (storage != null) {
                storage.close();
                storage = null;
            }
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    private void start() throws IOException {
        saveDefault("config.yml");
        saveDefault("mensagens.yml");
        upgradeFiles();
        saveDefault("modelos/padrao.yml");
        saveDefault("modelos/nether.yml");
        saveDefault("modelos/end.yml");
        saveDefault("missoes.yml");
        saveDefault("niveis.yml");
        saveDefault("desafios.yml");
        saveDefault("biomas.yml");

        List<String> problems = new ArrayList<>();
        settings = readSettings(problems);
        messages = readMessages(problems);
        missionBook = readMissions(problems);
        challengeBook = readChallenges(problems);
        biomeBook = readBiomes(problems);
        levelTable = readLevels(problems);

        Path data = getDataFolder().toPath();
        registry = new IslandRegistry();
        storage = new IslandStorage(data.resolve("dados").resolve("ilhas"), getLogger());
        IslandStorage.Loaded loaded = storage.loadAll(legacyGrid(data.resolve("dados").resolve("grade.yml")));
        for (Island island : loaded.islands()) {
            try {
                registry.add(island);
            } catch (IllegalStateException e) {
                getLogger().severe("Ilha " + island.id() + " de " + island.ownerName() + " ignorada: "
                    + e.getMessage());
            }
        }
        if (!loaded.upgraded().isEmpty()) {
            int promoted = promoteOldMembers(loaded.upgraded());
            for (IslandCodec.Decoded decoded : loaded.upgraded()) {
                if (registry.byId(decoded.island().id()) != null) {
                    storage.save(decoded.island());
                }
            }
            getLogger().info(loaded.upgraded().size() + " ilha(s) passaram para o formato novo (centro gravado em cada"
                + " ilha; a distância nova vale para as próximas)" + (promoted > 0 ? "; " + promoted
                + " membro(s) entraram no time da ilha em que estavam" : "") + ".");
        }
        List<Island> unfinished = new ArrayList<>();
        for (IslandStorage.Deleted deleted : storage.loadDeleted()) {
            registry.reserveIndex(deleted.island().index());
            if (!deleted.cleared()) {
                unfinished.add(deleted.island());
            }
        }
        grid = layout(settings, problems);

        // Before the worlds load: mods' world generators would build terrain and structures in their new chunks.
        String worldName = settings.worldName();
        modWorldGen = new com.akashic.hoshiekyblock.world.ModWorldGen(getLogger(),
            name -> name.equals(worldName) || name.startsWith(worldName + "/dimensions/"));
        int wrapped = modWorldGen.install();
        if (wrapped > 0) {
            getLogger().info("Geração de terreno dos mods desligada nos mundos das ilhas (" + wrapped + " geradores).");
        }
        // Mods that register a generator later are caught here.
        getServer().getScheduler().runTaskTimer(this, modWorldGen::install, 20L, 1200L);
        islandWorld = new IslandWorld(this, settings.worldName(), settings.biome(), grid.height());
        islandWorld.load(grid.height());
        for (Dimension dimension : Dimension.values()) {
            if (settings.dimensions().of(dimension).enabled()) {
                IslandWorld world = new IslandWorld(this, settings.worldName(), dimension, grid.height());
                world.load(grid.height());
                dimensionWorlds.put(dimension, world);
                if (world.created()) {
                    forgetPieces(dimension, world.name());
                }
            }
        }

        blueprint = BlueprintLoader.load(data.resolve("modelos"), settings.blueprint(), grid.radius(),
            grid.height(), islandWorld.world().getMaxHeight(), getLogger());
        loadDimensionBlueprints();

        buildEffects();
        teleports = new TeleportService(this);
        invites = new InviteManager(this);
        islands = new IslandService(this);
        visits = new VisitService(this);
        missions = new MissionService(this);
        challenges = new com.akashic.hoshiekyblock.mission.ChallengeService(this);
        biomes = new com.akashic.hoshiekyblock.biome.BiomeService(this);
        dimensions = new DimensionService(this);
        eraser = new IslandEraser(this);
        levels = new com.akashic.hoshiekyblock.level.IslandLevels(this);
        levelPanels = new com.akashic.hoshiekyblock.level.LevelPanels(this);
        levels.scheduleRefresh();
        for (Island island : unfinished) {
            eraser.erase(island);
        }
        if (!unfinished.isEmpty()) {
            getLogger().info("Continuando a apagar " + unfinished.size() + " ilha(s).");
        }

        register("ilha", new IslandCommand(this));
        register("hoshiekyblock", new AdminCommand(this));
        ProtectionListener protection = new ProtectionListener(this);
        getServer().getPluginManager().registerEvents(protection, this);
        getServer().getPluginManager().registerEvents(new PlayerListener(this, protection), this);
        getServer().getPluginManager().registerEvents(new VisitGuard(this), this);
        obsidian = new ObsidianListener(this);
        getServer().getPluginManager().registerEvents(obsidian, this);
        getServer().getPluginManager().registerEvents(new GeneratorListener(this), this);
        getServer().getPluginManager().registerEvents(new CraftLockListener(this), this);
        getServer().getPluginManager().registerEvents(missions.tracker(), this);
        getServer().getPluginManager().registerEvents(biomes, this);
        missions.tracker().start();
        portals = new PortalListener(this);
        getServer().getPluginManager().registerEvents(portals, this);
        portals.start();

        // Multiverse enables after this plugin (loadbefore); register the world once every plugin is up.
        if (settings.registerInMultiverse()) {
            getServer().getScheduler().runTask(this, () -> {
                islandWorld.registerInMultiverse(GENERATOR_ID);
                for (IslandWorld world : dimensionWorlds.values()) {
                    world.registerInMultiverse(GENERATOR_ID);
                }
            });
        }
        getServer().getScheduler().runTask(this, this::warnAboutGriefPrevention);
        getServer().getScheduler().runTask(this, this::warnAboutMirrorProgress);
        getServer().getScheduler().runTask(this, this::hookPlaceholders);

        for (String problem : problems) {
            getLogger().warning(problem);
        }
        getLogger().info("Ativo: " + registry.size() + " ilha(s) no mundo '" + islandWorld.name() + "' (distância "
            + grid.spacing() + ", raio " + grid.radius() + ", altura " + grid.height() + "); partículas: "
            + effects.particles().engineName() + "; HUD: " + (hud.nativeHud() ? "NecroTempus" : "chat")
            + "; Java " + Runtime.version().feature() + ".");
        if (!dimensionWorlds.isEmpty()) {
            getLogger().info("Dimensões: " + String.join(", ", dimensionWorlds.values().stream().map(IslandWorld::name)
                .toList()) + (dimensionWorlds.containsKey(Dimension.END) && !EndPortals.available()
                ? " (aviso: este servidor apaga portais do End fora do mundo principal)" : "") + ".");
        }
    }

    /**
     * The grid format-1 island files were laid on: what {@code dados/grade.yml} kept (0.2.0 and older wrote it),
     * else the config.
     */
    private IslandCodec.Legacy legacyGrid(Path file) {
        if (Files.isRegularFile(file)) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
            if (yaml.getInt("distancia") > 0) {
                return new IslandCodec.Legacy(yaml.getInt("distancia"), yaml.getInt("altura", settings.islandHeight()));
            }
        }
        return new IslandCodec.Legacy(settings.islandSpacing(), settings.islandHeight());
    }

    /**
     * Members of 0.2.0 islands became helpers. One who belonged to a single island and owns none was clearly playing
     * there: they join its team, as before (missions were shared).
     */
    private int promoteOldMembers(List<IslandCodec.Decoded> upgraded) {
        Map<UUID, Integer> count = new HashMap<>();
        for (IslandCodec.Decoded decoded : upgraded) {
            for (UUID member : decoded.oldMembers()) {
                count.merge(member, 1, Integer::sum);
            }
        }
        int promoted = 0;
        for (IslandCodec.Decoded decoded : upgraded) {
            Island island = decoded.island();
            if (registry.byId(island.id()) == null) {
                continue;
            }
            for (UUID member : decoded.oldMembers()) {
                if (count.get(member) == 1 && registry.main(member) == null) {
                    registry.addTeam(island, member, island.nameOf(member));
                    promoted++;
                }
            }
        }
        return promoted;
    }

    /**
     * The layout for new islands, from the config. The protection radius is shared by every island, so it is cut
     * down (with a warning) if existing islands are too close together for it.
     */
    private IslandGrid layout(Settings settings, List<String> problems) {
        int radius = settings.protectionRadius();
        int need = 2 * radius + 1 + IslandGrid.MIN_GAP;
        int closest = registry.closestPair(need);
        if (closest < need) {
            int fit = Math.max(IslandGrid.MIN_RADIUS, (closest - 1 - IslandGrid.MIN_GAP) / 2);
            problems.add("ilhas.raio-protecao=" + radius + " não cabe entre ilhas que já existem (há ilhas a "
                + closest + " blocos uma da outra); usando " + fit + ".");
            radius = fit;
        }
        return new IslandGrid(settings.islandSpacing(), radius, settings.islandHeight());
    }

    /**
     * A dimension world that had to be created (first run, or the owner deleted its folder) holds none of the islands'
     * pieces: they are marked as not built, so the next visit builds them again instead of landing in the void.
     */
    private void forgetPieces(Dimension dimension, String worldName) {
        int count = 0;
        for (Island island : registry.all()) {
            if (island.built(dimension)) {
                island.unmarkBuilt(dimension);
                storage.save(island);
                count++;
            }
        }
        if (count > 0) {
            getLogger().info("O mundo '" + worldName + "' foi criado do zero (a pasta dele não existia): as partes de "
                + count + " ilha(s) lá serão construídas de novo na próxima visita.");
        }
    }

    /** The model of each dimension that is on; a broken or missing one falls back to the one in the jar. */
    private void loadDimensionBlueprints() {
        dimensionBlueprints.clear();
        for (Map.Entry<Dimension, IslandWorld> entry : dimensionWorlds.entrySet()) {
            Dimension dimension = entry.getKey();
            dimensionBlueprints.put(dimension, BlueprintLoader.load(getDataFolder().toPath().resolve("modelos"),
                settings.dimensions().of(dimension).blueprint(), dimension.key(), grid.radius(), grid.height(),
                entry.getValue().world().getMaxHeight(), getLogger()));
        }
    }

    /**
     * GriefPreventionPlus refuses saplings placed "in the sky" outside claims ({@code LimitSkyTrees}), which on an
     * island is every sapling: it disappears and goes back to the inventory. Claims make no sense on islands (this
     * plugin protects them), so the island world and its dimensions belong in its {@code Claims.DisabledWorlds}.
     */
    private void warnAboutGriefPrevention() {
        Plugin gpp = getServer().getPluginManager().getPlugin("GriefPreventionPlus");
        if (gpp == null || !gpp.isEnabled()) {
            return;
        }
        Path file = getDataFolder().toPath().getParent().resolve("GriefPreventionData").resolve("config.yml");
        if (!Files.isRegularFile(file)) {
            return;
        }
        List<String> disabled = YamlConfiguration.loadConfiguration(file.toFile())
            .getStringList("GriefPrevention.Claims.DisabledWorlds");
        List<String> missing = new ArrayList<>();
        if (!disabled.contains(islandWorld.name())) {
            missing.add(islandWorld.name());
        }
        for (IslandWorld world : dimensionWorlds.values()) {
            if (!disabled.contains(world.name())) {
                missing.add(world.name());
            }
        }
        if (!missing.isEmpty()) {
            getLogger().warning("O GriefPreventionPlus está ativo em " + String.join(", ", missing) + ": ele apaga as"
                + " mudas plantadas nas ilhas (LimitSkyTrees) e manda mensagens de terreno. Ponha esses mundos em"
                + " GriefPrevention.Claims.DisabledWorlds no plugins/GriefPreventionData/config.yml e reinicie.");
        }
    }

    @Override
    public void onDisable() {
        if (modWorldGen != null) {
            modWorldGen.uninstall();
        }
        if (obsidian != null) {
            obsidian.shutdown();
        }
        if (portals != null) {
            portals.shutdown();
        }
        if (dimensions != null) {
            dimensions.shutdown();
        }
        if (eraser != null) {
            eraser.shutdown();
        }
        if (levels != null) {
            levels.shutdown();
        }
        if (islands != null) {
            islands.shutdown();
        }
        if (teleports != null) {
            teleports.shutdown();
        }
        if (invites != null) {
            invites.clear();
        }
        if (storage != null) {
            storage.close();
        }
    }

    /**
     * Reloads settings, messages, model and effects. World, grid and storage keep running; settings that only take
     * effect on restart are reported.
     */
    public List<String> reload() {
        List<String> problems = new ArrayList<>();
        upgradeFiles();
        reloadConfig();
        Settings fresh = readSettings(problems);
        if (!fresh.worldName().equals(settings.worldName())) {
            problems.add("mundo.nome só muda ao reiniciar.");
        }
        IslandGrid fresher = layout(fresh, problems);
        if (fresher.radius() != grid.radius()) {
            problems.add("ilhas.raio-protecao só muda ao reiniciar.");
        }
        // Spacing and height only place new islands: they apply now.
        try {
            grid = new IslandGrid(fresher.spacing(), grid.radius(), fresher.height());
        } catch (IllegalArgumentException e) {
            problems.add(e.getMessage() + " (mantendo a distância " + grid.spacing() + ")");
        }
        for (Dimension dimension : Dimension.values()) {
            if (fresh.dimensions().of(dimension).enabled() != dimensionWorlds.containsKey(dimension)) {
                problems.add("dimensoes." + dimension.key() + ".ativo só muda ao reiniciar.");
            }
        }
        settings = fresh;
        messages = readMessages(problems);
        missionBook = readMissions(problems);
        challengeBook = readChallenges(problems);
        biomeBook = readBiomes(problems);
        levelTable = readLevels(problems);
        levels.scheduleRefresh();
        blueprint = BlueprintLoader.load(getDataFolder().toPath().resolve("modelos"), settings.blueprint(),
            grid.radius(), grid.height(), islandWorld.world().getMaxHeight(), getLogger());
        loadDimensionBlueprints();
        buildEffects();
        for (String problem : problems) {
            getLogger().warning(problem);
        }
        return problems;
    }

    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        for (IslandWorld world : dimensionWorlds.values()) {
            if (world.name().equals(worldName)) {
                return world.generator();
            }
        }
        for (Dimension dimension : Dimension.values()) {
            if (worldName.endsWith(dimension.worldName(""))) {
                return new VoidGenerator(dimension.biome(), islandWorld != null ? grid.height() : 100);
            }
        }
        if (islandWorld != null) {
            return islandWorld.generator();
        }
        // Asked before onEnable (a world listed in bukkit.yml): a plain void with the default height.
        return new VoidGenerator(Biome.PLAINS, 100);
    }

    /** The island world or one of its dimensions. */
    public boolean isIslandWorld(World world) {
        if (world == null || islandWorld == null) {
            return false;
        }
        if (islandWorld.is(world)) {
            return true;
        }
        for (IslandWorld dimension : dimensionWorlds.values()) {
            if (dimension.is(world)) {
                return true;
            }
        }
        return false;
    }

    /** Which dimension of the islands {@code world} is; {@code null} for the island world and any other world. */
    public Dimension dimensionOf(World world) {
        for (Map.Entry<Dimension, IslandWorld> entry : dimensionWorlds.entrySet()) {
            if (entry.getValue().is(world)) {
                return entry.getKey();
            }
        }
        return null;
    }

    /** The world of a dimension of the islands; {@code null} when it is off. */
    public IslandWorld dimensionWorld(Dimension dimension) {
        return dimensionWorlds.get(dimension);
    }

    /** The model of a dimension's islands; {@code null} when it is off. */
    public ResolvedBlueprint dimensionBlueprint(Dimension dimension) {
        return dimensionBlueprints.get(dimension);
    }

    public DimensionService dimensions() {
        return dimensions;
    }

    private void buildEffects() {
        Settings.Effects fx = settings.effects();
        hud = new Hud(getLogger(), fx, necroTempusPresent());
        effects = new Effects(this, new Particles(getLogger(), fx.particles(), fx.kunftig()), new Sounds(fx.sounds()));
        holograms = new Holograms(getLogger(), settings.obsidian().hologram());
    }

    /**
     * Whether the NecroTempus mod is on the server. It registers its Bukkit side only after the plugins enable, so
     * its API classes are checked instead of the plugin list.
     */
    private static boolean necroTempusPresent() {
        try {
            Class.forName("io.github.cruciblemc.necrotempus.api.title.TitleManager", false,
                HoshiekyBlockPlugin.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    private Settings readSettings(List<String> problems) {
        Settings read = Settings.read(getConfig());
        problems.addAll(read.warnings());
        return read;
    }

    private Messages readMessages(List<String> problems) {
        YamlConfiguration defaults = new YamlConfiguration();
        try (InputStream in = getResource("mensagens.yml")) {
            if (in == null) {
                throw new IllegalStateException("mensagens.yml ausente do jar");
            }
            defaults.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException e) {
            throw new IllegalStateException("mensagens.yml do jar ilegível", e);
        }
        YamlConfiguration file = new YamlConfiguration();
        Path path = getDataFolder().toPath().resolve("mensagens.yml");
        try {
            file.loadFromString(Files.readString(path, StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException e) {
            problems.add("mensagens.yml ilegível (" + e.getMessage() + "); usando as mensagens padrão.");
            file = defaults;
        }
        return new Messages(file, defaults, getLogger());
    }

    /** {@code niveis.yml}; a file that cannot be read leaves every block worth 1 and is reported. */
    private com.akashic.hoshiekyblock.level.LevelTable readLevels(List<String> problems) {
        Path path = getDataFolder().toPath().resolve("niveis.yml");
        YamlConfiguration file = new YamlConfiguration();
        try {
            file.loadFromString(Files.readString(path, StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException e) {
            problems.add("niveis.yml ilegível (" + e.getMessage() + "); todo bloco vale 1 até ser corrigido.");
            return com.akashic.hoshiekyblock.level.LevelTable.empty();
        }
        return com.akashic.hoshiekyblock.level.LevelTable.read(file, problems);
    }

    /** {@code biomas.yml}; a file that cannot be read leaves no biomes to pick and is reported. */
    private com.akashic.hoshiekyblock.biome.BiomeBook readBiomes(List<String> problems) {
        Path path = getDataFolder().toPath().resolve("biomas.yml");
        YamlConfiguration file = new YamlConfiguration();
        try {
            file.loadFromString(Files.readString(path, StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException e) {
            problems.add("biomas.yml ilegível (" + e.getMessage() + "); sem biomas até ser corrigido.");
            return com.akashic.hoshiekyblock.biome.BiomeBook.empty();
        }
        return com.akashic.hoshiekyblock.biome.BiomeBook.read(file, problems);
    }

    /** {@code desafios.yml}; a file that cannot be read leaves no challenges and is reported. */
    private com.akashic.hoshiekyblock.mission.ChallengeBook readChallenges(List<String> problems) {
        Path path = getDataFolder().toPath().resolve("desafios.yml");
        YamlConfiguration file = new YamlConfiguration();
        try {
            file.loadFromString(Files.readString(path, StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException e) {
            problems.add("desafios.yml ilegível (" + e.getMessage() + "); sem desafios até ser corrigido.");
            return com.akashic.hoshiekyblock.mission.ChallengeBook.empty();
        }
        return com.akashic.hoshiekyblock.mission.ChallengeBook.read(file, problems);
    }

    /** {@code missoes.yml}; a file that cannot be read leaves no missions (and no locks) and is reported. */
    private MissionBook readMissions(List<String> problems) {
        Path path = getDataFolder().toPath().resolve("missoes.yml");
        YamlConfiguration file = new YamlConfiguration();
        try {
            file.loadFromString(Files.readString(path, StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException e) {
            problems.add("missoes.yml ilegível (" + e.getMessage() + "); sem missões até ser corrigido.");
            return MissionBook.empty();
        }
        return MissionBook.read(file, problems);
    }

    /** Brings config.yml and mensagens.yml up to the jar's layout (new options), keeping the owner's values. */
    private void upgradeFiles() {
        upgrade("config.yml", Set.of("gerador.niveis"),
            Map.of("gerador.niveis", List.of(jarText("padroes-antigos/gerador-niveis.yml"))));
        upgrade("mensagens.yml", Set.of(), Map.of());
    }

    private void upgrade(String name, Set<String> opaque, Map<String, List<String>> oldDefaults) {
        Path path = getDataFolder().toPath().resolve(name);
        try {
            String current = Files.readString(path, StandardCharsets.UTF_8);
            String jar = jarText(name);
            ConfigUpgrade.Result result = ConfigUpgrade.merge(jar, current, opaque, oldDefaults,
                oldJarTexts(name.replace(".yml", "")));
            // Same options, but the jar explains them differently now (comments): refresh the explanations too.
            boolean onlyComments = !result.changed() && !result.text().strip().equals(current.strip());
            if (!result.changed() && !onlyComments) {
                return;
            }
            // Never write a file that lost something: every value the owner had must read the same.
            YamlConfiguration before = new YamlConfiguration();
            before.loadFromString(current);
            YamlConfiguration after = new YamlConfiguration();
            after.loadFromString(result.text());
            for (String key : before.getKeys(true)) {
                boolean replaced = Stream.concat(result.added().stream(), result.updated().stream())
                    .anyMatch(a -> key.equals(a) || key.startsWith(a + "."));
                if (!before.isConfigurationSection(key) && !replaced && !Objects.equals(before.get(key), after.get(key))) {
                    getLogger().warning(name + ": não consegui atualizar sozinho para o formato novo (a opção '" + key
                        + "' mudaria). Compare com o " + name + " do jar e acrescente as opções novas: "
                        + String.join(", ", result.added()));
                    return;
                }
            }
            Path old = getDataFolder().toPath().resolve("antigos").resolve(name.replace(".yml", "")
                + "-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".yml");
            Files.createDirectories(old.getParent());
            Files.copy(path, old);
            Path temp = path.resolveSibling(name + ".novo");
            Files.writeString(temp, result.text(), StandardCharsets.UTF_8);
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            if (onlyComments) {
                getLogger().info(name + ": explicações (comentários) atualizadas para esta versão; nenhuma configuração"
                    + " mudou. O arquivo anterior está em antigos/" + old.getFileName() + ".");
                return;
            }
            List<String> added = result.added();
            String what = (added.isEmpty() ? "" : "novo: " + summary(added))
                + (added.isEmpty() || result.updated().isEmpty() ? "" : "; ")
                + (result.updated().isEmpty() ? "" : "padrão novo, onde você não tinha mudado: "
                + summary(result.updated()));
            getLogger().info(name + " atualizado para esta versão (" + what + "); o que você tinha mudado foi"
                + " mantido e o arquivo anterior está em antigos/" + old.getFileName() + ".");
        } catch (IOException | InvalidConfigurationException | RuntimeException e) {
            getLogger().log(Level.WARNING, name + ": não foi possível atualizar para o formato novo; o arquivo ficou"
                + " como estava.", e);
        }
    }

    private static String summary(List<String> keys) {
        return String.join(", ", keys.subList(0, Math.min(6, keys.size())))
            + (keys.size() > 6 ? " e mais " + (keys.size() - 6) : "");
    }

    /** The copies of {@code name}.yml older jars shipped ({@code padroes-antigos/indice.txt}). */
    private List<String> oldJarTexts(String name) {
        List<String> texts = new ArrayList<>();
        for (String line : jarText("padroes-antigos/indice.txt").split("\n")) {
            if (line.trim().startsWith(name + "/")) {
                texts.add(jarText("padroes-antigos/" + line.trim()));
            }
        }
        return texts;
    }

    private String jarText(String resource) {
        try (InputStream in = getResource(resource)) {
            if (in == null) {
                throw new IllegalStateException(resource + " ausente do jar");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(resource + " do jar ilegível", e);
        }
    }

    private void saveDefault(String resource) {
        if (!getDataFolder().toPath().resolve(resource).toFile().exists()) {
            saveResource(resource, false);
        }
    }

    private void register(String name, TabExecutor executor) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            throw new IllegalStateException("o comando /" + name + " não está no plugin.yml");
        }
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }

    public Settings settings() {
        return settings;
    }

    public Messages messages() {
        return messages;
    }

    public ResolvedBlueprint blueprint() {
        return blueprint;
    }

    public Hud hud() {
        return hud;
    }

    public Effects effects() {
        return effects;
    }

    public IslandGrid grid() {
        return grid;
    }

    public IslandWorld islandWorld() {
        return islandWorld;
    }

    public VisitService visits() {
        return visits;
    }

    public MissionBook missionBook() {
        return missionBook;
    }

    public MissionService missions() {
        return missions;
    }

    public com.akashic.hoshiekyblock.mission.ChallengeBook challengeBook() {
        return challengeBook;
    }

    public com.akashic.hoshiekyblock.mission.ChallengeService challenges() {
        return challenges;
    }

    public com.akashic.hoshiekyblock.biome.BiomeBook biomeBook() {
        return biomeBook;
    }

    public com.akashic.hoshiekyblock.biome.BiomeService biomes() {
        return biomes;
    }

    public Holograms holograms() {
        return holograms;
    }

    public IslandRegistry registry() {
        return registry;
    }

    public IslandEraser eraser() {
        return eraser;
    }

    public com.akashic.hoshiekyblock.level.LevelTable levelTable() {
        return levelTable;
    }

    public com.akashic.hoshiekyblock.level.IslandLevels levels() {
        return levels;
    }

    public com.akashic.hoshiekyblock.level.LevelPanels levelPanels() {
        return levelPanels;
    }

    public IslandStorage storage() {
        return storage;
    }

    public TeleportService teleports() {
        return teleports;
    }

    public InviteManager invites() {
        return invites;
    }

    public IslandService islands() {
        return islands;
    }
}
