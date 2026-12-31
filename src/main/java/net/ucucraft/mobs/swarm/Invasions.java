package net.ucucraft.mobs.swarm;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import net.ucucraft.mobs.difficulty.DifficultyService;
import net.ucucraft.mobs.hook.CountriesHook;
import net.ucucraft.mobs.hook.CountriesHook.Land;
import net.ucucraft.mobs.lang.LangManager;
import net.ucucraft.mobs.lang.Msg;
import net.ucucraft.mobs.mob.MobTags;
import net.ucucraft.mobs.reward.RewardService;
import net.ucucraft.mobs.variant.Warbands;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

/**
 * Invasions: once in a great while an army with one theme (frost, black sails, insects...) marches on a
 * country while its people are home. A minute of warning, then waves on a boss bar, the last one with a
 * warlord. Beating it pays everyone who defended. Losing costs nothing but the reward, and the army
 * breaks no blocks. A country can also call one with a war banner, the item that otherwise rallies it.
 */
public final class Invasions implements Listener {

    private static final NamespacedKey ITEM = new NamespacedKey("ucucraftitems", "item_id");
    private static final String BANNER = "war_banner";

    private static final class War {
        final Land land;
        final World world;
        final String theme;
        final int waves;
        final BossBar bar;
        final Map<UUID, LivingEntity> mobs = new HashMap<>();
        /** Seconds each defender stood on the land, and those who killed something. */
        final Map<UUID, Integer> present = new HashMap<>();
        final Set<UUID> fighters = new HashSet<>();
        int wave, size, clock, deserted;
        String warlord;

        War(Land land, World world, String theme, int waves, BossBar bar, int warning) {
            this.land = land;
            this.world = world;
            this.theme = theme;
            this.waves = waves;
            this.bar = bar;
            this.clock = warning;
        }
    }

    private final JavaPlugin plugin;
    private final CountriesHook countries;
    private final Warbands bands;
    private final RewardService rewards;
    private final DifficultyService difficulty;
    private final MobTags tags;
    private final LangManager lang;
    private final RandomGenerator random;
    private final Map<UUID, War> wars = new HashMap<>();
    /** When each country was last invaded, in epoch milliseconds. */
    private final Map<UUID, Long> last = new HashMap<>();
    private ConfigurationSection config;
    private ConfigurationSection swarm;
    private BukkitTask task;
    private int seconds;

    public Invasions(JavaPlugin plugin, CountriesHook countries, Warbands bands, RewardService rewards,
                     DifficultyService difficulty, MobTags tags, LangManager lang, RandomGenerator random) {
        this.plugin = plugin;
        this.countries = countries;
        this.bands = bands;
        this.rewards = rewards;
        this.difficulty = difficulty;
        this.tags = tags;
        this.lang = lang;
        this.random = random;
        var saved = YamlConfiguration.loadConfiguration(file());
        for (String id : saved.getKeys(false)) {
            try {
                last.put(UUID.fromString(id), saved.getLong(id));
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("invasions.yml has a bad country id: " + id);
            }
        }
    }

