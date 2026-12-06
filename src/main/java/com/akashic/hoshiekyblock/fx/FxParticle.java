package com.akashic.hoshiekyblock.fx;

import org.bukkit.Particle;

/**
 * The particles HoshiekyBlock uses. Each has its Kunftig name (drawn by clients with the Kunftig mod, modern ones
 * included, with Kunftig's own fallback for everyone else) and the Crucible particle used when the Kunftig mod is not
 * on the server. A {@code null} Crucible particle means "colored dust of {@link #fallbackColor}".
 */
public enum FxParticle {
    PORTAL("PORTAL", Particle.PORTAL, 0),
    END_ROD("END_ROD", Particle.FIREWORKS_SPARK, 0),
    FIREWORK("FIREWORK", Particle.FIREWORKS_SPARK, 0),
    HAPPY_VILLAGER("HAPPY_VILLAGER", Particle.VILLAGER_HAPPY, 0),
    CLOUD("CLOUD", Particle.CLOUD, 0),
    ENCHANT("ENCHANT", Particle.ENCHANTMENT_TABLE, 0),
    WITCH("WITCH", Particle.SPELL_WITCH, 0),
    INSTANT_EFFECT("INSTANT_EFFECT", Particle.SPELL_INSTANT, 0),
    SMOKE("SMOKE", Particle.SMOKE_NORMAL, 0),
    LARGE_SMOKE("LARGE_SMOKE", Particle.SMOKE_LARGE, 0),
    NOTE("NOTE", Particle.NOTE, 0),
    HEART("HEART", Particle.HEART, 0),
    CRIT_MAGIC("ENCHANTED_HIT", Particle.CRIT_MAGIC, 0),
    SOUL_FIRE_FLAME("SOUL_FIRE_FLAME", Particle.FLAME, 0),
    CHERRY_LEAVES("CHERRY_LEAVES", null, 0xFFB7C5),
    WAX_ON("WAX_ON", Particle.VILLAGER_HAPPY, 0),
    LAVA("LAVA", Particle.LAVA, 0),
    DRIPPING_LAVA("DRIPPING_LAVA", Particle.DRIP_LAVA, 0),
    FLAME("FLAME", Particle.FLAME, 0);

    private final String kunftigName;
    private final Particle crucible;
    private final int fallbackColor;

    FxParticle(String kunftigName, Particle crucible, int fallbackColor) {
        this.kunftigName = kunftigName;
        this.crucible = crucible;
        this.fallbackColor = fallbackColor;
    }

    public String kunftigName() {
        return kunftigName;
    }

    /** The Crucible particle, or {@code null} for colored dust. */
    public Particle crucible() {
        return crucible;
    }

    public int fallbackColor() {
        return fallbackColor;
    }
}
