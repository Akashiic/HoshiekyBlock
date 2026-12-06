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

import com.akashic.hoshiekyblock.grid.GridPosition;
import com.akashic.hoshiekyblock.grid.IslandGrid;

/**
 * Every island in memory, indexed by id, by grid cell, by owner and by member. A player owns at most one island and
 * may also be a member of any number of other islands (so friends can play together without giving up their own).
 * Server thread only; membership changes go through here so the indexes never drift apart.
 */
public final class IslandRegistry {

    private final Map<UUID, Island> byId = new HashMap<>();
    private final Map<Long, Island> byCell = new HashMap<>();
    private final Map<UUID, Island> byOwner = new HashMap<>();
    /** The islands each player is a member of (not owner), in the order they joined. */
    private final Map<UUID, Set<Island>> byMember = new HashMap<>();
    private long highestIndex;

    /** Adds a loaded or new island; refuses one that collides with what is already here. */
    public void add(Island island) {
        if (byId.containsKey(island.id())) {
            throw new IllegalStateException("ilha repetida: " + island.id());
        }
        Island atCell = byCell.get(island.cell().key());
        if (atCell != null) {
            throw new IllegalStateException("a célula " + island.cell() + " já é da ilha " + atCell.id());
        }
        if (byOwner.containsKey(island.owner())) {
            throw new IllegalStateException(island.ownerName() + " já é dono de outra ilha");
        }
        byId.put(island.id(), island);
        byCell.put(island.cell().key(), island);
        byOwner.put(island.owner(), island);
        for (UUID member : island.members().keySet()) {
            byMember.computeIfAbsent(member, k -> new LinkedHashSet<>()).add(island);
        }
        highestIndex = Math.max(highestIndex, island.index());
    }

    /** The spiral index the next new island takes. Islands are never deleted, so the spiral has no gaps. */
    public long nextIndex() {
        return highestIndex + 1;
    }

    public Island byId(UUID id) {
        return byId.get(id);
    }

    /** The island the player owns, or {@code null}. */
    public Island owned(UUID player) {
        return byOwner.get(player);
    }

    /** The islands the player is a member of (not owner), in the order they joined. */
    public List<Island> memberships(UUID player) {
        Set<Island> islands = byMember.get(player);
        return islands == null ? List.of() : List.copyOf(islands);
    }

    /** Every island the player belongs to: the one they own first, then their memberships. */
    public List<Island> islandsOf(UUID player) {
        List<Island> all = new ArrayList<>();
        Island own = byOwner.get(player);
        if (own != null) {
            all.add(own);
        }
        all.addAll(memberships(player));
        return all;
    }

    /** The player's main island: the one they own, else the first they joined, else {@code null}. */
    public Island primary(UUID player) {
        Island own = byOwner.get(player);
        if (own != null) {
            return own;
        }
        Set<Island> islands = byMember.get(player);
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
        GridPosition cell = grid.cellAt(blockX, blockZ);
        Island island = byCell.get(cell.key());
        return island != null && grid.isProtected(cell, blockX, blockZ) ? island : null;
    }

    public void addMember(Island island, UUID player, String name) {
        if (island.isTeam(player)) {
            throw new IllegalStateException(name + " já faz parte desta ilha");
        }
        island.putMember(player, name);
        byMember.computeIfAbsent(player, k -> new LinkedHashSet<>()).add(island);
    }

    public boolean removeMember(Island island, UUID player) {
        if (!island.dropMember(player)) {
            return false;
        }
        Set<Island> islands = byMember.get(player);
        if (islands != null) {
            islands.remove(island);
            if (islands.isEmpty()) {
                byMember.remove(player);
            }
        }
        return true;
    }

    /** Hands the island to one of its members, who must not own an island yet; the old owner becomes a member. */
    public void transfer(Island island, UUID newOwner) {
        if (byOwner.containsKey(newOwner)) {
            throw new IllegalStateException(island.nameOf(newOwner) + " já é dono de outra ilha");
        }
        UUID oldOwner = island.owner();
        island.transferTo(newOwner);
        byOwner.remove(oldOwner, island);
        byOwner.put(newOwner, island);
        Set<Island> islands = byMember.get(newOwner);
        if (islands != null) {
            islands.remove(island);
            if (islands.isEmpty()) {
                byMember.remove(newOwner);
            }
        }
        byMember.computeIfAbsent(oldOwner, k -> new LinkedHashSet<>()).add(island);
    }

    /** The island owned by the player whose last known name is {@code name} (any case), or {@code null}. */
    public Island ownedByName(String name) {
        return byOwnerName(byOwner.values(), name);
    }

    public Collection<Island> all() {
        return Collections.unmodifiableCollection(byId.values());
    }

    public int size() {
        return byId.size();
    }
}
