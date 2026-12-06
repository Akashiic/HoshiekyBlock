package com.akashic.hoshiekyblock.island;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class IslandCodecTest {

    @Test
    void roundTripKeepsEverything() {
        IslandRegistry registry = new IslandRegistry();
        Island island = new Island(UUID.randomUUID(), 42, UUID.randomUUID(), "Hoshi",
            new HomePoint(16_801.5, 101, -2_399.5, 146.3f, 5f), 1_700_000_000_000L);
        registry.add(island);
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        registry.addMember(island, a, "Ana");
        registry.addMember(island, b, "Bia");

        Island back = IslandCodec.decode(IslandCodec.encode(island));
        assertEquals(island.id(), back.id());
        assertEquals(42, back.index());
        assertEquals(island.cell(), back.cell());
        assertEquals(island.owner(), back.owner());
        assertEquals("Hoshi", back.ownerName());
        assertEquals(island.members(), back.members());
        assertEquals(java.util.List.of(a, b), java.util.List.copyOf(back.members().keySet()), "join order kept");
        assertEquals(island.home(), back.home());
        assertEquals(1_700_000_000_000L, back.createdAt());
        assertEquals(false, back.locked());

        island.setLocked(true);
        assertTrue(IslandCodec.decode(IslandCodec.encode(island)).locked(), "visits lock kept");
        assertEquals(1, back.generatorLevel());
        island.setGeneratorLevel(3);
        assertEquals(3, IslandCodec.decode(IslandCodec.encode(island)).generatorLevel(), "generator level kept");
        assertTrue(back.missionsDone().isEmpty());
        island.completeMission("madeira");
        island.completeMission("pedra");
        assertEquals(java.util.List.of("madeira", "pedra"),
            java.util.List.copyOf(IslandCodec.decode(IslandCodec.encode(island)).missionsDone()), "missions kept");
        assertTrue(back.builtDimensions().isEmpty());
        island.markBuilt(com.akashic.hoshiekyblock.world.Dimension.END);
        Island again = IslandCodec.decode(IslandCodec.encode(island));
        assertTrue(again.built(com.akashic.hoshiekyblock.world.Dimension.END), "built dimensions kept");
        assertEquals(false, again.built(com.akashic.hoshiekyblock.world.Dimension.NETHER));
    }

    @Test
    void rejectsTamperedFiles() {
        Island island = new Island(UUID.randomUUID(), 3, UUID.randomUUID(), "X", new HomePoint(0, 0, 0, 0, 0), 0);
        String text = IslandCodec.encode(island);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
            () -> IslandCodec.decode(text.replace("indice: 3", "indice: 4")));
        assertTrue(e.getMessage().contains("célula"), e.getMessage());
        assertThrows(IllegalArgumentException.class, () -> IslandCodec.decode(text.replace("formato: 1",
            "formato: 9")));
        assertThrows(IllegalArgumentException.class, () -> IslandCodec.decode("id: nada"));
    }

    @Test
    void registryKeepsCellsAndIndexes() {
        IslandRegistry registry = new IslandRegistry();
        UUID owner = UUID.randomUUID();
        Island first = new Island(UUID.randomUUID(), 1, owner, "A", new HomePoint(0, 0, 0, 0, 0), 0);
        registry.add(first);
        assertEquals(2, registry.nextIndex());
        Island second = new Island(UUID.randomUUID(), 2, UUID.randomUUID(), "B", new HomePoint(0, 0, 0, 0, 0), 0);
        registry.add(second);
        registry.addMember(second, owner, "A"); // an owner may join a friend's island too
        assertEquals(java.util.List.of(first, second), registry.islandsOf(owner));
        assertThrows(IllegalStateException.class, () -> registry.add(new Island(UUID.randomUUID(), 2,
            UUID.randomUUID(), "C", new HomePoint(0, 0, 0, 0, 0), 0)));
        UUID member = UUID.randomUUID();
        registry.addMember(second, member, "M");
        assertEquals(second, registry.primary(member));
        assertTrue(registry.removeMember(second, member));
        assertEquals(null, registry.primary(member));
        assertEquals(3, registry.nextIndex());
    }

    @Test
    void islandAtFindsOnlyProtectedBlocks() {
        com.akashic.hoshiekyblock.grid.IslandGrid grid = new com.akashic.hoshiekyblock.grid.IslandGrid(400, 75, 100);
        IslandRegistry registry = new IslandRegistry();
        Island island = new Island(UUID.randomUUID(), 1, UUID.randomUUID(), "A", new HomePoint(0, 0, 0, 0, 0), 0);
        registry.add(island);
        // Index 1 is cell (1, 0): centered on x = 400.
        assertEquals(island, registry.at(grid, 400, 0));
        assertEquals(island, registry.at(grid, 475, -75));
        assertEquals(null, registry.at(grid, 476, 0));
        assertEquals(null, registry.at(grid, 0, 0));
    }
}
