package com.akashic.hoshiekyblock.island;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.akashic.hoshiekyblock.grid.GridPosition;
import com.akashic.hoshiekyblock.grid.IslandGrid;

/**
 * Every island in memory, indexed by id, by grid cell and by team player. A player belongs to at most one island.
 * Server thread only; membership changes go through here so the indexes never drift apart.
 */
public final class IslandRegistry {

    private final Map<UUID, Island> byId = new HashMap<>();
    private final Map<Long, Island> byCell = new HashMap<>();
    private final Map<UUID, Island> byPlayer = new HashMap<>();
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
        if (byPlayer.containsKey(island.owner())) {
            throw new IllegalStateException(island.ownerName() + " já está em outra ilha");
        }
        for (UUID member : island.members().keySet()) {
            if (byPlayer.containsKey(member)) {
                throw new IllegalStateException(island.nameOf(member) + " já está em outra ilha");
            }
        }
        byId.put(island.id(), island);
        byCell.put(island.cell().key(), island);
        byPlayer.put(island.owner(), island);
        for (UUID member : island.members().keySet()) {
            byPlayer.put(member, island);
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

    /** The island a player owns or is a member of. */
    public Island ofPlayer(UUID player) {
        return byPlayer.get(player);
    }

    /** The island whose protected square holds the block column, or {@code null}. */
    public Island at(IslandGrid grid, int blockX, int blockZ) {
        GridPosition cell = grid.cellAt(blockX, blockZ);
        Island island = byCell.get(cell.key());
        return island != null && grid.isProtected(cell, blockX, blockZ) ? island : null;
    }

    public void addMember(Island island, UUID player, String name) {
        Island current = byPlayer.get(player);
        if (current != null) {
            throw new IllegalStateException(name + " já está em uma ilha");
        }
        island.putMember(player, name);
        byPlayer.put(player, island);
    }

    public boolean removeMember(Island island, UUID player) {
        if (!island.dropMember(player)) {
            return false;
        }
        byPlayer.remove(player, island);
        return true;
    }

    public Collection<Island> all() {
        return Collections.unmodifiableCollection(byId.values());
    }

    public int size() {
        return byId.size();
    }
}
