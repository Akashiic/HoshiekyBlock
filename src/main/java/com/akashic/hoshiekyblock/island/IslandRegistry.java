package com.akashic.hoshiekyblock.island;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.akashic.hoshiekyblock.grid.IslandGrid;

/**
 * Every island in memory, indexed by id, by place, by owner, by team member and by helper.
 *
 * <p>A player has at most one island of their own: one they own or one whose team they are in ({@link #main}). They
 * may also help on any number of other islands ({@code /ilha adicionar}), which gives them no share of that island's
 * progress. Server thread only; every change of who belongs where goes through here so the indexes never drift.
 */
public final class IslandRegistry {

    /** Side of the squares islands are filed under for lookups by position. */
    static final int BUCKET = 512;

    private final Map<UUID, Island> byId = new HashMap<>();
    private final Map<Long, List<Island>> byBucket = new HashMap<>();
    private final Map<UUID, Island> byOwner = new HashMap<>();
    private final Map<UUID, Island> byTeam = new HashMap<>();
    /** The islands each player helps on, in the order they joined. */
    private final Map<UUID, Set<Island>> byHelper = new HashMap<>();
    private long highestIndex;

    /** Adds a loaded or new island; refuses one that collides with what is already here. */
    public void add(Island island) {
        if (byId.containsKey(island.id())) {
            throw new IllegalStateException("ilha repetida: " + island.id());
        }
        List<Island> clash = near(island.centerX(), island.centerZ(), 1);
        if (!clash.isEmpty()) {
            throw new IllegalStateException("o centro (" + island.centerX() + ", " + island.centerZ()
                + ") já é da ilha " + clash.get(0).id());
        }
        for (UUID player : island.teamWithOwner()) {
            if (main(player) != null) {
                throw new IllegalStateException(island.nameOf(player) + " já tem outra ilha");
            }
        }
        byId.put(island.id(), island);
        byBucket.computeIfAbsent(bucket(island.centerX(), island.centerZ()), k -> new ArrayList<>(1)).add(island);
        byOwner.put(island.owner(), island);
        for (UUID member : island.team().keySet()) {
            byTeam.put(member, island);
        }
        for (UUID helper : island.helpers().keySet()) {
            byHelper.computeIfAbsent(helper, k -> new LinkedHashSet<>()).add(island);
        }
        highestIndex = Math.max(highestIndex, island.index());
    }

    /** Takes an island out for good (it is being deleted): nobody belongs to it any more. */
    public void remove(Island island) {
        if (byId.remove(island.id()) == null) {
            return;
        }
        long key = bucket(island.centerX(), island.centerZ());
        List<Island> here = byBucket.get(key);
        if (here != null) {
            here.remove(island);
            if (here.isEmpty()) {
                byBucket.remove(key);
            }
        }
        byOwner.remove(island.owner(), island);
        for (UUID member : island.team().keySet()) {
            byTeam.remove(member, island);
        }
        for (UUID helper : island.helpers().keySet()) {
            dropHelperIndex(helper, island);
        }
    }

    /** The number the next new island takes. */
    public long nextIndex() {
        return highestIndex + 1;
    }

    /** Makes {@link #nextIndex()} skip numbers already used by deleted islands. */
    public void reserveIndex(long index) {
        highestIndex = Math.max(highestIndex, index);
    }

    public Island byId(UUID id) {
        return byId.get(id);
    }

    /** The island the player owns, or {@code null}. */
    public Island owned(UUID player) {
        return byOwner.get(player);
    }

    /** The island whose team the player is in (not as owner), or {@code null}. */
    public Island teamOf(UUID player) {
        return byTeam.get(player);
    }

    /** The player's own island: the one they own or the one whose team they are in; {@code null} if none. */
    public Island main(UUID player) {
        Island own = byOwner.get(player);
        return own != null ? own : byTeam.get(player);
    }

    /** The islands the player helps on, in the order they joined. */
    public List<Island> helping(UUID player) {
        Set<Island> islands = byHelper.get(player);
        return islands == null ? List.of() : List.copyOf(islands);
    }

    /** Every island the player may go to: their own first, then those they help on. */
    public List<Island> islandsOf(UUID player) {
        List<Island> all = new ArrayList<>();
        Island own = main(player);
        if (own != null) {
            all.add(own);
        }
        all.addAll(helping(player));
        return all;
    }

    /** The player's main island, else the first they help on, else {@code null}. */
    public Island primary(UUID player) {
        Island own = main(player);
        if (own != null) {
            return own;
        }
        Set<Island> islands = byHelper.get(player);
        return islands == null || islands.isEmpty() ? null : islands.iterator().next();
    }

    /** The island owned by the player whose last known name is {@code ownerName} (any case), among {@code islands}. */
    public static Island byOwnerName(Collection<Island> islands, String ownerName) {
        for (Island island : islands) {
            if (island.ownerName().equalsIgnoreCase(ownerName)) {
                return island;
            }
        }
        return null;
    }

