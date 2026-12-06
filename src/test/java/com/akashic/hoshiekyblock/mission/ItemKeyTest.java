package com.akashic.hoshiekyblock.mission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

class ItemKeyTest {

    @Test
    void parsesNamesDataAndIds() {
        assertEquals(new ItemKey(Material.LOG, ItemKey.ANY_DATA), ItemKey.parse("log", ItemKey.ANY_DATA));
        assertEquals(new ItemKey(Material.SAPLING, 2), ItemKey.parse("SAPLING:2", ItemKey.ANY_DATA));
        assertEquals(new ItemKey(Material.WOOL, ItemKey.ANY_DATA), ItemKey.parse("WOOL:*", 0));
        assertEquals(new ItemKey(Material.COBBLESTONE, 0), ItemKey.parse("4", 0));
        assertEquals(new ItemKey(Material.INK_SACK, 15), ItemKey.parse("351:15", 0));
        assertThrows(IllegalArgumentException.class, () -> ItemKey.parse("NAO_EXISTE", 0));
        assertThrows(IllegalArgumentException.class, () -> ItemKey.parse("exnihilo:sifting_table", 0),
            "mod items only exist on the server");
    }

    @Test
    @SuppressWarnings("deprecation") // the 1.7.10 damage value
    void matchesByData() {
        ItemKey anyLog = ItemKey.parse("LOG", ItemKey.ANY_DATA);
        assertTrue(anyLog.matches(new ItemStack(Material.LOG, 1, (short) 2)));
        assertFalse(anyLog.matches(new ItemStack(Material.WOOD, 1)));
        assertFalse(anyLog.matches(null));
        ItemKey birch = ItemKey.parse("SAPLING:2", ItemKey.ANY_DATA);
        assertTrue(birch.matches(new ItemStack(Material.SAPLING, 1, (short) 2)));
        assertFalse(birch.matches(new ItemStack(Material.SAPLING, 1, (short) 0)));
        assertEquals("SAPLING_2", birch.key());
        assertEquals("LOG", anyLog.key());
        assertEquals(0, anyLog.stack(3).getDurability());
    }
}