    public void reload(ConfigurationSection section, ConfigurationSection swarm) {
        config = section;
        this.swarm = swarm;
        if (task == null) task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20, 20);
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
        List.copyOf(wars.values()).forEach(this::disband);
    }

    public List<String> themes() {
        var section = config.getConfigurationSection("themes");
        return section == null ? List.of() : List.copyOf(section.getKeys(false));
    }

    private File file() { return new File(plugin.getDataFolder(), "invasions.yml"); }

    private void save() {
        var out = new YamlConfiguration();
        last.forEach((id, at) -> out.set(id.toString(), at));
        try {
            out.save(file());
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save invasions.yml: " + e.getMessage());
        }
    }

    private void tick() {
        List.copyOf(wars.values()).forEach(this::advance);
        int every = Math.max(1, config.getInt("check-minutes", 10)) * 60;
        if (++seconds < every) return;
        seconds = 0;
        if (config.getBoolean("enabled", true)) roll();
    }

    private void roll() {
        var home = new HashMap<UUID, List<Player>>();
        var lands = new HashMap<UUID, Land>();
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            Land land = fighting(p) ? countries.land(p.getLocation()) : null;
            if (land == null || !land.members().contains(p.getUniqueId())) continue;
            home.computeIfAbsent(land.id(), k -> new ArrayList<>()).add(p);
            lands.put(land.id(), land);
        }
        long now = System.currentTimeMillis();
        for (var e : home.entrySet()) {
            Land land = lands.get(e.getKey());
            if (e.getValue().size() < config.getInt("min-defenders", 2) || land.era() < config.getInt("min-era", 3)
                    || now - last.getOrDefault(land.id(), 0L) < config.getLong("rest-hours", 72) * 3_600_000L
                    || random.nextDouble() >= config.getDouble("chance", .008)) continue;
            start(land, e.getValue().getFirst(), null);
        }
    }

    /** Starts an invasion of the land this player stands on. False where nothing can come. */
    public boolean force(Player player, String theme) {
        Land land = countries.land(player.getLocation());
        return land != null && start(land, player, theme);
    }

    private boolean start(Land land, Player at, String wanted) {
        World world = at.getWorld();
        if (wars.containsKey(land.id()) || wars.size() >= config.getInt("max-at-once", 1)
                || world.getDifficulty() == Difficulty.PEACEFUL) return false;
        String theme = wanted != null ? wanted : theme(at.getLocation());
        if (theme == null || bands.army(section(theme), at.getLocation()).isEmpty()) return false;
        BossBar.Color colour;
        try {
            colour = BossBar.Color.valueOf(section(theme).getString("colour", "RED").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            colour = BossBar.Color.RED;
        }
        int warning = Math.max(5, config.getInt("warning-seconds", 60));
        War war = new War(land, world, theme, Math.max(1, config.getInt("waves", 5)),
                BossBar.bossBar(Component.empty(), 1, colour, BossBar.Overlay.NOTCHED_10), warning);
        wars.put(land.id(), war);
        last.put(land.id(), System.currentTimeMillis());
        save();
        for (UUID id : land.members()) {
            Player p = plugin.getServer().getPlayer(id);
            if (p == null) continue;
            lang.send(p, Msg.INVASION_WARNING, army(war), Placeholder.unparsed("seconds", String.valueOf(warning)));
            p.showTitle(Title.title(lang.render(Msg.INVASION_TITLE), lang.render(Msg.INVASION_SUBTITLE, army(war))));
            p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, SoundCategory.HOSTILE, 64, 1);
        }
        plugin.getLogger().info("Invasion (" + theme + ") of " + land.name() + " begins.");
        return true;
    }

    /** A theme that has enough kinds of mobs able to come here now, by weight. */
    private String theme(Location at) {
        var open = new ArrayList<String>();
        for (String id : themes()) {
            if (bands.army(section(id), at).size() < 3) continue;
            for (int i = 0; i < section(id).getInt("weight", 1); i++) open.add(id);
        }
        return open.isEmpty() ? null : open.get(random.nextInt(open.size()));
    }

    private ConfigurationSection section(String theme) {
        var section = config.getConfigurationSection("themes." + theme);
        return section == null ? config.createSection("themes." + theme) : section;
    }

    private TagResolver army(War war) {
        return Placeholder.component("army", lang.text("event.invasion.army." + war.theme));
    }

    private void advance(War war) {
        var here = war.world.getPlayers().stream().filter(p -> {
            Land land = fighting(p) ? countries.land(p.getLocation()) : null;
            return land != null && land.id().equals(war.land.id());
        }).toList();
        for (Player p : war.world.getPlayers()) {
            if (here.contains(p)) p.showBossBar(war.bar);
            else p.hideBossBar(war.bar);
        }
        for (Player p : here) war.present.merge(p.getUniqueId(), 1, Integer::sum);
        war.mobs.values().removeIf(mob -> !mob.isValid());
        war.clock--;
        if (war.wave == 0) {
            war.bar.name(lang.render(Msg.INVASION_BAR_WARNING, army(war), Placeholder.unparsed("seconds", String.valueOf(Math.max(0, war.clock)))));
            if (war.clock <= 0) next(war, here);
            return;
        }
        war.deserted = here.isEmpty() ? war.deserted + 1 : 0;
        if (war.deserted > config.getInt("deserted-seconds", 120)) {
            lose(war);
            return;
        }
        boolean cleared = war.mobs.isEmpty();
        if (war.wave >= war.waves) {
            if (cleared && war.size > 0) win(war);
            else if (war.clock <= 0) lose(war);
            else show(war, here);
            return;
        }
        if (cleared || war.clock <= 0) next(war, here);
        else show(war, here);
    }

    private void show(War war, List<Player> here) {
        war.bar.progress(Math.clamp(war.mobs.size() / (float) Math.max(1, war.size), 0, 1));
        war.bar.name(war.warlord != null
                ? lang.render(Msg.INVASION_BAR_WARLORD, army(war), Placeholder.unparsed("left", String.valueOf(war.mobs.size())))
                : lang.render(Msg.INVASION_BAR, army(war), Placeholder.unparsed("wave", String.valueOf(war.wave)),
                        Placeholder.unparsed("waves", String.valueOf(war.waves)), Placeholder.unparsed("left", String.valueOf(war.mobs.size()))));
        boolean few = war.mobs.size() <= 3;
        for (LivingEntity entity : war.mobs.values()) {
            if (few) entity.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, false, false));
            if (entity instanceof Mob mob && mob.getTarget() == null && war.clock % 5 == 0) {
                here.stream().min(java.util.Comparator.comparingDouble(p -> p.getLocation().distanceSquared(mob.getLocation())))
                        .ifPresent(mob::setTarget);
            }
        }
    }

    private void next(War war, List<Player> here) {
        // With nobody home the army waits at the border until the deserted clock runs out.
        if (here.isEmpty()) {
            war.wave = Math.max(1, war.wave);
            war.clock = 1;
            return;
        }
        war.clock = Math.max(20, config.getInt("wave-seconds", 150));
        Player lead = here.get(random.nextInt(here.size()));
        var company = here.stream().filter(p -> p.getLocation().distanceSquared(lead.getLocation()) < 64 * 64).toList();
        double local = difficulty.localDifficulty(lead.getLocation());
        boolean finale = war.wave + 1 >= war.waves;
        double points = Warbands.size(swarm, here.size(), local, war.world.getDifficulty()) * config.getDouble("strength", 1.5)
                * (1 + war.wave * config.getDouble("growth", .2));
        int room = Math.max(1, config.getInt("max-alive", 40) - war.mobs.size());
        int before = war.mobs.size();
        bands.invade(company, bands.army(section(war.theme), lead.getLocation()), Math.min(points, room), local, swarm,
                finale ? config.getDouble("warlord-health", 5) : 0, (mob, warlord) -> {
                    mob.setPersistent(false);
                    mob.setRemoveWhenFarAway(false);
                    tags.setRewardTable(mob, "swarm");
                    war.mobs.put(mob.getUniqueId(), mob);
                    if (warlord) war.warlord = mob.getUniqueId().toString();
                });
        if (war.mobs.size() == before) {
            // Nowhere to stand on that side. Try again shortly, from another one.
            war.wave = Math.max(1, war.wave);
            war.clock = 5;
            if (++war.deserted > config.getInt("deserted-seconds", 120) / 5) lose(war);
            return;
        }
        war.wave++;
        war.size = war.mobs.size();
        for (Player p : here) {
            p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, SoundCategory.HOSTILE, 32, finale ? .7f : 1.1f);
            if (finale) lang.send(p, Msg.INVASION_WARLORD, army(war));
        }
        show(war, here);
    }

    private void win(War war) {
        int needed = config.getInt("reward-presence-seconds", 90);
        for (var e : war.present.entrySet()) {
            Player p = plugin.getServer().getPlayer(e.getKey());
            if (p == null || e.getValue() < needed && !war.fighters.contains(e.getKey())) continue;
            var payouts = new ArrayList<Runnable>();
            double score = difficulty.playerScore(p);
            var items = rewards.roll("invasion", p, score, payouts);
            items.addAll(rewards.roll("invasion-" + war.theme, p, score, payouts));
            for (ItemStack item : items) {
                p.getInventory().addItem(item).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
            }
            payouts.forEach(Runnable::run);
            lang.send(p, Msg.INVASION_WON, army(war));
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1, 1);
        }
        plugin.getLogger().info("Invasion (" + war.theme + ") of " + war.land.name() + " beaten.");
        disband(war);
    }

    private void lose(War war) {
        for (UUID id : war.land.members()) {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null) lang.send(p, Msg.INVASION_LOST, army(war));
        }
        plugin.getLogger().info("Invasion (" + war.theme + ") of " + war.land.name() + " withdrew undefeated.");
        disband(war);
    }

    private void disband(War war) {
        wars.remove(war.land.id());
        war.mobs.values().forEach(LivingEntity::remove);
        war.mobs.clear();
        for (Player p : plugin.getServer().getOnlinePlayers()) p.hideBossBar(war.bar);
    }

    private static boolean fighting(Player player) {
        return !player.isDead() && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE);
    }

    private boolean invader(UUID id) {
        for (War war : wars.values()) if (war.mobs.containsKey(id)) return true;
        return false;
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        for (War war : wars.values()) {
            if (war.mobs.containsKey(event.getEntity().getUniqueId()) && killer != null) war.fighters.add(killer.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        if (invader(event.getEntity().getUniqueId())) event.blockList().clear();
    }

    @EventHandler(ignoreCancelled = true)
    public void onGrief(EntityChangeBlockEvent event) {
        if (invader(event.getEntity().getUniqueId())) event.setCancelled(true);
    }

    /** The war banner: a click rallies the country's people nearby, a sneaking click on home land calls an army. */
    @EventHandler
    public void onBanner(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        if (event.getHand() != EquipmentSlot.HAND || !event.getAction().isRightClick() || item == null || item.getType() == Material.AIR
                || event.useItemInHand() == Event.Result.DENY
                || !BANNER.equals(item.getPersistentDataContainer().get(ITEM, PersistentDataType.STRING))) return;
        Player player = event.getPlayer();
        event.setCancelled(true);
        if (player.hasCooldown(item)) return;
        if (player.isSneaking()) call(player, item);
        else rally(player, item);
    }

    private void rally(Player player, ItemStack banner) {
        int ticks = config.getInt("banner.rally-seconds", 20) * 20;
        double range = config.getDouble("banner.range", 24);
        for (Player p : player.getLocation().getNearbyPlayers(range)) {
            if (p != player && !countries.sameCountry(player.getUniqueId(), p.getUniqueId())) continue;
            p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, ticks, 0));
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, ticks, 0));
            p.sendActionBar(lang.render(Msg.INVASION_RALLY, Placeholder.unparsed("player", player.getName())));
        }
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_GOAT_HORN_SOUND_2, SoundCategory.PLAYERS, 3, 1);
        player.setCooldown(banner, config.getInt("banner.cooldown-seconds", 180) * 20);
    }

    private void call(Player player, ItemStack banner) {
        Land land = countries.land(player.getLocation());
        if (land == null || !land.members().contains(player.getUniqueId())) {
            player.sendActionBar(lang.render(Msg.INVASION_CALL_HOME));
            return;
        }
        long wait = last.getOrDefault(land.id(), 0L) + config.getLong("banner.call-rest-hours", 24) * 3_600_000L - System.currentTimeMillis();
        if (wait > 0) {
            player.sendActionBar(lang.render(Msg.INVASION_CALL_WAIT, Placeholder.unparsed("hours", String.valueOf(Math.ceilDiv(wait, 3_600_000L)))));
            return;
        }
        if (start(land, player, null)) banner.subtract();
        else player.sendActionBar(lang.render(Msg.INVASION_CALL_NONE));
    }
}
