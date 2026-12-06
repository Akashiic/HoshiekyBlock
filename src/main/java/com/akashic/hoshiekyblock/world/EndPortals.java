package com.akashic.hoshiekyblock.world;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import org.bukkit.Bukkit;

/**
 * In 1.7.10 an end portal block removes itself as soon as it is added anywhere but dimension 0, unless the static
 * flag {@code BlockEndPortal.field_149948_a} is on (vanilla turns it on while it builds the exit portal). The island
 * worlds are other dimensions, so the plugin turns the flag on around its own end portal blocks. Without the field
 * (another server), the blocks are placed anyway and may vanish.
 */
public final class EndPortals {

    private static final Field FLAG = findFlag();

    private EndPortals() {}

    private static Field findFlag() {
        try {
            Class<?> block = Class.forName("net.minecraft.block.BlockEndPortal", false,
                Bukkit.getServer() == null ? EndPortals.class.getClassLoader()
                    : Bukkit.getServer().getClass().getClassLoader());
            for (String name : new String[] {"field_149948_a", "a"}) {
                try {
                    Field field = block.getDeclaredField(name);
                    if (field.getType() == boolean.class && Modifier.isStatic(field.getModifiers())) {
                        field.setAccessible(true);
                        return field;
                    }
                } catch (NoSuchFieldException e) {
                    // the next name
                }
            }
        } catch (ClassNotFoundException | LinkageError | RuntimeException e) {
            // not a Forge 1.7.10 server
        }
        return null;
    }

    /** Whether end portal blocks will stay where the plugin puts them. */
    public static boolean available() {
        return FLAG != null;
    }

    /** Runs {@code placement} with the flag on, so the end portal blocks it adds stay. */
    public static void keep(Runnable placement) {
        if (FLAG == null) {
            placement.run();
            return;
        }
        boolean before;
        try {
            before = FLAG.getBoolean(null);
            FLAG.setBoolean(null, true);
        } catch (IllegalAccessException e) {
            placement.run();
            return;
        }
        try {
            placement.run();
        } finally {
            try {
                FLAG.setBoolean(null, before);
            } catch (IllegalAccessException e) {
                // it was writable a moment ago
            }
        }
    }
}
