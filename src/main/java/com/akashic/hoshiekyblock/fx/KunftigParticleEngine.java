package com.akashic.hoshiekyblock.fx;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import com.akashic.kunftig.api.bukkit.particle.KunftigParticles;
import com.akashic.kunftig.api.particle.KunftigParticle;

/**
 * Particles through the Kunftig mod: modern particles ({@code END_ROD}, {@code CHERRY_LEAVES}, {@code
 * SOUL_FIRE_FLAME}) for clients with Kunftig, Kunftig's 1.7.10 fallback for the rest. Only loaded after
 * {@link #create()} confirmed the mod is on the server.
 */
final class KunftigParticleEngine implements ParticleEngine {

    private final Map<FxParticle, KunftigParticle> mapping = new EnumMap<>(FxParticle.class);

    private KunftigParticleEngine() {
        for (FxParticle particle : FxParticle.values()) {
            mapping.put(particle, KunftigParticle.valueOf(particle.kunftigName()));
        }
    }

    /** The engine, or {@code null} when the Kunftig mod (or its particle API) is not on this server. */
    static ParticleEngine create() {
        try {
            return KunftigParticles.isAvailable() ? new KunftigParticleEngine() : null;
        } catch (IllegalArgumentException e) {
            // A particle this plugin needs is missing from the server's Kunftig version.
            return null;
        }
    }

    @Override
    public void spawn(FxParticle particle, Location at, int count, double ox, double oy, double oz, double speed,
        List<Player> viewers) {
        KunftigParticles.builder(mapping.get(particle))
            .location(at)
            .count(count)
            .offset(ox, oy, oz)
            .extra(speed)
            .receivers(viewers)
            .spawn();
    }

    @Override
    public void dust(Location at, int rgb, List<Player> viewers) {
        KunftigParticles.builder(KunftigParticle.DUST).location(at).color(rgb).receivers(viewers).spawn();
    }

    @Override
    public String name() {
        return "Kunftig";
    }
}
