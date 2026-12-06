package com.akashic.hoshiekyblock.island;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.akashic.hoshiekyblock.grid.GridPosition;
import com.akashic.hoshiekyblock.grid.SpiralGrid;
import com.akashic.hoshiekyblock.world.Dimension;

/**
 * An island: its place on the grid (fixed for life), its owner and members, and its home point. Mutated only on the
 * server thread, through {@link IslandRegistry} so the player index stays in step.
 */
public final class Island {

    private final UUID id;
    private final long index;
    private final GridPosition cell;
    private final long createdAt;
    private UUID owner;
    private String ownerName;
    private final Map<UUID, String> members = new LinkedHashMap<>();
    private HomePoint home;
    private boolean locked;
    private int generatorLevel = 1;
    private final Set<String> missionsDone = new LinkedHashSet<>();
    private final Set<Dimension> built = EnumSet.noneOf(Dimension.class);

    public Island(UUID id, long index, UUID owner, String ownerName, HomePoint home, long createdAt) {
        this.id = Objects.requireNonNull(id, "id");
        if (index < 1) {
            throw new IllegalArgumentException("o índice 0 é reservado ao spawn do mundo: " + index);
        }
        this.index = index;
        this.cell = SpiralGrid.position(index);
        this.owner = Objects.requireNonNull(owner, "owner");
        this.ownerName = Objects.requireNonNull(ownerName, "ownerName");
        this.home = Objects.requireNonNull(home, "home");
        this.createdAt = createdAt;
    }

    public UUID id() {
        return id;
    }

    /** Position on the spiral; also fixes {@link #cell()}. */
    public long index() {
        return index;
    }

    public GridPosition cell() {
        return cell;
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

    /** Members besides the owner, in the order they joined, with their last known names. */
    public Map<UUID, String> members() {
        return Collections.unmodifiableMap(members);
    }

    public HomePoint home() {
        return home;
    }

    public boolean isOwner(UUID player) {
        return owner.equals(player);
    }

    /** Owner or member. */
    public boolean isTeam(UUID player) {
        return owner.equals(player) || members.containsKey(player);
    }

    /** Owner included. */
    public int teamSize() {
        return 1 + members.size();
    }

    /** The member whose last known name is {@code name}, ignoring case. */
    public UUID memberByName(String name) {
        for (Map.Entry<UUID, String> e : members.entrySet()) {
            if (e.getValue().equalsIgnoreCase(name)) {
                return e.getKey();
            }
        }
        return null;
    }

    /** The name we last saw for a team player. */
    public String nameOf(UUID player) {
        return owner.equals(player) ? ownerName : members.get(player);
    }

    void putMember(UUID player, String name) {
        if (owner.equals(player)) {
            throw new IllegalArgumentException("o dono não pode ser membro da própria ilha");
        }
        members.put(player, name);
    }

    boolean dropMember(UUID player) {
        return members.remove(player) != null;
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
        if (members.containsKey(player) && !name.equals(members.get(player))) {
            members.put(player, name);
            return true;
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

    /** Ids of the missions the island's team has completed, in order. */
    public Set<String> missionsDone() {
        return Collections.unmodifiableSet(missionsDone);
    }

    /** Marks a mission done; false if it already was. */
    public boolean completeMission(String id) {
        return missionsDone.add(Objects.requireNonNull(id, "id"));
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

    /** The member becomes the owner; the old owner stays on as the last member. */
    void transferTo(UUID newOwner) {
        String newName = members.remove(newOwner);
        if (newName == null) {
            throw new IllegalArgumentException("só um membro pode receber a ilha");
        }
        members.put(owner, ownerName);
        owner = newOwner;
        ownerName = newName;
    }
}
