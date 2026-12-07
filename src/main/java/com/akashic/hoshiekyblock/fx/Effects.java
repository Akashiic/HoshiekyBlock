package com.akashic.hoshiekyblock.fx;

import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import com.akashic.hoshiekyblock.world.Dimension;

/**
 * The visual and sound language of HoshiekyBlock: every moment a player lives (island born, arrival, invite,
 * teleport charging) has its own short choreography of particles and notes. Scheduled on the server thread; Bukkit
 * cancels whatever is still running when the plugin stops.
 */
public final class Effects {

    /** Sky blue of the HoshiekyBlock banner. */
    public static final int SKY = 0x7FD6FF;
    /** Leaf green of the HoshiekyBlock banner. */
    public static final int LEAF = 0x7CD957;
    /** Soft purple of the banner's sky. */
    public static final int DUSK = 0xB28CFF;

    private final Plugin plugin;
    private final Particles particles;
    private final Sounds sounds;

    public Effects(Plugin plugin, Particles particles, Sounds sounds) {
        this.plugin = plugin;
        this.particles = particles;
        this.sounds = sounds;
    }

    public Particles particles() {
        return particles;
    }

    public Sounds sounds() {
        return sounds;
    }

    /** A rising major triad on note-block pling, {@code base} being a note from 0 to 24. */
    public void chime(Player player, int base, int spacingTicks) {
        int[] notes = {base, base + 4, base + 7};
        for (int i = 0; i < notes.length; i++) {
            int note = notes[i];
            later(i * spacingTicks, () -> {
                if (player.isOnline()) {
                    sounds.play(player, Sound.NOTE_PLING, 0.8f, Shapes.notePitch(note));
                }
            });
        }
    }

    /** Short "done" chime. */
    public void success(Player player) {
        sounds.play(player, Sound.ORB_PICKUP, 0.6f, 1.6f);
    }

    /** Short "no" tone. */
    public void error(Player player) {
        sounds.play(player, Sound.NOTE_BASS, 0.8f, Shapes.notePitch(2));
    }

    /** /ilha criar was accepted: enchanting glyphs gather around the player while the island is shaped. */
    public void creationStarted(Player player) {
        chime(player, 6, 3);
        Location head = player.getLocation().add(0, 1.6, 0);
        particles.spawn(FxParticle.ENCHANT, head, 40, 0.8, 0.8, 0.8, 1.0);
        particles.spawn(FxParticle.WITCH, player.getLocation().add(0, 0.2, 0), 12, 0.5, 0.1, 0.5, 0.02);
    }

    /** A puff where a block of a growing island was just placed. */
    public void blockPlaced(Location blockCorner) {
        particles.spawn(FxParticle.CLOUD, blockCorner.clone().add(0.5, 0.5, 0.5), 1, 0.2, 0.2, 0.2, 0.01);
    }

    /**
     * The player lands on their brand-new island: a burst of sparks, a double helix of light rising around them,
     * a portal ring opening at their feet, cherry petals drifting over the island and a little fanfare.
     */
    public void islandBorn(Player player, Location islandCenter) {
        sounds.play(player, Sound.PORTAL_TRAVEL, 0.25f, 1.6f);
        sounds.play(player, Sound.LEVEL_UP, 0.9f, 1.0f);
        int[] fanfare = {12, 16, 19, 24};
        for (int i = 0; i < fanfare.length; i++) {
            int note = fanfare[i];
            later(6 + i * 4, () -> {
                if (player.isOnline()) {
                    sounds.play(player, Sound.NOTE_PLING, 0.9f, Shapes.notePitch(note));
                }
            });
        }
        later(26, () -> {
            if (player.isOnline()) {
                sounds.play(player, Sound.FIREWORK_TWINKLE, 0.8f, 1.0f);
            }
        });

        Location chest = player.getLocation().add(0, 1.2, 0);
        for (double[] v : Shapes.sphere(32)) {
            particles.point(FxParticle.FIREWORK, chest.clone().add(v[0] * 1.3, v[1] * 1.3, v[2] * 1.3));
        }

        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                if (!player.isOnline() || tick > 40) {
                    cancel();
                    return;
                }
                Location feet = player.getLocation();
                if (tick <= 20) {
                    double height = tick / 20.0 * 2.4;
                    double angle = tick * 0.55;
                    for (int strand = 0; strand < 2; strand++) {
                        double a = angle + strand * Math.PI;
                        particles.point(FxParticle.END_ROD,
                            feet.clone().add(Math.cos(a) * 0.9, height, Math.sin(a) * 0.9));
                    }
                }
                if (tick <= 10) {
                    double radius = 0.3 + tick * 0.22;
                    for (double[] p : Shapes.ring(14, radius, tick * 0.3)) {
                        particles.point(FxParticle.PORTAL, feet.clone().add(p[0], 0.1, p[1]));
                    }
                }
                if (tick == 20) {
                    particles.spawn(FxParticle.HAPPY_VILLAGER, islandCenter.clone().add(0.5, 1.2, 0.5), 30, 3, 0.3,
                        3, 0);
                }
                if (tick >= 8 && tick % 4 == 0) {
                    particles.spawn(FxParticle.CHERRY_LEAVES, islandCenter.clone().add(0.5, 4, 0.5), 6, 3, 1, 3,
                        0);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 1, 1);
    }

