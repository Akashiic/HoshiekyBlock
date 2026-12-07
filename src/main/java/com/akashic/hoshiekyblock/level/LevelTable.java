package com.akashic.hoshiekyblock.level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.bukkit.configuration.ConfigurationSection;

import com.akashic.hoshiekyblock.mission.ItemKey;

/**
 * {@code niveis.yml}: what each block on an island is worth, how many points make a level, and the caps on blocks
 * anyone can pile up for free (cobblestone from the generator). Blocks are counted by numeric id and data, the way a
 * chunk stores them; an entry without data covers every data value. Liquids and air are never worth anything.
 * Pure (no server): {@link #points} works on counts taken off the main thread.
 */
public final class LevelTable {

    /** One kind of block on the island, as counted: what it is, how many, how many counted and what they gave. */
    public record Contribution(int id, int data, long count, long counted, long points) {}

    private final int pointsPerLevel;
    private final int cooldownSeconds;
    private final int refreshMinutes;
    private final int defaultValue;
    /** id*16+data → value. */
    private final Map<Integer, Integer> exact = new HashMap<>();
    /** id → value, for every data. */
    private final Map<Integer, Integer> byId = new HashMap<>();
    /** id → most blocks of that id (all data together) that count. */
    private final Map<Integer, Long> limits = new HashMap<>();

    private LevelTable(int pointsPerLevel, int cooldownSeconds, int refreshMinutes, int defaultValue) {
        this.pointsPerLevel = pointsPerLevel;
        this.cooldownSeconds = cooldownSeconds;
        this.refreshMinutes = refreshMinutes;
        this.defaultValue = defaultValue;
    }

    /** No file: every block worth 1, 100 points a level. */
    public static LevelTable empty() {
        return new LevelTable(100, 60, 20, 1);
    }

    @SuppressWarnings("deprecation") // Material#getId: chunks store numeric ids on 1.7.10.
    public static LevelTable read(ConfigurationSection root, List<String> warnings) {
        LevelTable table = new LevelTable(Math.max(1, root.getInt("pontos-por-nivel", 100)),
            Math.max(0, root.getInt("recarga-segundos", 60)), Math.max(0, root.getInt("recalcular-minutos", 20)),
            Math.max(0, root.getInt("outros-blocos", 1)));
        ConfigurationSection blocks = root.getConfigurationSection("blocos");
        if (blocks != null) {
            for (String key : blocks.getKeys(false)) {
                try {
                    ItemKey item = ItemKey.parse(key, ItemKey.ANY_DATA);
                    int value = Math.max(0, blocks.getInt(key));
                    int id = item.material().getId();
                    if (item.data() == ItemKey.ANY_DATA) {
                        table.byId.put(id, value);
                    } else {
                        table.exact.put(id * 16 + item.data(), value);
                    }
                } catch (IllegalArgumentException e) {
                    warnings.add("niveis.yml: blocos." + key + ": " + e.getMessage());
                }
            }
        }
        ConfigurationSection caps = root.getConfigurationSection("limites");
        if (caps != null) {
            for (String key : caps.getKeys(false)) {
                try {
                    table.limits.put(ItemKey.parse(key, ItemKey.ANY_DATA).material().getId(),
                        Math.max(0L, caps.getLong(key)));
                } catch (IllegalArgumentException e) {
                    warnings.add("niveis.yml: limites." + key + ": " + e.getMessage());
                }
            }
        }
        return table;
    }

    public int pointsPerLevel() {
        return pointsPerLevel;
    }

    /** Seconds between two calculations of the same island asked by players. */
    public int cooldownSeconds() {
        return cooldownSeconds;
    }

    /** Minutes between automatic calculations of the islands of players online; 0 turns them off. */
    public int refreshMinutes() {
        return refreshMinutes;
    }

    /** Most blocks of the id that count, or {@link Long#MAX_VALUE} without a limit. */
    public long limit(int id) {
        return limits.getOrDefault(id, Long.MAX_VALUE);
    }

    public int level(long points) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0, points) / pointsPerLevel);
    }

    /** What one block is worth. */
    public int value(int id, int data) {
        if (id <= 0 || id >= 8 && id <= 11) {
            return 0; // Air, water and lava.
        }
        Integer value = exact.get(id * 16 + data);
        if (value != null) {
            return value;
        }
        value = byId.get(id);
        return value != null ? value : defaultValue;
    }

    /** Key of a block in a count map. */
    public static int key(int id, int data) {
        return id * 16 + (data & 15);
    }

    /**
     * What the counted blocks are worth, block kind by block kind, the most valuable first. Limits cover an id with
     * all its data values together.
     */
    public List<Contribution> contributions(Map<Integer, Long> counts) {
        // Sorted by key, so a limit is spent on the data values of an id always in the same order.
        Map<Integer, Long> sorted = new TreeMap<>(counts);
        Map<Integer, Long> spent = new HashMap<>();
        List<Contribution> out = new ArrayList<>();
        for (Map.Entry<Integer, Long> entry : sorted.entrySet()) {
            int id = entry.getKey() / 16;
            int data = entry.getKey() % 16;
            long count = entry.getValue();
            int value = value(id, data);
            if (count <= 0 || value == 0) {
                continue;
            }
            long counted = count;
            Long limit = limits.get(id);
            if (limit != null) {
                long used = spent.getOrDefault(id, 0L);
                counted = Math.max(0, Math.min(count, limit - used));
                spent.put(id, used + counted);
            }
            out.add(new Contribution(id, data, count, counted, counted * value));
        }
        out.sort(Comparator.comparingLong(Contribution::points).reversed()
            .thenComparing(Comparator.comparingLong(Contribution::count).reversed()));
        return out;
    }

    public long points(Map<Integer, Long> counts) {
        return contributions(counts).stream().mapToLong(Contribution::points).sum();
    }
}