    /** The island whose protected square holds the block column, or {@code null}. */
    public Island at(IslandGrid grid, int blockX, int blockZ) {
        return at(grid.radius(), blockX, blockZ);
    }

    /** The island whose protected square of {@code radius} holds the block column, or {@code null}. */
    public Island at(int radius, int blockX, int blockZ) {
        int fromX = Math.floorDiv(blockX - radius, BUCKET);
        int toX = Math.floorDiv(blockX + radius, BUCKET);
        int fromZ = Math.floorDiv(blockZ - radius, BUCKET);
        int toZ = Math.floorDiv(blockZ + radius, BUCKET);
        for (int bx = fromX; bx <= toX; bx++) {
            for (int bz = fromZ; bz <= toZ; bz++) {
                List<Island> here = byBucket.get(key(bx, bz));
                if (here != null) {
                    for (Island island : here) {
                        if (island.contains(radius, blockX, blockZ)) {
                            return island;
                        }
                    }
                }
            }
        }
        return null;
    }

    /** The islands whose center is less than {@code distance} blocks away on both axes. */
    public List<Island> near(int x, int z, int distance) {
        List<Island> found = new ArrayList<>();
        int reach = Math.max(0, distance - 1);
        for (int bx = Math.floorDiv(x - reach, BUCKET); bx <= Math.floorDiv(x + reach, BUCKET); bx++) {
            for (int bz = Math.floorDiv(z - reach, BUCKET); bz <= Math.floorDiv(z + reach, BUCKET); bz++) {
                List<Island> here = byBucket.get(key(bx, bz));
                if (here != null) {
                    for (Island island : here) {
                        if (Math.abs((long) island.centerX() - x) < distance
                            && Math.abs((long) island.centerZ() - z) < distance) {
                            found.add(island);
                        }
                    }
                }
            }
        }
        return found;
    }

    /**
     * The smallest distance between two island centers (the larger of the x and z gaps), or
     * {@link Integer#MAX_VALUE} with fewer than two islands; only distances below {@code limit} are looked for.
     */
    public int closestPair(int limit) {
        int best = Integer.MAX_VALUE;
        for (Island island : byId.values()) {
            for (Island other : near(island.centerX(), island.centerZ(), limit)) {
                if (other != island) {
                    long gap = Math.max(Math.abs((long) other.centerX() - island.centerX()),
                        Math.abs((long) other.centerZ() - island.centerZ()));
                    best = (int) Math.min(best, gap);
                }
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- team and helpers

    /** Puts the player in the island's team. They must have no island of their own; a helper there moves up. */
    public void addTeam(Island island, UUID player, String name) {
        if (main(player) != null) {
            throw new IllegalStateException(name + " já tem uma ilha");
        }
        boolean wasHelper = island.helpers().containsKey(player);
        island.putTeam(player, name);
        if (wasHelper) {
            dropHelperIndex(player, island);
        }
        byTeam.put(player, island);
    }

    public boolean removeTeam(Island island, UUID player) {
        if (!island.dropTeam(player)) {
            return false;
        }
        byTeam.remove(player, island);
        return true;
    }

    public void addHelper(Island island, UUID player, String name) {
        if (island.canBuild(player)) {
            throw new IllegalStateException(name + " já faz parte desta ilha");
        }
        island.putHelper(player, name);
        byHelper.computeIfAbsent(player, k -> new LinkedHashSet<>()).add(island);
    }

    public boolean removeHelper(Island island, UUID player) {
        if (!island.dropHelper(player)) {
            return false;
        }
        dropHelperIndex(player, island);
        return true;
    }

    private void dropHelperIndex(UUID player, Island island) {
        Set<Island> islands = byHelper.get(player);
        if (islands != null) {
            islands.remove(island);
            if (islands.isEmpty()) {
                byHelper.remove(player);
            }
        }
    }

    /** Hands the island to someone in its team; the old owner stays in the team. */
    public void transfer(Island island, UUID newOwner) {
        UUID oldOwner = island.owner();
        island.transferTo(newOwner);
        byOwner.remove(oldOwner, island);
        byOwner.put(newOwner, island);
        byTeam.remove(newOwner, island);
        byTeam.put(oldOwner, island);
    }

    /** The island of the player (owner or team) whose last known name is {@code name} (any case), or {@code null}. */
    public Island mainByName(String name) {
        for (Island island : byId.values()) {
            if (island.ownerName().equalsIgnoreCase(name) || island.teamByName(name) != null) {
                return island;
            }
        }
        return null;
    }

    public Collection<Island> all() {
        return Collections.unmodifiableCollection(byId.values());
    }

    public int size() {
        return byId.size();
    }

    private static long bucket(int x, int z) {
        return key(Math.floorDiv(x, BUCKET), Math.floorDiv(z, BUCKET));
    }

    private static long key(int bx, int bz) {
        return ((long) bx << 32) ^ (bz & 0xFFFFFFFFL);
    }
}
