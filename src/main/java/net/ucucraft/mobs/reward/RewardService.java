package net.ucucraft.mobs.reward;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.random.RandomGenerator;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Weighted reward tables driven entirely by config. Each entry rolls independently: on a hit it
 * drops its items at the death location and runs its commands. An item is a vanilla material, an
 * {@code item} from UCUCraft Items or an enchanted {@code book}.
 */
public final class RewardService {

    private record Entry(double chance, boolean asPlayer, List<String> commands, List<Map<?, ?>> items) {
    }

    private final RandomGenerator random;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final Map<String, List<Entry>> tables = new java.util.HashMap<>();

    /** Makes a UCUCraft Items item by id, or null. */
    private final java.util.function.Function<String, ItemStack> items;

    public RewardService(RandomGenerator random, java.util.function.Function<String, ItemStack> items) {
        this.random = random;
        this.items = items;
    }

    public void reload(ConfigurationSection section) {
        tables.clear();
        if (section == null) {
            return;
        }
        for (String tableId : section.getKeys(false)) {
            ConfigurationSection table = section.getConfigurationSection(tableId);
            if (table != null) {
                tables.put(tableId.toLowerCase(Locale.ROOT), parseTable(table));
            }
        }
        // A config from before the pirates or the invasions has no hoards. Use the bundled ones instead of an empty coffer.
        ConfigurationSection bundled = section.getDefaultSection();
        if (bundled == null) return;
        for (String hoard : bundled.getKeys(false)) {
            if (!hoard.startsWith("pirate-") && !hoard.startsWith("invasion")) continue;
            ConfigurationSection table = bundled.getConfigurationSection(hoard);
            if (table != null && !tables.containsKey(hoard)) {
                tables.put(hoard, parseTable(table));
            }
        }
    }

    public void give(String tableId, Location location, Player killer, double difficulty) {
        List<Entry> entries = tables.get(tableId == null ? "" : tableId.toLowerCase(Locale.ROOT));
        if (entries == null || location.getWorld() == null) {
            return;
        }
        for (Entry entry : entries) {
            if (random.nextDouble() >= entry.chance() * (1.0 + Math.clamp(difficulty, 0, 100) / 100.0)) {
                continue;
            }
            for (ItemStack item : parseItems(entry.items())) {
                location.getWorld().dropItemNaturally(location, item);
            }
            runCommands(entry, location, killer);
        }
    }

    /** A hoard belongs to the ship. Only a victory can pay commands, after the items are safe. */
    public List<ItemStack> roll(String tableId, Player victor, double difficulty, List<Runnable> payouts) {
        List<ItemStack> found = new ArrayList<>();
        for (Entry entry : tables.getOrDefault(tableId, List.of())) {
            if (random.nextDouble() >= entry.chance() * (1.0 + Math.clamp(difficulty, 0, 100) / 100.0)) continue;
            found.addAll(parseItems(entry.items()));
            if (victor != null && !entry.commands().isEmpty()) payouts.add(() -> runCommands(entry, victor.getLocation(), victor));
        }
        return found;
    }

    private void runCommands(Entry entry, Location location, Player killer) {
        if (entry.commands().isEmpty()) {
            return;
        }
        if (entry.asPlayer() && killer == null) {
            return;
        }
        for (String raw : entry.commands()) {
            String command = fill(raw, location, killer);
            if (entry.asPlayer()) {
                Bukkit.dispatchCommand(killer, command);
            } else {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            }
        }
    }

    private String fill(String command, Location location, Player killer) {
        return command
                .replace("<player>", killer != null ? killer.getName() : "")
                .replace("<world>", location.getWorld().getName())
                .replace("<x>", Integer.toString(location.getBlockX()))
                .replace("<y>", Integer.toString(location.getBlockY()))
                .replace("<z>", Integer.toString(location.getBlockZ()));
    }

    private List<Entry> parseTable(ConfigurationSection table) {
        List<Entry> entries = new ArrayList<>();
        for (String entryId : table.getKeys(false)) {
            ConfigurationSection entry = table.getConfigurationSection(entryId);
            if (entry == null) {
                continue;
            }
            boolean asPlayer = "player".equalsIgnoreCase(entry.getString("as", "console"));
            entries.add(new Entry(
                    entry.getDouble("chance", 1.0),
                    asPlayer,
                    entry.getStringList("commands"),
                    entry.getMapList("items")));
        }
        return entries;
    }

    private List<ItemStack> parseItems(List<Map<?, ?>> raw) {
        List<ItemStack> made = new ArrayList<>();
        for (Map<?, ?> map : raw) {
            ItemStack item = parseItem(map);
            if (item != null) {
                made.add(item);
            }
        }
        return made;
    }

    private ItemStack parseItem(Map<?, ?> map) {
        int amount = map.get("amount") instanceof Number number ? number.intValue() : 1;
        if (map.get("item") != null) {
            ItemStack custom = items.apply(map.get("item").toString());
            return custom == null ? null : custom.asQuantity(Math.clamp(amount, 1, custom.getMaxStackSize()));
        }
        if (map.get("book") != null) return net.ucucraft.mobs.drops.Scrolls.book(map.get("book").toString());
        Object materialName = map.get("material");
        Material material = materialName != null ? Material.matchMaterial(materialName.toString()) : null;
        if (material == null) {
            return null;
        }
        ItemStack item = new ItemStack(material, Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (map.get("name") != null) {
                meta.displayName(miniMessage.deserialize(map.get("name").toString()));
            }
            if (map.get("lore") instanceof List<?> lore) {
                List<net.kyori.adventure.text.Component> lines = new ArrayList<>();
                for (Object line : lore) {
                    lines.add(miniMessage.deserialize(line.toString()));
                }
                meta.lore(lines);
            }
            if (Boolean.TRUE.equals(map.get("glow"))) {
                meta.setEnchantmentGlintOverride(true);
            }
            applyPdc(meta, map.get("pdc-key"), map.get("pdc-value"));
            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * Writes a string tag onto the item so other plugins recognise it — e.g.
     * {@code ucucraftskills:scroll_class = warrior} makes a plain paper a real skills class scroll.
     */
    private void applyPdc(ItemMeta meta, Object key, Object value) {
        if (key == null || value == null) {
            return;
        }
        NamespacedKey namespaced = NamespacedKey.fromString(key.toString());
        if (namespaced != null) {
            meta.getPersistentDataContainer().set(namespaced, PersistentDataType.STRING, value.toString());
        }
    }
}
