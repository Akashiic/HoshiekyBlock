package com.akashic.hoshiekyblock.mission;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

/**
 * {@code missoes.yml}: stages in order, each with missions that ask for items and give rewards, plus the crafts that
 * stay locked until a stage is done. Mistakes are reported in the warnings and skip the bad entry, never the file.
 * Pure apart from {@link org.bukkit.Material} lookups.
 */
public final class MissionBook {

    public record Amount(ItemKey item, int amount) {}

    public record Reward(List<Amount> items, int xp, List<String> commands) {
        public Reward {
            items = List.copyOf(items);
            commands = List.copyOf(commands);
        }
    }

    /** {@code keep}: the items are only checked, not taken. */
    public record Mission(String id, String name, String description, List<Amount> deliver, boolean keep,
        Reward reward) {
        public Mission {
            deliver = List.copyOf(deliver);
        }
    }

    /** {@code generatorLevel}: the level the island's generator goes to when the stage is done (0: unchanged). */
    public record Stage(int number, String name, String description, int generatorLevel, List<Mission> missions) {
        public Stage {
            missions = List.copyOf(missions);
        }
    }

    /** A craft that gives nothing until the island finished stage {@code stage}. */
    public record CraftLock(ItemKey item, int stage) {}

    private final List<Stage> stages;
    private final Map<String, Mission> byId = new LinkedHashMap<>();
    private final Map<String, Integer> stageIndex = new LinkedHashMap<>();
    private final List<CraftLock> locks;

    public MissionBook(List<Stage> stages, List<CraftLock> locks) {
        this.stages = List.copyOf(stages);
        this.locks = List.copyOf(locks);
        for (int i = 0; i < this.stages.size(); i++) {
            for (Mission mission : this.stages.get(i).missions()) {
                byId.put(mission.id(), mission);
                stageIndex.put(mission.id(), i);
            }
        }
    }

    public static MissionBook empty() {
        return new MissionBook(List.of(), List.of());
    }

    public static MissionBook read(ConfigurationSection root, List<String> warnings) {
        TreeMap<Integer, Stage> stages = new TreeMap<>();
        Map<String, String> seen = new LinkedHashMap<>();
        ConfigurationSection stagesSection = root.getConfigurationSection("etapas");
        if (stagesSection != null) {
            for (String key : stagesSection.getKeys(false)) {
                int number;
                try {
                    number = Integer.parseInt(key.trim());
                } catch (NumberFormatException e) {
                    warnings.add("missoes.yml: etapa '" + key + "' precisa ser um número");
                    continue;
                }
                ConfigurationSection s = stagesSection.getConfigurationSection(key);
                if (s == null) {
                    continue;
                }
                List<Mission> missions = new ArrayList<>();
                ConfigurationSection ms = s.getConfigurationSection("missoes");
                if (ms != null) {
                    for (String id : ms.getKeys(false)) {
                        String where = "missoes.yml: etapas." + key + ".missoes." + id;
                        if (seen.containsKey(id)) {
                            warnings.add(where + ": o id já é usado em " + seen.get(id) + " (cada missão tem um id só)");
                            continue;
                        }
                        Mission mission = readMission(id, ms.getConfigurationSection(id), where, warnings);
                        if (mission != null) {
                            seen.put(id, "etapas." + key);
                            missions.add(mission);
                        }
                    }
                }
                if (missions.isEmpty()) {
                    warnings.add("missoes.yml: a etapa " + key + " não tem missões e foi ignorada");
                    continue;
                }
                stages.put(number, new Stage(number, s.getString("nome", "Etapa " + number),
                    s.getString("descricao", ""), Math.max(0, s.getInt("gerador", 0)), missions));
            }
        }
        List<CraftLock> locks = new ArrayList<>();
        List<String> missingModItems = new ArrayList<>();
        ConfigurationSection lockSection = root.getConfigurationSection("travas");
        if (lockSection != null) {
            for (Map.Entry<String, Object> e : lockSection.getValues(false).entrySet()) {
                String where = "missoes.yml: travas." + e.getKey();
                if (!(e.getValue() instanceof Number n) || !stages.containsKey(n.intValue())) {
                    warnings.add(where + ": use o número de uma etapa que existe");
                    continue;
                }
                try {
                    locks.add(new CraftLock(ItemKey.parse(e.getKey(), ItemKey.ANY_DATA), n.intValue()));
                } catch (IllegalArgumentException ex) {
                    if (e.getKey().indexOf(':') > 0 && !e.getKey().substring(e.getKey().indexOf(':') + 1)
                        .chars().allMatch(c -> Character.isDigit(c) || c == '*')) {
                        missingModItems.add(e.getKey());
                    } else {
                        warnings.add(where + ": " + ex.getMessage());
                    }
                }
            }
        }
        if (!missingModItems.isEmpty()) {
            // A mod that is not installed would otherwise give one line per item.
            warnings.add("missoes.yml: travas de itens de mods que este servidor não tem (mod ausente ou nome errado), "
                + "ignoradas: " + String.join(", ", missingModItems));
        }
        return new MissionBook(new ArrayList<>(stages.values()), locks);
    }

