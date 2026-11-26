package com.akashic.hoshiekyblock.fx;

import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;

import com.akashic.hoshiekyblock.config.Settings;
import com.akashic.hoshiekyblock.text.ChatCenter;

/**
 * Titles, action bar and boss bars. On Crucible these Bukkit calls are drawn by NecroTempus (server and client mod);
 * without it they fall back to chat (titles) or are skipped (action bar, boss bar). Any failure of a call switches
 * that feature to its fallback, reported once.
 */
public final class Hud {

    private final Logger logger;
    private final Settings.Effects effects;
    private boolean titles;
    private boolean actionBar;
    private boolean bossBar;

    public Hud(Logger logger, Settings.Effects effects, boolean necroTempus) {
        this.logger = logger;
        this.effects = effects;
        this.titles = necroTempus;
        this.actionBar = necroTempus;
        this.bossBar = necroTempus;
    }

    /** Whether titles, action bar and boss bars reach the client (NecroTempus present and working). */
    public boolean nativeHud() {
        return titles && actionBar && bossBar;
    }

    public void title(Player player, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        if (!effects.titles()) {
            return;
        }
        if (titles) {
            try {
                player.sendTitle(title, subtitle, fadeIn, stay, fadeOut);
                return;
            } catch (RuntimeException | LinkageError e) {
                titles = false;
                logger.log(Level.WARNING, "Títulos indisponíveis (NecroTempus?); usando o chat.", e);
            }
        }
        if (!title.isEmpty()) {
            player.sendMessage(ChatCenter.center(title));
        }
        if (!subtitle.isEmpty()) {
            player.sendMessage(ChatCenter.center(subtitle));
        }
    }

    /** Text above the hotbar; with {@code chatFallback}, sent to chat when the action bar is unavailable. */
    public void actionBar(Player player, String text, boolean chatFallback) {
        if (!effects.actionBar()) {
            if (chatFallback) {
                player.sendMessage(text);
            }
            return;
        }
        if (actionBar) {
            try {
                player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(text));
                return;
            } catch (RuntimeException | LinkageError e) {
                actionBar = false;
                logger.log(Level.WARNING, "Action bar indisponível (NecroTempus?); usando o chat.", e);
            }
        }
        if (chatFallback) {
            player.sendMessage(text);
        }
    }

    public ProgressBar bar(String title, BarColor color, BarStyle style) {
        if (!effects.bossBar() || !bossBar) {
            return ProgressBar.NONE;
        }
        try {
            BossBar bar = Bukkit.createBossBar(title, color, style);
            if (bar == null) {
                throw new IllegalStateException("createBossBar devolveu null");
            }
            return new Native(bar);
        } catch (RuntimeException | LinkageError e) {
            bossBar = false;
            logger.log(Level.WARNING, "Boss bar indisponível (NecroTempus?); desligada.", e);
            return ProgressBar.NONE;
        }
    }

    private final class Native implements ProgressBar {

        private final BossBar bar;
        private boolean closed;

        Native(BossBar bar) {
            this.bar = bar;
        }

        @Override
        public void show(Player player) {
            guard(() -> bar.addPlayer(player));
        }

        @Override
        public void progress(double value) {
            double clamped = Double.isNaN(value) ? 0 : Math.max(0, Math.min(1, value));
            guard(() -> bar.setProgress(clamped));
        }

        @Override
        public void title(String title) {
            guard(() -> bar.setTitle(title));
        }

        @Override
        public void color(BarColor color) {
            guard(() -> bar.setColor(color));
        }

        @Override
        public void close() {
            if (!closed) {
                closed = true;
                try {
                    bar.removeAll();
                    bar.setVisible(false);
                } catch (RuntimeException | LinkageError e) {
                    logger.log(Level.FINE, "Falha ao fechar a boss bar", e);
                }
            }
        }

        private void guard(Runnable call) {
            if (closed) {
                return;
            }
            try {
                call.run();
            } catch (RuntimeException | LinkageError e) {
                logger.log(Level.WARNING, "Falha na boss bar", e);
                close();
            }
        }
    }
}
