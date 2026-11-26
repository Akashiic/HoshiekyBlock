package com.akashic.hoshiekyblock.teleport;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import org.bukkit.Location;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import com.akashic.hoshiekyblock.HoshiekyBlockPlugin;
import com.akashic.hoshiekyblock.fx.ProgressBar;

/**
 * Teleports with a short charge-up: the player stands still for a few seconds while a boss bar drains and portal
 * light spirals around them; moving or taking damage cancels it. On arrival the player is shielded from fall damage
 * for a moment, in case the ground under them has changed.
 */
public final class TeleportService {

    /** Permission that skips the charge-up. */
    public static final String BYPASS_PERMISSION = "hoshiekyblock.espera.ignorar";
    /** How long, after arriving, fall damage is ignored. */
    static final long FALL_SHIELD_MILLIS = 5_000;
    /** How far (squared, blocks) the player may drift while charging. */
    static final double MOVE_TOLERANCE_SQUARED = 0.35 * 0.35;

    private final HoshiekyBlockPlugin plugin;
    private final Map<UUID, Charge> charging = new HashMap<>();
    private final Map<UUID, Long> fallShield = new HashMap<>();

    public TeleportService(HoshiekyBlockPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Starts a teleport. {@code destination} is evaluated at the moment of arrival (so it is safe then, not just
     * when the command was typed); a {@code null} destination aborts with {@code teleporte.sem-destino}.
     */
    public void teleport(Player player, Supplier<Location> destination, Runnable arrived) {
        cancel(player, null);
        int seconds = plugin.settings().warmupSeconds();
        if (seconds <= 0 || player.hasPermission(BYPASS_PERMISSION)) {
            arrive(player, destination, arrived, ProgressBar.NONE);
            return;
        }
        Charge charge = new Charge(player, destination, arrived, seconds * 20);
        charging.put(player.getUniqueId(), charge);
        charge.runTaskTimer(plugin, 0, 1);
    }

    /**
     * Teleports at once, with the fall shield; no effects. False when it did not happen: the player is dead or
     * another plugin cancelled the teleport.
     */
    public boolean teleportNow(Player player, Location destination) {
        cancel(player, null);
        if (player.isDead()) {
            return false;
        }
        player.setFallDistance(0);
        if (!player.teleport(destination)) {
            return false;
        }
        player.setFallDistance(0);
        fallShield.put(player.getUniqueId(), System.currentTimeMillis() + FALL_SHIELD_MILLIS);
        return true;
    }

    public boolean isCharging(UUID player) {
        return charging.containsKey(player);
    }

    /** Whether fall damage should be ignored for this player right now. */
    public boolean isFallShielded(UUID player) {
        Long until = fallShield.get(player);
        if (until == null) {
            return false;
        }
        if (System.currentTimeMillis() > until) {
            fallShield.remove(player);
            return false;
        }
        return true;
    }

    /** Called on every block-changing move of a player. */
    public void moved(Player player, Location to) {
        Charge charge = charging.get(player.getUniqueId());
        if (charge != null && plugin.settings().cancelOnMove() && (to.getWorld() != charge.origin.getWorld()
            || to.distanceSquared(charge.origin) > MOVE_TOLERANCE_SQUARED)) {
            cancel(player, "teleporte.cancelado-movimento");
        }
    }

    public void damaged(Player player) {
        if (charging.containsKey(player.getUniqueId())) {
            cancel(player, "teleporte.cancelado-dano");
        }
    }

    public void quit(UUID player) {
        Charge charge = charging.remove(player);
        if (charge != null) {
            charge.stop();
        }
        fallShield.remove(player);
    }

    /** Cancels a pending teleport; {@code messageKey} (may be {@code null}) explains why. */
    public void cancel(Player player, String messageKey) {
        Charge charge = charging.remove(player.getUniqueId());
        if (charge == null) {
            return;
        }
        charge.stop();
        if (messageKey != null) {
            plugin.hud().actionBar(player, plugin.messages().text(messageKey), true);
            plugin.effects().teleportCancelled(player);
            ProgressBar bar = plugin.hud().bar(plugin.messages().text("bossbar.teleporte-cancelado"), BarColor.RED,
                BarStyle.SOLID);
            bar.progress(1);
            bar.show(player);
            plugin.getServer().getScheduler().runTaskLater(plugin, bar::close, 30);
        }
    }

    public void shutdown() {
        for (Charge charge : charging.values()) {
            charge.stop();
        }
        charging.clear();
        fallShield.clear();
    }

    private void arrive(Player player, Supplier<Location> destination, Runnable arrived, ProgressBar bar) {
        Location target = destination.get();
        if (target == null) {
            bar.close();
            plugin.messages().chat(player, "teleporte.sem-destino");
            plugin.effects().error(player);
            return;
        }
        if (!teleportNow(player, target)) {
            bar.close();
            plugin.messages().chat(player, "teleporte.bloqueado");
            plugin.effects().error(player);
            return;
        }
        plugin.effects().teleportArrived(player);
        arrived.run();
        bar.color(BarColor.GREEN);
        bar.progress(1);
        bar.title(plugin.messages().text("bossbar.teleporte-chegou"));
        plugin.getServer().getScheduler().runTaskLater(plugin, bar::close, 30);
    }

    private final class Charge extends BukkitRunnable {

        private final Player player;
        private final Supplier<Location> destination;
        private final Runnable arrived;
        private final int totalTicks;
        private final Location origin;
        private final ProgressBar bar;
        private int tick;

        Charge(Player player, Supplier<Location> destination, Runnable arrived, int totalTicks) {
            this.player = player;
            this.destination = destination;
            this.arrived = arrived;
            this.totalTicks = totalTicks;
            this.origin = player.getLocation();
            this.bar = plugin.hud().bar(title(totalTicks), BarColor.PURPLE, BarStyle.SOLID);
            bar.progress(1);
            bar.show(player);
        }

        @Override
        public void run() {
            if (!player.isOnline()) {
                quit(player.getUniqueId());
                return;
            }
            double progress = tick / (double) totalTicks;
            bar.progress(1 - progress);
            if (tick % 20 == 0) {
                bar.title(title(totalTicks - tick));
                plugin.hud().actionBar(player, plugin.messages().text("teleporte.nao-se-mova"), false);
            }
            plugin.effects().teleportCharging(player, tick, progress);
            if (tick >= totalTicks) {
                charging.remove(player.getUniqueId());
                cancel();
                arrive(player, destination, arrived, bar);
                return;
            }
            tick++;
        }

        private String title(int ticksLeft) {
            int seconds = (ticksLeft + 19) / 20;
            return plugin.messages().text("bossbar.teleportando", "segundos", String.valueOf(seconds));
        }

        void stop() {
            try {
                cancel();
            } catch (IllegalStateException e) {
                // Not scheduled yet.
            }
            bar.close();
        }
    }
}
