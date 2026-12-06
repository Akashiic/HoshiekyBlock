package com.akashic.hoshiekyblock.fx;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Floating text through the Kunftig mod. Without the mod (or if it ever throws) there are no holograms, and callers
 * say the same thing in the chat instead.
 */
public final class Holograms {

    /** A hologram being shown; {@link #remove()} is safe to call more than once. */
    public interface Handle {
        void remove();
    }

    private final Logger logger;
    private final boolean enabled;
    private boolean failed;

    public Holograms(Logger logger, boolean enabled) {
        this.logger = logger;
        this.enabled = enabled && kunftigOnServer();
    }

    /** Whether the Kunftig hologram API is visible, checked without loading any class that names it. */
    private static boolean kunftigOnServer() {
        try {
            Class.forName("com.akashic.kunftig.api.bukkit.hologram.KunftigHolograms", false,
                Holograms.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    /** Shows the lines at {@code at}, or returns {@code null} when holograms are unavailable. */
    public Handle show(Location at, List<String> lines) {
        if (!enabled || failed) {
            return null;
        }
        try {
            return KunftigHologramBridge.create(at, lines);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return null;
        }
    }

    /** Whether the player's client draws holograms (it has the Kunftig mod). */
    public boolean drawsFor(Player player) {
        if (!enabled || failed) {
            return false;
        }
        try {
            return KunftigHologramBridge.draws(player);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    private void fail(Throwable e) {
        if (!failed) {
            failed = true;
            logger.log(Level.WARNING, "Os hologramas do Kunftig falharam; os avisos de obsidiana vão pelo chat.", e);
        }
    }
}
