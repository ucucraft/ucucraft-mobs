package net.ucucraft.mobs.drops;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.ucucraft.mobs.hook.CountriesHook;
import net.ucucraft.mobs.lang.LangManager;
import net.ucucraft.mobs.lang.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;
import java.util.function.Function;
import java.util.random.RandomGenerator;

/**
 * Turns kills into drops from drops.yml. Keeps the damage players dealt on each mob, the kills each
 * player made per area over the last hour, and each player's daily caps. Builds the items.
 */
public final class DropService implements Listener {
    public static final String NS = "ucucraft";
    private final JavaPlugin plugin;
    private final RandomGenerator random;
    private final CountriesHook countries;
    private final LangManager lang;
    private final Function<String, ItemStack> items;
    private final NamespacedKey dealt, total, day, counts;
    final NamespacedKey artifact, tier, perk;
    private final Map<UUID, ArrayDeque<long[]>> recent = new HashMap<>();
    private DropTables tables;

    public DropService(JavaPlugin plugin, RandomGenerator random, CountriesHook countries, LangManager lang,
                       Function<String, ItemStack> items) {
        this.plugin = plugin;
        this.random = random;
        this.countries = countries;
        this.lang = lang;
        this.items = items;
        dealt = new NamespacedKey(plugin, "player_damage");
        total = new NamespacedKey(plugin, "total_damage");
        day = new NamespacedKey(plugin, "drop_day");
        counts = new NamespacedKey(plugin, "drop_counts");
        artifact = new NamespacedKey(plugin, "artifact");
        tier = new NamespacedKey(plugin, "artifact_tier");
        perk = new NamespacedKey(plugin, "artifact_perk");
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "drops.yml");
        if (!file.exists()) plugin.saveResource("drops.yml", false);
        var yaml = YamlConfiguration.loadConfiguration(file);
        var shipped = plugin.getResource("drops.yml");
        if (shipped != null) yaml.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(shipped, StandardCharsets.UTF_8)));
        try {
            tables = new DropTables(yaml);
        } catch (RuntimeException invalid) {
            plugin.getLogger().warning("Invalid drops.yml, mob drops are off until it is fixed: " + invalid);
            tables = null;
        }
    }

    public DropTables tables() { return tables; }

    public boolean enabled() { return tables != null && tables.enabled(); }

    // ------------------------------------------------------------------ damage share

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof LivingEntity mob) || mob instanceof Player) return;
        double amount = Math.min(event.getFinalDamage(), mob.getHealth());
        if (amount <= 0) return;
        var data = mob.getPersistentDataContainer();
        data.set(total, PersistentDataType.DOUBLE, data.getOrDefault(total, PersistentDataType.DOUBLE, 0.) + amount);
        if (event instanceof EntityDamageByEntityEvent hit && byPlayer(hit))
            data.set(dealt, PersistentDataType.DOUBLE, data.getOrDefault(dealt, PersistentDataType.DOUBLE, 0.) + amount);
    }

    private static boolean byPlayer(EntityDamageByEntityEvent hit) {
        if (hit.getDamager() instanceof Player) return true;
        return hit.getDamager() instanceof Projectile shot && shot.getShooter() instanceof Player;
    }

    /** Whether players dealt enough of this mob's damage for the bonus layers. */
    public boolean earned(LivingEntity mob) {
        var data = mob.getPersistentDataContainer();
        double all = data.getOrDefault(total, PersistentDataType.DOUBLE, 0.);
        if (all <= 0) return false;
        return data.getOrDefault(dealt, PersistentDataType.DOUBLE, 0.) / all >= tables.damageShare();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        recent.remove(event.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------ kills

    /**
     * Rolls the drops for a player kill and adds them to {@code drops}.
     *
     * @return the drops added, for tests and logging
     */
    public List<Loot> kill(Player killer, LivingEntity mob, String slug, String pool, Tier tier, String trait, boolean sea,
                           String place, double placeScale, List<String> extraPlaces, String region, double difficulty,
                           String mobName, String regionName, List<ItemStack> drops) {
        if (!enabled()) return List.of();
        boolean bonus = earned(mob);
        double fatigue = bonus ? tables.fatigue(note(killer, mob)) : 0;
        var caps = caps(killer.getPersistentDataContainer());
        int era = Math.max(0, countries.eraIndex(killer.getUniqueId()));
        var kill = new Kill(slug, pool, tier, trait, sea, place, placeScale, extraPlaces, region, difficulty, era, fatigue, bonus,
                new Kill.Caps(tables.daily().gear() - caps[0], tables.daily().artifacts() - caps[1], tables.daily().oldRelics() - caps[2]));
        var rolled = new ArrayList<>(tables.roll(kill, random));
        if (bonus) rolled.addAll(tables.cosmetics(slug, tier, difficulty, this::known, random));
        for (Loot loot : rolled) {
            var stack = build(loot, mobName, regionName);
            if (stack == null) continue;
            drops.add(stack);
            switch (loot.kind()) {
                case GEAR -> caps[0]++;
                case ARTIFACT -> caps[1]++;
                case OLD_RELIC -> caps[2]++;
                default -> {}
            }
        }
        store(killer.getPersistentDataContainer(), caps);
        return rolled;
    }

    /** Cosmetics of a mob without a tier (an everyday outfit): 1% a piece by default. */
    public List<Loot> cosmetics(LivingEntity mob, String slug, double difficulty, List<ItemStack> drops) {
        if (!enabled() || !earned(mob)) return List.of();
        var rolled = tables.cosmetics(slug, null, difficulty, this::known, random);
        for (Loot loot : rolled) {
            var stack = plain(loot.id(), 1);
            if (stack != null) drops.add(stack);
        }
        return rolled;
    }

    /** Whether Items has this id: cosmetics exist only for the pieces a mob really wears. */
    public boolean known(String id) {
        return items.apply(id) != null;
    }

    /** Counts the kill in its area and returns how many the killer made there in the window. */
    private int note(Player killer, LivingEntity mob) {
        long now = System.currentTimeMillis(), window = tables.windowMinutes() * 60_000L;
        long area = ((long) Math.floorDiv(mob.getLocation().getBlockX(), tables.column()) << 32)
                ^ (Math.floorDiv(mob.getLocation().getBlockZ(), tables.column()) & 0xffffffffL);
        var list = recent.computeIfAbsent(killer.getUniqueId(), k -> new ArrayDeque<>());
        while (!list.isEmpty() && now - list.peekFirst()[0] > window) list.pollFirst();
        list.addLast(new long[]{now, area});
        int here = 0;
        for (long[] kill : list) if (kill[1] == area) here++;
        return here;
    }

    private int[] caps(PersistentDataContainer data) {
        String today = LocalDate.now(ZoneOffset.UTC).toString();
        int[] stored = data.get(counts, PersistentDataType.INTEGER_ARRAY);
        if (!today.equals(data.get(day, PersistentDataType.STRING)) || stored == null || stored.length != 3) return new int[3];
        return stored.clone();
    }

    private void store(PersistentDataContainer data, int[] caps) {
        data.set(day, PersistentDataType.STRING, LocalDate.now(ZoneOffset.UTC).toString());
        data.set(counts, PersistentDataType.INTEGER_ARRAY, caps);
    }

    // ------------------------------------------------------------------ items

    private ItemStack build(Loot loot, String mobName, String regionName) {
        return switch (loot.kind()) {
            case ITEM, OLD_RELIC, RELIC -> plain(loot.id(), loot.amount());
            case SCROLL -> Scrolls.scroll(loot.id());
            case TEMPLATE -> Scrolls.template(loot.id());
            case GEAR -> gear(loot);
            case ARTIFACT -> artifact(loot, mobName, regionName);
        };
    }

    /** An example of a drop for the bestiary, or null when nothing on this server has that id. */
    public ItemStack sample(Loot loot, String mobName, String regionName) { return build(loot, mobName, regionName); }

    private ItemStack plain(String id, int amount) {
        if (!id.equals(id.toUpperCase(Locale.ROOT))) {
            var stack = items.apply(id);
            if (stack != null) stack.setAmount(Math.max(1, Math.min(amount, stack.getMaxStackSize())));
            return stack;
        }
        Material material = Material.matchMaterial(id);
        if (material == null || !material.isItem()) {
            plugin.getLogger().warning("drops.yml names an unknown item: " + id);
            return null;
        }
        return new ItemStack(material, Math.max(1, Math.min(amount, material.getMaxStackSize())));
    }

    private ItemStack gear(Loot loot) {
        Material material = Material.matchMaterial(loot.base() + "_" + loot.piece());
        if (material == null) return null;
        var stack = new ItemStack(material);
        stack.editMeta(meta -> {
            if (meta instanceof Damageable worn && material.getMaxDurability() > 0)
                worn.setDamage((int) Math.round(material.getMaxDurability() * (1 - loot.durability())));
            meta.lore(List.of(plain(lang.render(Msg.DROP_SALVAGED))));
        });
        return stack;
    }

    private static final Map<String, int[]> TIERED = Map.of(   // bow and shield durability by tier
            "bow", new int[]{384, 450, 550, 700}, "shield", new int[]{336, 400, 480, 600});

    private ItemStack artifact(Loot loot, String mobName, String regionName) {
        String base = loot.base();
        Material material = switch (base) {
            case "bow" -> Material.BOW;
            case "shield" -> Material.SHIELD;
            default -> Material.matchMaterial(loot.tier() + "_" + base);
        };
        if (material == null) material = Material.matchMaterial("IRON_" + base);
        if (material == null) return null;
        var stack = new ItemStack(material);
        int step = DropTables.TIERS.indexOf(loot.tier());
        String pool = base.equals("bow") ? title(loot.piece()) : null;
        stack.editMeta(meta -> {
            meta.setItemModel(new NamespacedKey(NS, loot.id()));
            var name = pool != null
                    ? lang.render(Msg.DROP_BOW_NAME, Placeholder.unparsed("pool", pool))
                    : lang.render(Msg.DROP_ARTIFACT_NAME, Placeholder.unparsed("mob", mobName), Placeholder.unparsed("piece", loot.piece()));
            meta.itemName(loot.storied() ? name.color(net.kyori.adventure.text.format.NamedTextColor.GOLD) : name);
            var lore = new ArrayList<Component>();
            lore.add(plain(lang.render(Msg.DROP_ORIGIN, Placeholder.unparsed("mob", mobName), Placeholder.unparsed("place", regionName))));
            if (loot.storied()) lore.add(plain(lang.render(Msg.DROP_STORIED,
                    Placeholder.component("perk", lang.render(Perks.message(base))))));
            meta.lore(lore);
            if (meta instanceof Damageable worn) {
                int[] tiered = TIERED.get(base);
                if (tiered != null && step >= 0) worn.setMaxDamage(tiered[step]);
                int max = worn.hasMaxDamage() ? worn.getMaxDamage() : stack.getType().getMaxDurability();
                if (max > 0) worn.setDamage((int) Math.round(max * (1 - loot.durability())));
            }
            var data = meta.getPersistentDataContainer();
            data.set(artifact, PersistentDataType.STRING, loot.id());
            data.set(tier, PersistentDataType.STRING, loot.tier());
            if (loot.storied()) data.set(perk, PersistentDataType.STRING, base);
        });
        return stack;
    }

    private static Component plain(Component line) {
        return line.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** "blood_moon" -> "Blood Moon". */
    public static String title(String key) {
        if (key == null || key.isEmpty()) return "";
        var out = new StringBuilder();
        for (String word : key.split("_")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    static boolean itemsInstalled() {
        return Bukkit.getPluginManager().isPluginEnabled("UcucraftItems");
    }
}
