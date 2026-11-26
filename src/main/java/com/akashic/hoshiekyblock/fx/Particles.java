package com.akashic.hoshiekyblock.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * Particles for everyone near a point. Uses the Kunftig mod when it is on the server, Crucible's particles
 * otherwise; if Kunftig ever throws, it falls back to Crucible for the rest of the run.
 */
public final class Particles {

    /** Players farther than this do not get the particles (the 1.7.10 client drops them past 16-32 blocks anyway). */
    static final double VIEW_RANGE = 48;

    private final Logger logger;
    private final boolean enabled;
    private final ParticleEngine fallback = new CrucibleParticleEngine();
    private ParticleEngine engine;

    public Particles(Logger logger, boolean enabled, boolean useKunftig) {
        this.logger = logger;
        this.enabled = enabled;
        ParticleEngine kunftig = null;
        if (useKunftig && kunftigOnServer()) {
            try {
                kunftig = KunftigParticleEngine.create();
            } catch (LinkageError e) {
                logger.log(Level.WARNING, "A API de partículas do Kunftig não é compatível; usando as do Crucible.", e);
            }
        }
        this.engine = kunftig != null ? kunftig : fallback;
    }

    /** Whether the Kunftig API classes are visible, checked without loading any class that names them. */
    private static boolean kunftigOnServer() {
        try {
            Class.forName("com.akashic.kunftig.api.bukkit.particle.KunftigParticles", false,
                Particles.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    public String engineName() {
        return engine.name();
    }

    public void spawn(FxParticle particle, Location at, int count, double ox, double oy, double oz, double speed) {
        if (!enabled) {
            return;
        }
        List<Player> viewers = viewers(at);
        if (viewers.isEmpty()) {
            return;
        }
        try {
            engine.spawn(particle, at, count, ox, oy, oz, speed, viewers);
        } catch (RuntimeException | LinkageError e) {
            failOver(e);
            fallback.spawn(particle, at, count, ox, oy, oz, speed, viewers);
        }
    }

    /** A single particle with no spread. */
    public void point(FxParticle particle, Location at) {
        spawn(particle, at, 1, 0, 0, 0, 0);
    }

    public void dust(Location at, int rgb) {
        if (!enabled) {
            return;
        }
        List<Player> viewers = viewers(at);
        if (viewers.isEmpty()) {
            return;
        }
        try {
            engine.dust(at, rgb, viewers);
        } catch (RuntimeException | LinkageError e) {
            failOver(e);
            fallback.dust(at, rgb, viewers);
        }
    }

    private void failOver(Throwable e) {
        if (engine != fallback) {
            logger.log(Level.WARNING, "Partículas do Kunftig falharam; usando as do Crucible daqui em diante.", e);
            engine = fallback;
        }
    }

    private static List<Player> viewers(Location at) {
        World world = at.getWorld();
        if (world == null) {
            return List.of();
        }
        double max = VIEW_RANGE * VIEW_RANGE;
        List<Player> out = new ArrayList<>();
        for (Player player : world.getPlayers()) {
            if (player.getLocation().distanceSquared(at) <= max) {
                out.add(player);
            }
        }
        return out;
    }
}
