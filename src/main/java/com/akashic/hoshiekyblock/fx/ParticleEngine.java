package com.akashic.hoshiekyblock.fx;

import java.util.List;

import org.bukkit.Location;
import org.bukkit.entity.Player;

/** Sends particles to a set of players. */
interface ParticleEngine {

    /** Like Bukkit's {@code spawnParticle(particle, location, count, offsetX, offsetY, offsetZ, extra)}. */
    void spawn(FxParticle particle, Location at, int count, double ox, double oy, double oz, double speed,
        List<Player> viewers);

    /** One particle of colored dust, {@code 0xRRGGBB}. */
    void dust(Location at, int rgb, List<Player> viewers);

    String name();
}
