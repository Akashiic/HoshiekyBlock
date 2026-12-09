package com.akashic.hoshiekyblock.island;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.akashic.hoshiekyblock.world.Dimension;

/**
 * An island: its center (fixed for life), its owner, its team and helpers, and its home point. The owner and the
 * team share the island and its progress (missions, generator); helpers ({@code /ilha adicionar}) may only build
 * there, and keep their own island. Mutated only on the server thread, through {@link IslandRegistry} so the player
 * indexes stay in step.
 */
public final class Island {

    private final UUID id;
    private final long index;
    private final int centerX;
    private final int centerY;
    private final int centerZ;
    private final long createdAt;
    private UUID owner;
    private String ownerName;
    private final Map<UUID, String> team = new LinkedHashMap<>();
    private final Map<UUID, String> helpers = new LinkedHashMap<>();
    private HomePoint home;
    private boolean locked;
    private int generatorLevel = 1;
    private long levelPoints;
    private long levelAt;
    private String biome;
    private long biomeAt;
    private final Set<String> missionsDone = new LinkedHashSet<>();
    private final Map<String, ChallengeRecord> challenges = new LinkedHashMap<>();
    private final Set<Dimension> built = EnumSet.noneOf(Dimension.class);

    public Island(UUID id, long index, int centerX, int centerY, int centerZ, UUID owner, String ownerName,
                  HomePoint home, long createdAt) {
        this.id = Objects.requireNonNull(id, "id");
        if (index < 1) {
            throw new IllegalArgumentException("o índice começa em 1: " + index);
        }
        this.index = index;
        this.centerX = centerX;
        this.centerY = centerY;
        this.centerZ = centerZ;
        this.owner = Objects.requireNonNull(owner, "owner");
        this.ownerName = Objects.requireNonNull(ownerName, "ownerName");
        this.home = Objects.requireNonNull(home, "home");
        this.createdAt = createdAt;
    }

    public UUID id() {
        return id;
    }

    /** The island's number, in order of creation (shown to staff). */
    public long index() {
        return index;
    }

    /** Block x of the island's center. */
    public int centerX() {
        return centerX;
    }

    /** Y of the island's surface. */
    public int centerY() {
        return centerY;
    }

    public int centerZ() {
        return centerZ;
    }

    /** Whether the block column lies in the island's protected square of the given radius. */
    public boolean contains(int radius, int blockX, int blockZ) {
        return Math.abs((long) blockX - centerX) <= radius && Math.abs((long) blockZ - centerZ) <= radius;
    }

    public long createdAt() {
        return createdAt;
    }

    public UUID owner() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    /** The team besides the owner (they share the island), in the order they joined, with their last known names. */
    public Map<UUID, String> team() {
        return Collections.unmodifiableMap(team);
    }

    /** Helpers: players who may build here but keep their own island and progress. */
    public Map<UUID, String> helpers() {
        return Collections.unmodifiableMap(helpers);
    }

    public HomePoint home() {
        return home;
    }

    public boolean isOwner(UUID player) {
        return owner.equals(player);
    }

    /** Owner or team: the island is theirs too, with its missions and generator. */
    public boolean inTeam(UUID player) {
        return owner.equals(player) || team.containsKey(player);
    }

    /** Owner, team or helper: may build and open things here. */
    public boolean canBuild(UUID player) {
        return inTeam(player) || helpers.containsKey(player);
    }

    /** Team and helpers, owner not counted: what {@code limite-membros} limits. */
    public int memberCount() {
        return team.size() + helpers.size();
    }

    /** Owner first, then the team: the players who share the island. */
    public List<UUID> teamWithOwner() {
        List<UUID> all = new ArrayList<>(1 + team.size());
        all.add(owner);
        all.addAll(team.keySet());
        return all;
    }

    /** Everyone who may build here: owner, team, helpers. */
    public List<UUID> everyone() {
        List<UUID> all = teamWithOwner();
        all.addAll(helpers.keySet());
        return all;
    }

    /** The team member whose last known name is {@code name}, ignoring case. */
    public UUID teamByName(String name) {
        return byName(team, name);
    }

    /** The helper whose last known name is {@code name}, ignoring case. */
    public UUID helperByName(String name) {
        return byName(helpers, name);
    }

    private static UUID byName(Map<UUID, String> players, String name) {
        for (Map.Entry<UUID, String> e : players.entrySet()) {
            if (e.getValue().equalsIgnoreCase(name)) {
                return e.getKey();
            }
        }
        return null;
    }

    /** The name we last saw for a player of the island. */
    public String nameOf(UUID player) {
        if (owner.equals(player)) {
            return ownerName;
        }
        String name = team.get(player);
        return name != null ? name : helpers.get(player);
    }

