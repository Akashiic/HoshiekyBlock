package com.akashic.hoshiekyblock.fx;

import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;

/** A boss bar shown to a few players; does nothing when boss bars are off or unsupported. */
public interface ProgressBar {

    void show(Player player);

    /** Clamped to [0, 1]. */
    void progress(double value);

    void title(String title);

    void color(BarColor color);

    /** Takes the bar away from everyone. Idempotent. */
    void close();

    ProgressBar NONE = new ProgressBar() {
        @Override
        public void show(Player player) {}

        @Override
        public void progress(double value) {}

        @Override
        public void title(String title) {}

        @Override
        public void color(BarColor color) {}

        @Override
        public void close() {}
    };
}
