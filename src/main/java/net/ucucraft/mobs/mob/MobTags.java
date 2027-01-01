package net.ucucraft.mobs.mob;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/** Persistent markers this plugin writes onto the mobs it scales or spawns. */
public final class MobTags {

    private final NamespacedKey difficulty;
    private final NamespacedKey origin;
    private final NamespacedKey rewardTable;
    private final NamespacedKey hostile;

    public MobTags(Plugin plugin) {
        this.difficulty = new NamespacedKey(plugin, "difficulty");
        this.origin = new NamespacedKey(plugin, "origin");
        this.rewardTable = new NamespacedKey(plugin, "reward_table");
        this.hostile = new NamespacedKey(plugin, "hostile");
    }

    public void setDifficulty(Entity entity, double value) {
        entity.getPersistentDataContainer().set(difficulty, PersistentDataType.DOUBLE, value);
    }

    /** Local difficulty stored on the mob at spawn, or {@code -1} when unscaled. */
    public double difficulty(Entity entity) {
        Double value = entity.getPersistentDataContainer().get(difficulty, PersistentDataType.DOUBLE);
        return value != null ? value : -1.0;
    }

    public void setOrigin(Entity entity, Origin value) {
        entity.getPersistentDataContainer().set(origin, PersistentDataType.STRING, value.name());
    }

    public Origin origin(Entity entity) {
        String value = entity.getPersistentDataContainer().get(origin, PersistentDataType.STRING);
        if (value == null) {
            return Origin.NATURAL;
        }
        try {
            return Origin.valueOf(value);
        } catch (IllegalArgumentException e) {
            return Origin.NATURAL;
        }
    }

    /** For mobs that attack people on a harmless animal's body. UcucraftSkills reads this and the origin for class XP. */
    public void setHostile(Entity entity) {
        entity.getPersistentDataContainer().set(hostile, PersistentDataType.BYTE, (byte) 1);
    }

    public void setRewardTable(Entity entity, String table) {
        entity.getPersistentDataContainer().set(rewardTable, PersistentDataType.STRING, table);
    }

    public String rewardTable(Entity entity) {
        return entity.getPersistentDataContainer().get(rewardTable, PersistentDataType.STRING);
    }

    /** How a scaled mob came to exist, so cascading extra-spawns stay bounded. */
    public enum Origin {
        NATURAL,
        VARIANT,
        TEST,
        EXTRA,
        SWARM
    }
}