    /**
     * One tick of a teleport charging: two strands of portal light spiral up around the player and close in as
     * {@code progress} goes from 0 to 1; every second a piano note one step higher.
     */
    public void teleportCharging(Player player, int tick, double progress) {
        Location feet = player.getLocation();
        double radius = 1.2 - 0.8 * progress;
        double height = (tick * 0.12) % 2.2;
        double angle = tick * 0.45;
        for (int strand = 0; strand < 2; strand++) {
            double a = angle + strand * Math.PI;
            Location at = feet.clone().add(Math.cos(a) * radius, height, Math.sin(a) * radius);
            particles.point(strand == 0 ? FxParticle.PORTAL : FxParticle.ENCHANT, at);
        }
        if (tick % 4 == 0) {
            particles.dust(feet.clone().add(0, 0.05, 0), progress < 0.5 ? DUSK : SKY);
        }
        if (tick % 20 == 0) {
            sounds.play(player, Sound.NOTE_PIANO, 0.7f, Shapes.notePitch(8 + (int) Math.round(progress * 8)));
        }
    }

    /**
     * Arrival through a portal of the islands: a ring at the feet and a burst around the body in the colors of where
     * the player arrived (flames in the nether, rods of light in the end, portal light back on the island).
     */
    public void dimensionArrived(Player player, Dimension dimension) {
        Location feet = player.getLocation();
        sounds.play(player, Sound.PORTAL_TRAVEL, 0.2f, dimension == Dimension.END ? 1.7f : 1.3f);
        sounds.play(player, Sound.ENDERMAN_TELEPORT, 0.6f, dimension == null ? 1.2f : 0.8f);
        FxParticle ring = dimension == Dimension.NETHER ? FxParticle.FLAME
            : dimension == Dimension.END ? FxParticle.END_ROD : FxParticle.PORTAL;
        FxParticle burst = dimension == Dimension.NETHER ? FxParticle.LAVA
            : dimension == Dimension.END ? FxParticle.WITCH : FxParticle.END_ROD;
        for (double[] p : Shapes.ring(24, 1.1, 0)) {
            particles.point(ring, feet.clone().add(p[0], 0.15, p[1]));
        }
        Location body = feet.clone().add(0, 1.0, 0);
        for (double[] v : Shapes.sphere(dimension == Dimension.NETHER ? 8 : 18)) {
            particles.point(burst, body.clone().add(v[0] * 0.9, v[1] * 0.9, v[2] * 0.9));
        }
    }

    /** A portal of the islands opens: portal light pours out of it with the portal's hum. */
    public void portalLit(Location center, boolean end) {
        sounds.playAt(center, end ? Sound.ENDERDRAGON_GROWL : Sound.PORTAL_TRIGGER, end ? 0.4f : 0.5f,
            end ? 1.6f : 1.4f);
        sounds.playAt(center, Sound.LEVEL_UP, 0.6f, end ? 0.7f : 1.0f);
        particles.spawn(end ? FxParticle.END_ROD : FxParticle.PORTAL, center, 60, 0.8, 1.2, 0.8, end ? 0.05 : 0.6);
        particles.spawn(FxParticle.WITCH, center, 16, 0.6, 1.0, 0.6, 0.02);
    }