    void putTeam(UUID player, String name) {
        if (owner.equals(player)) {
            throw new IllegalArgumentException("o dono já é do time");
        }
        helpers.remove(player);
        team.put(player, name);
    }

    boolean dropTeam(UUID player) {
        return team.remove(player) != null;
    }

    void putHelper(UUID player, String name) {
        if (inTeam(player)) {
            throw new IllegalArgumentException("quem é do time não precisa ser ajudante");
        }
        helpers.put(player, name);
    }

    boolean dropHelper(UUID player) {
        return helpers.remove(player) != null;
    }

    /** Keeps the names fresh when a team player logs in under a new name. */
    public boolean rename(UUID player, String name) {
        if (owner.equals(player)) {
            if (ownerName.equals(name)) {
                return false;
            }
            ownerName = name;
            return true;
        }
        for (Map<UUID, String> group : List.of(team, helpers)) {
            if (group.containsKey(player) && !name.equals(group.get(player))) {
                group.put(player, name);
                return true;
            }
        }
        return false;
    }

    public void setHome(HomePoint home) {
        this.home = Objects.requireNonNull(home, "home");
    }

    /** Whether the island is closed to visitors ({@code /ilha trancar}). */
    public boolean locked() {
        return locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    /** Level of the island's cobblestone generator (1 at first; missions raise it). */
    public int generatorLevel() {
        return generatorLevel;
    }

    public void setGeneratorLevel(int level) {
        if (level < 1) {
            throw new IllegalArgumentException("o nível do gerador começa em 1: " + level);
        }
        this.generatorLevel = level;
    }

    /** Points of the island's last level calculation ({@code niveis.yml}); 0 before the first. */
    public long levelPoints() {
        return levelPoints;
    }

    /** When the level was last calculated (epoch millis), or 0 if never. */
    public long levelAt() {
        return levelAt;
    }

    public void setLevel(long points, long at) {
        this.levelPoints = Math.max(0, points);
        this.levelAt = Math.max(0, at);
    }

    /** The Bukkit biome the owner picked ({@code biomas.yml}), or null: the world's own. */
    public String biome() {
        return biome;
    }

    /** When the biome was last changed (epoch millis), or 0. */
    public long biomeAt() {
        return biomeAt;
    }

    public void setBiome(String biome, long at) {
        this.biome = biome == null || biome.isEmpty() ? null : biome;
        this.biomeAt = Math.max(0, at);
    }

    /** Ids of the missions the island's team has completed, in order. */
    public Set<String> missionsDone() {
        return Collections.unmodifiableSet(missionsDone);
    }

    /** Marks a mission done; false if it already was. */
    public boolean completeMission(String id) {
        return missionsDone.add(Objects.requireNonNull(id, "id"));
    }

    /** How many times the island did a repeatable challenge, and when it last did it (epoch millis). */
    public record ChallengeRecord(int times, long last) {}

    /** The challenges ({@code desafios.yml}) the island has done, by id. */
    public Map<String, ChallengeRecord> challenges() {
        return Collections.unmodifiableMap(challenges);
    }

    /** One more time for the challenge, done at {@code at}. */
    public void recordChallenge(String id, long at) {
        ChallengeRecord before = challenges.get(Objects.requireNonNull(id, "id"));
        challenges.put(id, new ChallengeRecord(before == null ? 1 : before.times() + 1, at));
    }

    /** Sets a challenge's record as read from the file. */
    public void putChallenge(String id, int times, long last) {
        if (times > 0) {
            challenges.put(Objects.requireNonNull(id, "id"), new ChallengeRecord(times, Math.max(0, last)));
        }
    }

    /** Whether the island's piece of {@code dimension} has been built (it is built on the first visit). */
    public boolean built(Dimension dimension) {
        return built.contains(dimension);
    }

    /** The dimensions already built, in order. */
    public Set<Dimension> builtDimensions() {
        return Collections.unmodifiableSet(built);
    }

    public void markBuilt(Dimension dimension) {
        built.add(Objects.requireNonNull(dimension, "dimension"));
    }

    /** The piece is gone (its world was deleted): it is built again on the next visit. */
    public void unmarkBuilt(Dimension dimension) {
        built.remove(dimension);
    }

    /** The team member becomes the owner; the old owner stays on in the team. */
    void transferTo(UUID newOwner) {
        String newName = team.remove(newOwner);
        if (newName == null) {
            throw new IllegalArgumentException("só quem é do time pode receber a ilha");
        }
        team.put(owner, ownerName);
        owner = newOwner;
        ownerName = newName;
    }
}
