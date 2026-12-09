package com.akashic.hoshiekyblock.world;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Keeps the world generators of mods (Forge's {@code IWorldGenerator}: ores, structures, ruins, trees...) out of the
 * island worlds. Forge runs every one of them on each new chunk of every world, the void ones included, after the
 * chunk generator; mods that only check "is this a nether/end provider" then build their terrain and structures in the
 * middle of the void. Each registered generator is replaced in {@code GameRegistry} by a wrapper that does nothing in
 * an island world and calls the original elsewhere.
 *
 * <p>Crucible checks a per-world switch ({@code worldgen-<mod>-<Class>} in the world settings of cauldron.yml) before
 * each generator, keyed by the generator's class name, so behind a wrapper that check would see the wrapper's class.
 * The wrapper therefore asks the same switch itself, for the original class and for each world, so those settings
 * keep working (Crucible's own check remembers the first world's answer for every world). {@link #uninstall} puts the
 * originals back when the plugin stops.
 */
public final class ModWorldGen {

    private final Logger logger;
    private final Predicate<String> islandWorld;
    private Set<Object> generators;
    private Map<Object, Integer> weights;
    private Field sorted;
    private Map<String, String> modOf;
    private Class<?> generatorType;
    private boolean failed;

    public ModWorldGen(Logger logger, Predicate<String> islandWorld) {
        this.logger = logger;
        this.islandWorld = islandWorld;
    }

    /** Wraps the generators not wrapped yet; returns how many were wrapped now (0 off Forge or on failure). */
    @SuppressWarnings("unchecked")
    public synchronized int install() {
        if (failed) {
            return 0;
        }
        try {
            if (generators == null) {
                ClassLoader loader = org.bukkit.Bukkit.getServer().getClass().getClassLoader();
                Class<?> registry = Class.forName("cpw.mods.fml.common.registry.GameRegistry", true, loader);
                generatorType = Class.forName("cpw.mods.fml.common.IWorldGenerator", false, loader);
                generators = (Set<Object>) staticField(registry, "worldGenerators");
                weights = (Map<Object, Integer>) staticField(registry, "worldGeneratorIndex");
                modOf = (Map<String, String>) staticField(registry, "worldGenMap");
                sorted = registry.getDeclaredField("sortedGeneratorList");
                sorted.setAccessible(true);
            }
            List<Object> plain = new ArrayList<>();
            for (Object generator : generators) {
                if (!isWrapper(generator)) {
                    plain.add(generator);
                }
            }
            for (Object original : plain) {
                Object wrapper = Proxy.newProxyInstance(generatorType.getClassLoader(), new Class<?>[] {generatorType},
                    new Skip(original));
                Integer weight = weights.remove(original);
                generators.remove(original);
                generators.add(wrapper);
                weights.put(wrapper, weight == null ? 0 : weight);
            }
            if (!plain.isEmpty()) {
                sorted.set(null, null); // Forge sorts them again when it next needs them.
            }
            return plain.size();
        } catch (ClassNotFoundException e) {
            failed = true; // Not a Forge server: nothing to keep out.
            return 0;
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed = true;
            logger.log(Level.WARNING, "Não foi possível desligar a geração dos mods nos mundos das ilhas; terreno e "
                + "estruturas de mods podem aparecer em chunks novos deles.", e);
            return 0;
        }
    }

    /** Puts the original generators back (plugin stopping: the wrappers belong to this plugin's classes). */
    public synchronized void uninstall() {
        if (generators == null) {
            return;
        }
        try {
            for (Object generator : new ArrayList<>(generators)) {
                if (isWrapper(generator)) {
                    Object original = ((Skip) Proxy.getInvocationHandler(generator)).original;
                    Integer weight = weights.remove(generator);
                    generators.remove(generator);
                    generators.add(original);
                    weights.put(original, weight == null ? 0 : weight);
                }
            }
            sorted.set(null, null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            logger.log(Level.WARNING, "Não foi possível devolver os geradores dos mods", e);
        }
    }

    private static boolean isWrapper(Object generator) {
        return Proxy.isProxyClass(generator.getClass()) && Proxy.getInvocationHandler(generator) instanceof Skip;
    }

    private static Object staticField(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    /** One wrapped generator. */
    private final class Skip implements InvocationHandler {

        final Object original;
        /** world name → Crucible's switch for this generator in that world. */
        private final Map<String, Boolean> enabled = new ConcurrentHashMap<>();
        private volatile String key;

        Skip(Object original) {
            this.original = original;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            switch (method.getName()) {
                case "equals":
                    return proxy == args[0];
                case "hashCode":
                    return System.identityHashCode(proxy);
                case "toString":
                    return original.toString();
                default:
                    break;
            }
            if (method.getName().equals("generate") && args != null && args.length == 6) {
                Object world = args[3];
                String name = worldName(world);
                if (name != null && (islandWorld.test(name) || !enabled.computeIfAbsent(name, n -> enabledIn(world)))) {
                    return null;
                }
            }
            try {
                return method.invoke(original, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }

        /** Crucible's {@code worldgen-<mod>-<Class>} switch of the world; true when it cannot be read. */
        private boolean enabledIn(Object world) {
            try {
                if (key == null) {
                    String mod = modOf.get(original.getClass().getName());
                    key = "worldgen-" + mod + "-" + original.getClass().getSimpleName();
                }
                Object config = field(world.getClass(), "cauldronConfig").get(world);
                if (config == null) {
                    return true;
                }
                return (boolean) config.getClass().getMethod("getBoolean", String.class, boolean.class)
                    .invoke(config, key, true);
            } catch (ReflectiveOperationException | RuntimeException e) {
                return true;
            }
        }
    }

    private static final Map<Class<?>, Method> GET_WORLD = new ConcurrentHashMap<>();

    /** The Bukkit name of a Minecraft world, or null if it cannot be read. */
    private static String worldName(Object world) {
        try {
            Method getWorld = GET_WORLD.get(world.getClass());
            if (getWorld == null) {
                getWorld = world.getClass().getMethod("getWorld");
                GET_WORLD.put(world.getClass(), getWorld);
            }
            Object bukkit = getWorld.invoke(world);
            return bukkit instanceof org.bukkit.World w ? w.getName() : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                Field field = c.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException e) {
                // Look in the superclass.
            }
        }
        throw new NoSuchFieldException(name);
    }
}