    /** Arrival through /ilha casa: a portal ring bursts at the player's feet with a burst of light. */
    public void teleportArrived(Player player) {
        Location feet = player.getLocation();
        sounds.play(player, Sound.ENDERMAN_TELEPORT, 0.6f, 1.2f);
        for (double[] p : Shapes.ring(24, 1.1, 0)) {
            particles.point(FxParticle.PORTAL, feet.clone().add(p[0], 0.15, p[1]));
        }
        Location body = feet.clone().add(0, 1.0, 0);
        for (double[] v : Shapes.sphere(18)) {
            particles.point(FxParticle.END_ROD, body.clone().add(v[0] * 0.9, v[1] * 0.9, v[2] * 0.9));
        }
    }

    public void teleportCancelled(Player player) {
        particles.spawn(FxParticle.LARGE_SMOKE, player.getLocation().add(0, 1, 0), 8, 0.3, 0.4, 0.3, 0.01);
        sounds.play(player, Sound.NOTE_BASS, 0.8f, Shapes.notePitch(0));
    }

    public void inviteReceived(Player player) {
        chime(player, 12, 2);
        particles.spawn(FxParticle.NOTE, player.getLocation().add(0, 2.3, 0), 4, 0.5, 0.2, 0.5, 1);
    }

    /** A new member joins: sparks around them, a fanfare, a heart. */
    public void memberJoined(Player player) {
        sounds.play(player, Sound.LEVEL_UP, 0.8f, 1.2f);
        later(8, () -> {
            if (player.isOnline()) {
                sounds.play(player, Sound.FIREWORK_TWINKLE, 0.7f, 1.1f);
            }
        });
        Location head = player.getLocation().add(0, 1.4, 0);
        for (double[] v : Shapes.sphere(26)) {
            particles.point(FxParticle.FIREWORK, head.clone().add(v[0] * 1.2, v[1] * 1.2, v[2] * 1.2));
        }
        particles.spawn(FxParticle.HEART, head.clone().add(0, 0.9, 0), 3, 0.4, 0.2, 0.4, 0);
    }

    /** A teammate joined somewhere else: a soft chime for the rest of the team. */
    public void teamChime(Player player) {
        sounds.play(player, Sound.ORB_PICKUP, 0.5f, 1.2f);
    }

    /** Removed or left: a puff of smoke and a falling bass line. */
    public void farewell(Player player) {
        particles.spawn(FxParticle.LARGE_SMOKE, player.getLocation().add(0, 1, 0), 10, 0.3, 0.5, 0.3, 0.01);
        int[] notes = {12, 7, 0};
        for (int i = 0; i < notes.length; i++) {
            int note = notes[i];
            later(i * 4, () -> {
                if (player.isOnline()) {
                    sounds.play(player, Sound.NOTE_BASS, 0.8f, Shapes.notePitch(note));
                }
            });
        }
    }

    /** A new home point: a green ring and a glint at the player's feet. */
    public void homeSet(Player player) {
        Location feet = player.getLocation();
        for (double[] p : Shapes.ring(18, 0.8, 0)) {
            particles.point(FxParticle.HAPPY_VILLAGER, feet.clone().add(p[0], 0.1, p[1]));
        }
        particles.spawn(FxParticle.WAX_ON, feet.clone().add(0, 0.5, 0), 6, 0.3, 0.3, 0.3, 0);
        sounds.play(player, Sound.ORB_PICKUP, 0.7f, 1.4f);
        sounds.play(player, Sound.NOTE_PLING, 0.6f, Shapes.notePitch(19));
    }

    /** Someone tried to touch an island that is not theirs. */
    public void denied(Player player, Location block) {
        particles.spawn(FxParticle.SMOKE, block.clone().add(0.5, 0.6, 0.5), 5, 0.2, 0.2, 0.2, 0.01);
        sounds.play(player, Sound.NOTE_BASS, 0.6f, Shapes.notePitch(3));
    }

