package com.akashic.hoshiekyblock.island;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.akashic.hoshiekyblock.grid.IslandGrid;
import com.akashic.hoshiekyblock.world.Dimension;

class IslandCodecTest {

    static Island island(long index, int x, int z, UUID owner, String name) {
        return new Island(UUID.randomUUID(), index, x, 100, z, owner, name, new HomePoint(x, 101, z, 0, 0), 0);
    }

    @Test
    void roundTripKeepsEverything() {
        IslandRegistry registry = new IslandRegistry();
        Island island = new Island(UUID.randomUUID(), 42, 16_800, 120, -2_400, UUID.randomUUID(), "Hoshi",
            new HomePoint(16_801.5, 121, -2_399.5, 146.3f, 5f), 1_700_000_000_000L);
        registry.add(island);
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        registry.addTeam(island, a, "Ana");
        registry.addTeam(island, b, "Bia");
        registry.addHelper(island, c, "Caio");

        Island back = IslandCodec.decode(IslandCodec.encode(island));
        assertEquals(island.id(), back.id());
        assertEquals(42, back.index());
        assertEquals(List.of(16_800, 120, -2_400), List.of(back.centerX(), back.centerY(), back.centerZ()));
        assertEquals(island.owner(), back.owner());
        assertEquals("Hoshi", back.ownerName());
        assertEquals(List.of(a, b), List.copyOf(back.team().keySet()), "join order kept");
        assertEquals(island.helpers(), back.helpers());
        assertEquals(island.home(), back.home());
        assertEquals(1_700_000_000_000L, back.createdAt());
        assertEquals(false, back.locked());

        island.setLocked(true);
        assertTrue(IslandCodec.decode(IslandCodec.encode(island)).locked(), "visits lock kept");
        assertEquals(1, back.generatorLevel());
        island.setGeneratorLevel(3);
        assertEquals(3, IslandCodec.decode(IslandCodec.encode(island)).generatorLevel(), "generator level kept");
        island.completeMission("madeira");
        island.completeMission("pedra");
        assertEquals(List.of("madeira", "pedra"),
            List.copyOf(IslandCodec.decode(IslandCodec.encode(island)).missionsDone()), "missions kept");
        island.markBuilt(Dimension.END);
        Island again = IslandCodec.decode(IslandCodec.encode(island));
        assertTrue(again.built(Dimension.END), "built dimensions kept");
        assertEquals(false, again.built(Dimension.NETHER));
        assertEquals(0, again.levelAt(), "never calculated");
        island.setLevel(12_345, 1_700_000_100_000L);
        Island level = IslandCodec.decode(IslandCodec.encode(island));
        assertEquals(12_345, level.levelPoints(), "level points kept");
        assertEquals(1_700_000_100_000L, level.levelAt());
        assertTrue(level.challenges().isEmpty());
        island.recordChallenge("pedreiro", 1_700_000_200_000L);
        island.recordChallenge("pedreiro", 1_700_000_300_000L);
        assertEquals(new Island.ChallengeRecord(2, 1_700_000_300_000L),
            IslandCodec.decode(IslandCodec.encode(island)).challenges().get("pedreiro"), "challenges kept");
        assertNull(level.biome(), "the world's biome");
        island.setBiome("FOREST", 1_700_000_400_000L);
        Island biome = IslandCodec.decode(IslandCodec.encode(island));
        assertEquals("FOREST", biome.biome(), "biome kept");
        assertEquals(1_700_000_400_000L, biome.biomeAt());
    }

    /** A file written by 0.2.0: a grid cell instead of a center, and members. */
    private static final String OLD = """
        formato: 1
        id: 0b7c3c3e-2f6e-4a8e-9a55-0f1f2e3d4c5b
        indice: 2
        celula:
          x: 1
          z: 1
        criada-em: 5
        dono:
          uuid: 11111111-1111-1111-1111-111111111111
          nome: Hoshi
        membros:
          22222222-2222-2222-2222-222222222222: Ana
        casa:
          x: 401.5
          y: 101.0
          z: 401.5
          yaw: 0.0
          pitch: 0.0
        missoes:
          feitas: [madeira]
        """;

    @Test
    void oldFilesKeepTheirPlace() {
        IslandCodec.Decoded decoded = IslandCodec.decode(OLD, new IslandCodec.Legacy(400, 90));
        Island island = decoded.island();
        assertTrue(decoded.upgraded());
        assertEquals(List.of(400, 90, 400), List.of(island.centerX(), island.centerY(), island.centerZ()),
            "cell (1, 1) of the old 400 grid, whatever the config says now");
        UUID ana = UUID.fromString("22222222-2222-2222-2222-222222222222");
        assertEquals("Ana", island.helpers().get(ana), "old members start as helpers");
        assertEquals(List.of(ana), decoded.oldMembers());
        assertEquals(List.of("madeira"), List.copyOf(island.missionsDone()));
        Island saved = IslandCodec.decode(IslandCodec.encode(island));
        assertEquals(400, saved.centerX());
        assertTrue(!IslandCodec.decode(IslandCodec.encode(island), null).upgraded());
    }

    @Test
    void rejectsTamperedFiles() {
        assertThrows(IllegalArgumentException.class, () -> IslandCodec.decode(OLD.replace("indice: 2", "indice: 3"),
            new IslandCodec.Legacy(400, 100)), "cell and index disagree");
        assertThrows(IllegalArgumentException.class, () -> IslandCodec.decode(OLD), "format 1 needs the old grid");
        Island island = island(3, 0, 0, UUID.randomUUID(), "X");
        String text = IslandCodec.encode(island);
        assertThrows(IllegalArgumentException.class, () -> IslandCodec.decode(text.replace("formato: 2",
            "formato: 9")));
        assertThrows(IllegalArgumentException.class, () -> IslandCodec.decode("id: nada"));
    }

    @Test
    void islandAtFindsOnlyProtectedBlocks() {
        IslandGrid grid = new IslandGrid(400, 75, 100);
        IslandRegistry registry = new IslandRegistry();
        Island island = island(1, 400, 0, UUID.randomUUID(), "A");
        Island far = island(2, -1_200, 2_000, UUID.randomUUID(), "B");
        registry.add(island);
        registry.add(far);
        assertEquals(island, registry.at(grid, 400, 0));
        assertEquals(island, registry.at(grid, 475, -75));
        assertNull(registry.at(grid, 476, 0));
        assertNull(registry.at(grid, 0, 0));
        assertEquals(far, registry.at(grid, -1_275, 2_075), "across bucket borders");
        assertNull(registry.at(grid, -1_276, 2_000));
        assertEquals(List.of(island), registry.near(0, 0, 401));
        assertEquals(List.of(), registry.near(0, 0, 400));
        assertEquals(400 + 1_600, registry.closestPair(3_000));
    }
}