    private static Mission readMission(String id, ConfigurationSection m, String where, List<String> warnings) {
        if (m == null) {
            warnings.add(where + ": precisa de nome, entregar e recompensa");
            return null;
        }
        List<Amount> deliver = amounts(m.getConfigurationSection("entregar"), ItemKey.ANY_DATA, where + ".entregar",
            warnings);
        if (deliver.isEmpty()) {
            warnings.add(where + ": sem nada em 'entregar'; missão ignorada");
            return null;
        }
        Reward reward = readReward(m.getConfigurationSection("recompensa"), where, warnings);
        return new Mission(id, m.getString("nome", id), m.getString("descricao", ""), deliver,
            m.getBoolean("so-mostrar", false), reward);
    }

    /** {@code recompensa}: items, xp and console commands (shared with {@code desafios.yml}). */
    static Reward readReward(ConfigurationSection r, String where, List<String> warnings) {
        Reward reward = new Reward(
            r == null ? List.of() : amounts(r.getConfigurationSection("itens"), 0, where + ".recompensa.itens",
                warnings),
            r == null ? 0 : Math.max(0, r.getInt("xp", 0)),
            r == null ? List.of() : r.getStringList("comandos"));
        for (Amount a : reward.items()) {
            if (a.item().data() == ItemKey.ANY_DATA) {
                warnings.add(where + ".recompensa.itens: ':*' não vale em recompensa; usando o data 0");
            }
        }
        return reward;
    }

    static List<Amount> amounts(ConfigurationSection section, int defaultData, String where,
        List<String> warnings) {
        List<Amount> out = new ArrayList<>();
        if (section == null) {
            return out;
        }
        for (Map.Entry<String, Object> e : section.getValues(false).entrySet()) {
            if (!(e.getValue() instanceof Number n) || n.intValue() < 1) {
                warnings.add(where + "." + e.getKey() + ": a quantidade precisa ser 1 ou mais");
                continue;
            }
            try {
                out.add(new Amount(ItemKey.parse(e.getKey(), defaultData), n.intValue()));
            } catch (IllegalArgumentException ex) {
                warnings.add(where + "." + e.getKey() + ": " + ex.getMessage());
            }
        }
        return out;
    }

    public List<Stage> stages() {
        return stages;
    }

    public Mission mission(String id) {
        return byId.get(id);
    }

    /** The 0-based index of the stage the mission belongs to, or -1. */
    public int stageIndexOf(String missionId) {
        return stageIndex.getOrDefault(missionId, -1);
    }

    public boolean stageDone(int index, Collection<String> done) {
        for (Mission mission : stages.get(index).missions()) {
            if (!done.contains(mission.id())) {
                return false;
            }
        }
        return true;
    }

    /** The 0-based index of the first stage not done; {@code stages().size()} when all are done. */
    public int currentIndex(Collection<String> done) {
        for (int i = 0; i < stages.size(); i++) {
            if (!stageDone(i, done)) {
                return i;
            }
        }
        return stages.size();
    }

    /** The lock on a crafted item that is still closed for an island with these missions done, or null. */
    public CraftLock closedLock(ItemStack result, Collection<String> done) {
        int current = currentIndex(done);
        for (CraftLock lock : locks) {
            if (lock.item().matches(result)) {
                int index = indexOfStage(lock.stage());
                if (index >= current) {
                    return lock;
                }
            }
        }
        return null;
    }

    /** The crafts that open when the stage with this number is done. */
    public List<CraftLock> locksOf(int stageNumber) {
        List<CraftLock> out = new ArrayList<>();
        for (CraftLock lock : locks) {
            if (lock.stage() == stageNumber) {
                out.add(lock);
            }
        }
        return out;
    }

    public boolean hasLocks() {
        return !locks.isEmpty();
    }

    public Stage stageNumbered(int number) {
        for (Stage stage : stages) {
            if (stage.number() == number) {
                return stage;
            }
        }
        return null;
    }

    /** Whether the stage with this number is done; a number with no stage (or 0) counts as done. */
    public boolean stageNumberDone(int number, Collection<String> done) {
        int index = indexOfStage(number);
        return index < 0 || stageDone(index, done);
    }

    private int indexOfStage(int number) {
        for (int i = 0; i < stages.size(); i++) {
            if (stages.get(i).number() == number) {
                return i;
            }
        }
        return -1;
    }
}
