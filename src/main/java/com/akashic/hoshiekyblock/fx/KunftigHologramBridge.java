package com.akashic.hoshiekyblock.fx;

import java.util.List;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import com.akashic.kunftig.api.bukkit.hologram.Hologram;
import com.akashic.kunftig.api.bukkit.hologram.KunftigHolograms;

/** The only class that names the Kunftig hologram API; loaded only after {@link Holograms} found the mod. */
final class KunftigHologramBridge {

    private KunftigHologramBridge() {}

    static Holograms.Handle create(Location at, List<String> lines) {
        if (!KunftigHolograms.isAvailable()) {
            return null;
        }
        List<String> shown = lines.size() > KunftigHolograms.MAX_LINES ? lines.subList(0, KunftigHolograms.MAX_LINES)
            : lines;
        Hologram hologram = KunftigHolograms.create(at, shown);
        return () -> {
            if (!hologram.isRemoved()) {
                hologram.remove();
            }
        };
    }

    static boolean draws(Player player) {
        return KunftigHolograms.isAvailable() && KunftigHolograms.drawsHolograms(player);
    }
}
