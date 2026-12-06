package com.akashic.hoshiekyblock.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import com.akashic.hoshiekyblock.world.Dimension;

class PortalListenerTest {

    @Test
    void portalsLeadOutAndBack() {
        assertEquals(Dimension.NETHER, PortalListener.route(null, false), "island, nether portal");
        assertEquals(Dimension.END, PortalListener.route(null, true), "island, end portal");
        assertNull(PortalListener.route(Dimension.NETHER, false), "nether, nether portal: home");
        assertEquals(Dimension.END, PortalListener.route(Dimension.NETHER, true), "nether, end portal");
        assertNull(PortalListener.route(Dimension.END, true), "end: home");
        assertNull(PortalListener.route(Dimension.END, false), "end: home");
    }
}
