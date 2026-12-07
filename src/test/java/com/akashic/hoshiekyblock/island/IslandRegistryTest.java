package com.akashic.hoshiekyblock.island;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class IslandRegistryTest {

    private static Island island(long index, UUID owner, String name) {
        return IslandCodecTest.island(index, (int) index * 1000, 0, owner, name);
    }

    @Test
    void anOwnerCanAlsoHelpOnFriendsIslands() {
        IslandRegistry registry = new IslandRegistry();
        UUID hoshi = UUID.randomUUID();
        UUID amigo = UUID.randomUUID();
        UUID terceiro = UUID.randomUUID();
        Island deHoshi = island(1, hoshi, "Hoshi");
        Island doAmigo = island(2, amigo, "Amigo");
        Island doTerceiro = island(3, terceiro, "Terceiro");
        registry.add(deHoshi);
        registry.add(doAmigo);
        registry.add(doTerceiro);

        registry.addHelper(deHoshi, amigo, "Amigo");
        registry.addHelper(doTerceiro, amigo, "Amigo");
        registry.addHelper(doAmigo, hoshi, "Hoshi");

        assertSame(doAmigo, registry.main(amigo), "keeps their own island");
        assertEquals(List.of(deHoshi, doTerceiro), registry.helping(amigo), "join order");
        assertEquals(List.of(doAmigo, deHoshi, doTerceiro), registry.islandsOf(amigo), "own island first");
        assertTrue(deHoshi.canBuild(amigo) && !deHoshi.inTeam(amigo), "helpers build but do not share");
        assertSame(doTerceiro, IslandRegistry.byOwnerName(registry.islandsOf(amigo), "terceiro"));
    }

    @Test
    void theTeamSharesOneIsland() {
        IslandRegistry registry = new IslandRegistry();
        UUID dono = UUID.randomUUID();
        UUID ana = UUID.randomUUID();
        Island ilha = island(1, dono, "Dono");
        registry.add(ilha);
        registry.addHelper(ilha, ana, "Ana");
        registry.addTeam(ilha, ana, "Ana");
        assertTrue(ilha.inTeam(ana));
        assertEquals(List.of(), List.copyOf(ilha.helpers().keySet()), "a helper moves up to the team");
        assertEquals(List.of(), registry.helping(ana));
        assertSame(ilha, registry.main(ana));
        assertSame(ilha, registry.teamOf(ana));
        assertNull(registry.owned(ana));
        assertSame(ilha, registry.mainByName("ana"));

        UUID outroDono = UUID.randomUUID();
        registry.add(island(2, outroDono, "Outro"));
        assertThrows(IllegalStateException.class, () -> registry.addTeam(ilha, outroDono, "Outro"),
            "an owner must give up their island first");
        assertThrows(IllegalStateException.class, () -> registry.add(island(3, ana, "Ana")),
            "someone in a team owns nothing else");

        assertTrue(registry.removeTeam(ilha, ana));
        assertNull(registry.main(ana));
        assertFalse(ilha.canBuild(ana));
    }

    @Test
    void removingAnIslandFreesEveryone() {
        IslandRegistry registry = new IslandRegistry();
        UUID dono = UUID.randomUUID();
        UUID ana = UUID.randomUUID();
        UUID bia = UUID.randomUUID();
        Island ilha = island(5, dono, "Dono");
        registry.add(ilha);
        registry.addTeam(ilha, ana, "Ana");
        registry.addHelper(ilha, bia, "Bia");
        registry.remove(ilha);
        assertNull(registry.main(dono));
        assertNull(registry.main(ana));
        assertEquals(List.of(), registry.helping(bia));
        assertNull(registry.at(100, 5000, 0));
        assertEquals(6, registry.nextIndex(), "numbers are not reused");
        registry.add(island(5, UUID.randomUUID(), "Novo")); // the spot is free again
    }

    @Test
    void transferSwapsOwnerAndTeamMember() {
        IslandRegistry registry = new IslandRegistry();
        UUID dono = UUID.randomUUID();
        UUID ana = UUID.randomUUID();
        UUID bia = UUID.randomUUID();
        Island ilha = island(1, dono, "Dono");
        registry.add(ilha);
        registry.addTeam(ilha, ana, "Ana");
        registry.addTeam(ilha, bia, "Bia");

        registry.transfer(ilha, ana);
        assertEquals(ana, ilha.owner());
        assertEquals("Ana", ilha.ownerName());
        assertEquals(List.of(bia, dono), List.copyOf(ilha.team().keySet()), "the old owner stays, last");
        assertSame(ilha, registry.owned(ana));
        assertNull(registry.owned(dono));
        assertSame(ilha, registry.teamOf(dono));
        assertNull(registry.teamOf(ana));
    }

    @Test
    void onlyTheTeamCanReceiveTheIsland() {
        IslandRegistry registry = new IslandRegistry();
        UUID dono = UUID.randomUUID();
        UUID ajudante = UUID.randomUUID();
        Island ilha = island(1, dono, "Dono");
        registry.add(ilha);
        registry.addHelper(ilha, ajudante, "Ajudante");
        assertThrows(IllegalArgumentException.class, () -> registry.transfer(ilha, ajudante));
        assertThrows(IllegalArgumentException.class, () -> registry.transfer(ilha, UUID.randomUUID()));
        assertSame(ilha, registry.owned(dono), "nothing changed");
    }

    @Test
    void twoIslandsCannotShareACenter() {
        IslandRegistry registry = new IslandRegistry();
        registry.add(IslandCodecTest.island(1, 800, 0, UUID.randomUUID(), "A"));
        assertThrows(IllegalStateException.class,
            () -> registry.add(IslandCodecTest.island(2, 800, 0, UUID.randomUUID(), "B")));
    }
}
