package com.akashic.hoshiekyblock.island;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class IslandRegistryTest {

    private static Island island(long index, UUID owner, String name) {
        return new Island(UUID.randomUUID(), index, owner, name, new HomePoint(0, 0, 0, 0, 0), 0);
    }

    @Test
    void anOwnerCanAlsoJoinFriendsIslands() {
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

        registry.addMember(deHoshi, amigo, "Amigo");
        registry.addMember(doTerceiro, amigo, "Amigo");
        registry.addMember(doAmigo, hoshi, "Hoshi");

        assertSame(doAmigo, registry.owned(amigo), "keeps their own island");
        assertEquals(List.of(deHoshi, doTerceiro), registry.memberships(amigo), "join order");
        assertEquals(List.of(doAmigo, deHoshi, doTerceiro), registry.islandsOf(amigo), "own island first");
        assertSame(doAmigo, registry.primary(amigo));
        assertTrue(deHoshi.isTeam(amigo) && doTerceiro.isTeam(amigo));
        assertSame(doTerceiro, IslandRegistry.byOwnerName(registry.islandsOf(amigo), "terceiro"));
    }

    @Test
    void membershipChangesKeepTheIndexes() {
        IslandRegistry registry = new IslandRegistry();
        UUID owner = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        Island a = island(1, owner, "Dono");
        registry.add(a);
        registry.addMember(a, member, "Membro");
        assertThrows(IllegalStateException.class, () -> registry.addMember(a, member, "Membro"));
        assertThrows(IllegalStateException.class, () -> registry.addMember(a, owner, "Dono"));

        assertSame(a, registry.primary(member), "a member without an island of their own");
        assertTrue(registry.removeMember(a, member));
        assertEquals(List.of(), registry.islandsOf(member));
        assertNull(registry.primary(member));
    }

    @Test
    void loadsMembersSpreadOverSeveralIslands() {
        IslandRegistry registry = new IslandRegistry();
        UUID shared = UUID.randomUUID();
        Island a = island(1, UUID.randomUUID(), "A");
        Island b = island(2, UUID.randomUUID(), "B");
        a.putMember(shared, "S");
        b.putMember(shared, "S");
        registry.add(a);
        registry.add(b);
        assertEquals(List.of(a, b), registry.memberships(shared));

        UUID owner = a.owner();
        assertThrows(IllegalStateException.class, () -> registry.add(island(3, owner, "A")), "one island owned");
    }

    @Test
    void transferSwapsOwnerAndMember() {
        IslandRegistry registry = new IslandRegistry();
        UUID dono = UUID.randomUUID();
        UUID ana = UUID.randomUUID();
        UUID bia = UUID.randomUUID();
        Island ilha = island(1, dono, "Dono");
        registry.add(ilha);
        registry.addMember(ilha, ana, "Ana");
        registry.addMember(ilha, bia, "Bia");

        registry.transfer(ilha, ana);
        assertEquals(ana, ilha.owner());
        assertEquals("Ana", ilha.ownerName());
        assertEquals(List.of(bia, dono), List.copyOf(ilha.members().keySet()), "the old owner stays, last");
        assertSame(ilha, registry.owned(ana));
        assertNull(registry.owned(dono));
        assertEquals(List.of(ilha), registry.memberships(dono));
        assertEquals(List.of(), registry.memberships(ana));
        assertSame(ilha, registry.ownedByName("ana"));
    }

    @Test
    void transferRefusesStrangersAndOwners() {
        IslandRegistry registry = new IslandRegistry();
        UUID dono = UUID.randomUUID();
        UUID outroDono = UUID.randomUUID();
        Island ilha = island(1, dono, "Dono");
        Island outra = island(2, outroDono, "Outro");
        registry.add(ilha);
        registry.add(outra);
        assertThrows(IllegalArgumentException.class, () -> registry.transfer(ilha, UUID.randomUUID()));
        registry.addMember(ilha, outroDono, "Outro");
        assertThrows(IllegalStateException.class, () -> registry.transfer(ilha, outroDono), "nobody owns two");
        assertSame(ilha, registry.owned(dono), "nothing changed");
    }
}
