package com.akashic.hoshiekyblock.fx;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** Sounds, honoring {@code efeitos.sons}. */
public final class Sounds {

    private final boolean enabled;

    public Sounds(boolean enabled) {
        this.enabled = enabled;
    }

    /** Only this player hears it, at their own position. */
    public void play(Player player, Sound sound, float volume, float pitch) {
        if (enabled) {
            player.playSound(player.getLocation(), sound, volume, pitch);
        }
    }

    /** Everyone near the location hears it. */
    public void playAt(Location at, Sound sound, float volume, float pitch) {
        if (enabled && at.getWorld() != null) {
            at.getWorld().playSound(at, sound, volume, pitch);
        }
    }
}
