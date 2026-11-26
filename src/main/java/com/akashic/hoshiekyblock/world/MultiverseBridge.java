package com.akashic.hoshiekyblock.world;

import org.bukkit.World;
import org.bukkit.WorldType;
import org.bukkit.plugin.Plugin;

import com.onarandombox.MultiverseCore.MultiverseCore;
import com.onarandombox.MultiverseCore.api.MVWorldManager;

/**
 * Registers the island world in Multiverse-Core, so {@code /mv tp}, {@code /mvm set} and the rest work on it and
 * Multiverse remembers it with this plugin as its generator. Loaded only when Multiverse-Core is enabled (the class
 * names Multiverse types).
 */
final class MultiverseBridge {

    private MultiverseBridge() {}

    /** Whether the world was already registered or has just been; false if Multiverse refused it. */
    static boolean register(Plugin multiverse, World world, String generatorId) {
        MVWorldManager manager = ((MultiverseCore) multiverse).getMVWorldManager();
        if (manager.isMVWorld(world.getName())) {
            return true;
        }
        return manager.addWorld(world.getName(), world.getEnvironment(), String.valueOf(world.getSeed()),
            WorldType.FLAT, Boolean.FALSE, generatorId);
    }
}
