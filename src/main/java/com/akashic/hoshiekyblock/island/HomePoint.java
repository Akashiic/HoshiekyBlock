package com.akashic.hoshiekyblock.island;

import org.bukkit.Location;
import org.bukkit.World;

/** Where an island's team arrives: feet position and facing, in the island world. */
public record HomePoint(double x, double y, double z, float yaw, float pitch) {

    public Location toLocation(World world) {
        return new Location(world, x, y, z, yaw, pitch);
    }

    public static HomePoint of(Location location) {
        return new HomePoint(location.getX(), location.getY(), location.getZ(), location.getYaw(),
            location.getPitch());
    }
}
