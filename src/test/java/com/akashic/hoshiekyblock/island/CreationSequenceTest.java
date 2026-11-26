package com.akashic.hoshiekyblock.island;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class CreationSequenceTest {

    @Test
    void chestLayoutUsesDistinctCenteredSlots() {
        for (int count = 1; count <= 27; count++) {
            Set<Integer> slots = new HashSet<>();
            for (int i = 0; i < count; i++) {
                int slot = CreationSequence.chestSlot(i, count, 27);
                assertTrue(slot >= 0 && slot < 27, "slot " + slot);
                assertTrue(slots.add(slot), count + " items: slot " + slot + " repeated");
            }
        }
        // Three items sit in the middle of the middle row.
        assertEquals(12, CreationSequence.chestSlot(0, 3, 27));
        assertEquals(13, CreationSequence.chestSlot(1, 3, 27));
        assertEquals(14, CreationSequence.chestSlot(2, 3, 27));
    }
}