    /** Lava just hardened into obsidian: a few purple sparks rise from it. */
    public void obsidianFormed(Location blockCorner) {
        Location top = blockCorner.clone().add(0.5, 1.05, 0.5);
        for (double[] p : Shapes.ring(12, 0.55, 0)) {
            particles.point(FxParticle.PORTAL, top.clone().add(p[0], 0, p[1]));
        }
        particles.spawn(FxParticle.WITCH, top, 6, 0.25, 0.2, 0.25, 0.01);
    }

    /** The team player near new obsidian hears a soft "look here". */
    public void obsidianTip(Player player) {
        sounds.play(player, Sound.NOTE_PLING, 0.6f, Shapes.notePitch(14));
    }

    /** The bucket took the lava back: the obsidian melts in a burst of lava and flame. */
    public void obsidianScooped(Player player, Location blockCorner) {
        Location center = blockCorner.clone().add(0.5, 0.5, 0.5);
        particles.spawn(FxParticle.LAVA, center, 8, 0.3, 0.3, 0.3, 0);
        particles.spawn(FxParticle.FLAME, center, 10, 0.3, 0.3, 0.3, 0.02);
        particles.spawn(FxParticle.DRIPPING_LAVA, center.clone().add(0, 0.4, 0), 6, 0.3, 0.1, 0.3, 0);
        sounds.play(player, Sound.LAVA_POP, 0.9f, 1.0f);
        sounds.play(player, Sound.FIZZ, 0.4f, 1.6f);
        later(4, () -> {
            if (player.isOnline()) {
                success(player);
            }
        });
    }

    /** The generator made an ore: a glint where it appeared, bigger for a rare one. */
    public void oreGenerated(Location blockCorner, boolean rare) {
        Location center = blockCorner.clone().add(0.5, 0.5, 0.5);
        particles.spawn(FxParticle.CRIT_MAGIC, center, rare ? 14 : 5, 0.4, 0.4, 0.4, 0.05);
        if (rare) {
            for (double[] v : Shapes.sphere(16)) {
                particles.point(FxParticle.FIREWORK, center.clone().add(v[0] * 0.8, v[1] * 0.8, v[2] * 0.8));
            }
        }
    }

    /** A rare ore near a team player: a bright two-note ping. */
    public void rareOre(Player player) {
        sounds.play(player, Sound.NOTE_PLING, 0.8f, Shapes.notePitch(18));
        later(3, () -> {
            if (player.isOnline()) {
                sounds.play(player, Sound.NOTE_PLING, 0.8f, Shapes.notePitch(24));
            }
        });
    }

    /** A mission done: a rising three-note chime and a ring of happy villager sparks. */
    public void missionDone(Player player) {
        chime(player, 10, 3);
        Location feet = player.getLocation().add(0, 0.2, 0);
        for (double[] v : Shapes.sphere(20)) {
            particles.point(FxParticle.HAPPY_VILLAGER, feet.clone().add(v[0] * 1.1, Math.abs(v[1]) * 1.6, v[2] * 1.1));
        }
    }

    /**
     * The island went up a level (about 2 s): two golden spirals that climb around the player and burst into sparks
     * over their head, a level-up sound and a rising arpeggio. Follows the player if they move.
     */
    public void islandLevelUp(Player player) {
        sounds.play(player, Sound.LEVEL_UP, 0.9f, 1.0f);
        int[] notes = {12, 16, 19, 24};
        for (int i = 0; i < notes.length; i++) {
            int note = notes[i];
            later(4 + i * 4L, () -> {
                if (player.isOnline()) {
                    sounds.play(player, Sound.NOTE_PLING, 0.8f, Shapes.notePitch(note));
                }
            });
        }
        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                if (!player.isOnline() || tick > 30) {
                    cancel();
                    return;
                }
                Location feet = player.getLocation();
                if (tick < 24) {
                    double height = tick * 0.1;
                    double radius = 1.0 - tick * 0.025;
                    for (int strand = 0; strand < 2; strand++) {
                        double angle = tick * 0.5 + strand * Math.PI;
                        particles.dust(feet.clone().add(Math.cos(angle) * radius, height, Math.sin(angle) * radius),
                            GOLD);
                    }
                } else if (tick == 24) {
                    Location top = feet.clone().add(0, 2.6, 0);
                    for (double[] v : Shapes.sphere(30)) {
                        particles.point(FxParticle.FIREWORK, top.clone().add(v[0] * 0.9, v[1] * 0.9, v[2] * 0.9));
                    }
                    sounds.play(player, Sound.FIREWORK_TWINKLE, 0.8f, 1.2f);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0, 1);
    }

