package com.akashic.hoshiekyblock.fx;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

/**
 * Crucible's own {@code Player#spawnParticle}, the 1.7.10 particles every client draws. Colored dust uses the 1.7.10
 * protocol trick: with a count of 0 the client takes the offsets as the particle's motion, and {@code reddust} reads
 * its motion as an RGB color (a red of exactly 0 would turn into 1, so it is nudged above 0).
 */
final class CrucibleParticleEngine implements ParticleEngine {

    @Override
    public void spawn(FxParticle particle, Location at, int count, double ox, double oy, double oz, double speed,
        List<Player> viewers) {
        Particle crucible = particle.crucible();
        if (crucible == null) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            for (int i = 0; i < count; i++) {
                Location point = at.clone().add(random.nextGaussian() * ox, random.nextGaussian() * oy,
                    random.nextGaussian() * oz);
                dust(point, particle.fallbackColor(), viewers);
            }
            return;
        }
        for (Player viewer : viewers) {
            viewer.spawnParticle(crucible, at.getX(), at.getY(), at.getZ(), count, ox, oy, oz, speed);
        }
    }

    @Override
    public void dust(Location at, int rgb, List<Player> viewers) {
        double r = Math.max(0.001, ((rgb >> 16) & 0xFF) / 255.0);
        double g = ((rgb >> 8) & 0xFF) / 255.0;
        double b = (rgb & 0xFF) / 255.0;
        for (Player viewer : viewers) {
            viewer.spawnParticle(Particle.REDSTONE, at.getX(), at.getY(), at.getZ(), 0, r, g, b, 1);
        }
    }

    @Override
    public String name() {
        return "Crucible (1.7.10)";
    }
}