    /** The island changed biome: a wave of the biome's color spreads out on the ground, with a soft chime. */
    public void biomeChanged(Player player, int color) {
        sounds.play(player, Sound.AMBIENCE_RAIN, 0.5f, 1.4f);
        sounds.play(player, Sound.ORB_PICKUP, 0.6f, 0.7f);
        int[] notes = {7, 11, 14, 19};
        for (int i = 0; i < notes.length; i++) {
            int note = notes[i];
            later(3 + i * 3L, () -> {
                if (player.isOnline()) {
                    sounds.play(player, Sound.NOTE_PIANO, 0.7f, Shapes.notePitch(note));
                }
            });
        }
        Location center = player.getLocation().clone().add(0, 0.15, 0);
        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                if (!player.isOnline() || tick > 24) {
                    cancel();
                    return;
                }
                double radius = 0.6 + tick * 0.3;
                int points = 10 + tick * 2;
                for (int i = 0; i < points; i++) {
                    double angle = 2 * Math.PI * i / points + tick * 0.1;
                    particles.dust(center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius), color);
                }
                if (tick % 4 == 0) {
                    particles.point(FxParticle.HAPPY_VILLAGER, center.clone().add(Math.cos(tick) * radius * 0.5, 0.6,
                        Math.sin(tick) * radius * 0.5));
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0, 1);
    }

    /** A mission passed a quarter of the way: one soft note, higher at each quarter. */
    public void missionQuarter(Player player, int quarter) {
        sounds.play(player, Sound.NOTE_PLING, 0.35f, Shapes.notePitch(8 + quarter * 3));
    }

    /** The items of a mission are all there: two bright notes and a few sparks around the player. */
    public void missionReady(Player player) {
        sounds.play(player, Sound.ORB_PICKUP, 0.6f, 1.6f);
        later(3, () -> {
            if (player.isOnline()) {
                sounds.play(player, Sound.NOTE_PLING, 0.7f, Shapes.notePitch(19));
            }
        });
        Location chest = player.getLocation().add(0, 1.1, 0);
        for (double[] p : Shapes.ring(12, 0.8, 0)) {
            particles.point(FxParticle.CRIT_MAGIC, chest.clone().add(p[0], 0, p[1]));
        }
    }

    /**
     * A stage finished, the big moment (about 3 s): a golden shockwave on the ground, three strands of light that rise
     * around the player and close above their head, a burst of sparks, real fireworks in the island's colors and a
     * fanfare that ends on a chord. Everything follows the player if they move.
     */
    public void stageComplete(Player player) {
        sounds.play(player, Sound.LEVEL_UP, 1.0f, 0.8f);
        int[] fanfare = {12, 16, 19, 24, 19, 24, 28};
        int[] at = {0, 4, 8, 12, 20, 24, 28};
        for (int i = 0; i < fanfare.length; i++) {
            int note = fanfare[i];
            later(at[i] + 4, () -> {
                if (player.isOnline()) {
                    sounds.play(player, Sound.NOTE_PLING, 0.9f, Shapes.notePitch(note));
                }
            });
        }
        later(32, () -> {
            if (player.isOnline()) {
                // The final chord: three notes at once.
                for (int note : new int[]{12, 16, 19}) {
                    sounds.play(player, Sound.NOTE_PIANO, 0.8f, Shapes.notePitch(note));
                }
                sounds.play(player, Sound.FIREWORK_LARGE_BLAST, 0.9f, 1.0f);
            }
        });
        later(40, () -> {
            if (player.isOnline()) {
                sounds.play(player, Sound.FIREWORK_TWINKLE, 0.9f, 1.0f);
            }
        });

        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                if (!player.isOnline() || tick > 70) {
                    cancel();
                    return;
                }
                Location feet = player.getLocation();
                // 1) Shockwave: a golden ring that runs out over the ground.
                if (tick <= 12) {
                    double radius = 0.4 + tick * 0.3;
                    for (double[] p : Shapes.ring(10 + tick * 2, radius, tick * 0.2)) {
                        particles.dust(feet.clone().add(p[0], 0.15, p[1]), GOLD);
                    }
                    if (tick % 3 == 0) {
                        particles.spawn(FxParticle.CLOUD, feet.clone().add(0, 0.1, 0), 4, radius * 0.6, 0, radius * 0.6,
                            0.01);
                    }
                }
                // 2) Three strands of light rise around the player and close above the head.
                if (tick <= 30) {
                    double progress = tick / 30.0;
                    double height = progress * 3.0;
                    double radius = 1.1 * (1 - progress * 0.85);
                    for (int strand = 0; strand < 3; strand++) {
                        double a = tick * 0.42 + strand * (Math.PI * 2 / 3);
                        Location point = feet.clone().add(Math.cos(a) * radius, height, Math.sin(a) * radius);
                        particles.point(FxParticle.END_ROD, point);
                        particles.dust(point, strand == 0 ? GOLD : strand == 1 ? LIME : AQUA);
                    }
                    if (tick % 2 == 0) {
                        particles.spawn(FxParticle.ENCHANT, feet.clone().add(0, 1, 0), 6, 0.8, 0.6, 0.8, 0.6);
                    }
                }
                // 3) Burst where the strands meet, and the fireworks.
                if (tick == 30) {
                    Location top = feet.clone().add(0, 3.1, 0);
                    for (double[] v : Shapes.sphere(40)) {
                        particles.point(FxParticle.FIREWORK, top.clone().add(v[0] * 1.6, v[1] * 1.6, v[2] * 1.6));
                    }
                    particles.spawn(FxParticle.HAPPY_VILLAGER, feet.clone().add(0, 1, 0), 24, 1.6, 1, 1.6, 0);
                    fireworks(feet);
                }
                // 4) A slow crown of gold over the head while the fireworks bloom.
                if (tick > 30 && tick % 2 == 0) {
                    Location head = feet.clone().add(0, 2.4, 0);
                    for (double[] p : Shapes.ring(8, 0.55, tick * 0.15)) {
                        particles.dust(head.clone().add(p[0], 0, p[1]), GOLD);
                    }
                }
                tick++;
            }
        }.runTaskTimer(plugin, 1, 1);
    }

    /** Gold, green and aqua: the colors of the stage card. */
    private static final int GOLD = 0xFFC83D;
    private static final int LIME = 0x7CFF6B;
    private static final int AQUA = 0x55FFFF;

    /** Three real fireworks around the player, power 0 so they burst just above (they do no damage on 1.7.10). */
    private void fireworks(Location feet) {
        Color[][] palettes = {{Color.fromRGB(GOLD), Color.YELLOW}, {Color.fromRGB(LIME), Color.LIME},
            {Color.fromRGB(AQUA), Color.AQUA}};
        FireworkEffect.Type[] types = {FireworkEffect.Type.BALL_LARGE, FireworkEffect.Type.STAR,
            FireworkEffect.Type.BURST};
        double[][] spots = Shapes.ring(3, 2.2, 0.5);
        for (int i = 0; i < 3; i++) {
            int index = i;
            later(i * 5L, () -> {
                try {
                    Location spot = feet.clone().add(spots[index][0], 0.5, spots[index][1]);
                    Firework firework = spot.getWorld().spawn(spot, Firework.class);
                    FireworkMeta meta = firework.getFireworkMeta();
                    meta.addEffect(FireworkEffect.builder().with(types[index]).withColor(palettes[index])
                        .withFade(Color.WHITE).withTrail().withFlicker().build());
                    meta.setPower(0);
                    firework.setFireworkMeta(meta);
                } catch (RuntimeException | LinkageError e) {
                    // No fireworks on this server: the particles are enough.
                }
            });
        }
    }

    private void later(long ticks, Runnable action) {
        if (ticks <= 0) {
            action.run();
        } else {
            plugin.getServer().getScheduler().runTaskLater(plugin, action, ticks);
        }
    }
}
