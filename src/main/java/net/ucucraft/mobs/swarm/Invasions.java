package net.ucucraft.mobs.swarm;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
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
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Drowned;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustByBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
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
 * country while its people are home. After a minute of warning its mobs come squad after squad, from every
 * side, until the defenders have killed enough of them. The more are dead the harder the next ones are, and
 * then the warlord comes. Killing it pays everyone who defended. Losing costs nothing but the reward, and the
 * army breaks no blocks. A country can also call one with a war banner, the item that otherwise rallies it.
 */
public final class Invasions implements Listener {

    private static final NamespacedKey ITEM = new NamespacedKey("ucucraftitems", "item_id");
    private static final String BANNER = "war_banner";

    /** An invader, and how many seconds it has been out of reach of every defender. */
    private static final class Invader {
        final LivingEntity mob;
        int away;

        Invader(LivingEntity mob) { this.mob = mob; }
    }

    private static final class War {
        final Land land;
        final World world;
        final String theme;
        final Warbands.Army army;
        final BossBar bar;
        final Map<UUID, Invader> mobs = new HashMap<>();
        /** Seconds each defender stood on the land, and those who killed something. */
        final Map<UUID, Integer> present = new HashMap<>();
        final Set<UUID> fighters = new HashSet<>();
        /** Seconds of warning left, then seconds since the attack began. */
        int warning, clock;
        /** How many have to die before the warlord comes, and how many did. */
        int size, killed;
        int deserted, blocked, third;
        /** The warlord while it is on the field, and the share of its health it had left when it was last seen. */
        UUID warlord;
        boolean crowned;
        double vigour = 1;
        boolean beaten;

        War(Land land, World world, String theme, Warbands.Army army, BossBar bar, int warning) {
            this.land = land;
            this.world = world;
            this.theme = theme;
            this.army = army;
            this.bar = bar;
            this.warning = warning;
        }

        double progress() { return Math.clamp(killed / (double) Math.max(1, size), 0, 1); }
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

    public void reload(ConfigurationSection section) {
        config = section;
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
        String theme = wanted != null ? wanted : theme();
        if (theme == null) return false;
        var army = bands.army(section(theme));
        if (army == null) return false;
        BossBar.Color colour;
        try {
            colour = BossBar.Color.valueOf(section(theme).getString("colour", "RED").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            colour = BossBar.Color.RED;
        }
        int warning = Math.max(5, config.getInt("warning-seconds", 60));
        War war = new War(land, world, theme, army,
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

    /** A theme with enough kinds of mobs, by weight. */
    private String theme() {
        var open = new ArrayList<String>();
        for (String id : themes()) {
            var army = bands.army(section(id));
            if (army == null || army.kinds() < 3) continue;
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
        if (war.warning > 0) {
            war.warning--;
            war.bar.name(lang.render(Msg.INVASION_BAR_WARNING, army(war), Placeholder.unparsed("seconds", String.valueOf(war.warning))));
            return;
        }
        if (war.beaten) {
            win(war);
            return;
        }
        war.clock++;
        war.deserted = here.isEmpty() ? war.deserted + 1 : 0;
        if (war.deserted > config.getInt("deserted-seconds", 120) || war.blocked > config.getInt("deserted-seconds", 120)
                || war.clock > config.getInt("limit-minutes", 30) * 60) {
            lose(war);
            return;
        }
        muster(war, here);
        if (!here.isEmpty()) {
            if (!war.crowned && war.killed < war.size) reinforce(war, here);
            else if (war.warlord == null) crown(war, here);
        }
        show(war);
    }

    /** Sizes the army to its defenders, and sends the strays away. They come back with the next squad. */
    private void muster(War war, List<Player> here) {
        // Somebody passing by does not make the army bigger. Once the warlord has come it stays as it is.
        int defenders = (int) here.stream().filter(p -> war.land.members().contains(p.getUniqueId()) || war.fighters.contains(p.getUniqueId())).count();
        if (!war.crowned && defenders > 0) war.size = Math.max(war.size, size(config, defenders));
        double reach = config.getDouble("reach", 20);
        int patience = config.getInt("stray-seconds", 45);
        for (var it = war.mobs.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Invader invader = e.getValue();
            LivingEntity mob = invader.mob;
            Player near = here.stream().min(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(mob.getLocation()))).orElse(null);
            invader.away = near == null || near.getLocation().distanceSquared(mob.getLocation()) <= reach * reach ? 0 : invader.away + 1;
            if (!mob.isValid() || invader.away > patience) {
                mob.remove();
                it.remove();
                if (e.getKey().equals(war.warlord)) {
                    war.vigour = vigour(mob);
                    war.warlord = null;
                }
                continue;
            }
            if (near != null && war.clock % 5 == 0 && mob instanceof Mob hunter && !(hunter.getTarget() instanceof Player)) hunter.setTarget(near);
            // By day a drowned leaves people on land alone. These came to fight.
            if (near != null && mob instanceof Drowned drowned && war.world.isDayTime()) {
                drowned.getPathfinder().moveTo(near, 1.1);
                if (near.getLocation().distanceSquared(mob.getLocation()) < 5 && drowned.hasLineOfSight(near)) drowned.attack(near);
            }
        }
    }

    /** How many invaders this many defenders have to kill. */
    static int size(ConfigurationSection c, int defenders) {
        return Math.max(1, Math.min(c.getInt("army.most", 480), c.getInt("army.base", 80) + c.getInt("army.per-defender", 40) * defenders));
    }

    /** How many invaders may be alive at once. */
    static int crowd(ConfigurationSection c, int defenders) {
        return Math.max(1, Math.min(c.getInt("alive.most", 60), c.getInt("alive.base", 20) + c.getInt("alive.per-defender", 8) * defenders));
    }

    private void reinforce(War war, List<Player> here) {
        int third = (int) (war.progress() * 3);
        if (third > war.third) {
            war.third = third;
            for (Player p : here) {
                p.sendActionBar(lang.render(Msg.INVASION_STRONGER, army(war)));
                p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, SoundCategory.HOSTILE, 32, 1.1f);
            }
        }
        if (war.clock % Math.max(1, config.getInt("squad-seconds", 4)) != 0) return;
        int room = Math.min(crowd(config, here.size()), war.size - war.killed) - war.mobs.size();
        int count = Math.min(room, random.nextInt(4, 8) + here.size());
        if (count <= 0) return;
        double progress = war.progress();
        double health = 1 + (config.getDouble("growth.health", 1.6) - 1) * progress, damage = 1 + (config.getDouble("growth.damage", 1.3) - 1) * progress;
        int came = bands.assault(company(here), war.army, count, progress, config, mob -> {
            Warbands.toughen(mob, health, damage);
            enlist(war, mob);
        });
        // Nowhere to stand around these players. Another side or another player may do.
        war.blocked = came > 0 || !war.mobs.isEmpty() ? 0 : war.blocked + Math.max(1, config.getInt("squad-seconds", 4));
    }

    private void crown(War war, List<Player> here) {
        boolean came = bands.warlord(company(here), war.army, config.getDouble("warlord-health.base", 300) + config.getDouble("warlord-health.per-defender", 150) * here.size(), mob -> {
            enlist(war, mob);
            war.warlord = mob.getUniqueId();
            mob.setHealth(Math.max(1, mob.getHealth() * war.vigour));
        });
        war.blocked = came ? 0 : war.blocked + 1;
        if (!came || war.crowned) return;
        war.crowned = true;
        bands.assault(company(here), war.army, config.getInt("guards", 8), 1, config, mob -> enlist(war, mob));
        for (Player p : here) {
            lang.send(p, Msg.INVASION_WARLORD, army(war));
            p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, SoundCategory.HOSTILE, 32, .7f);
        }
    }

    /** One of the defenders and those close by: a squad comes for them. */
    private List<Player> company(List<Player> here) {
        Player lead = here.get(random.nextInt(here.size()));
        return here.stream().filter(p -> p.getLocation().distanceSquared(lead.getLocation()) < 24 * 24).toList();
    }

    private void enlist(War war, LivingEntity mob) {
        mob.setPersistent(false);
        mob.setRemoveWhenFarAway(false);
        tags.setRewardTable(mob, "invasion-mob");
        var range = mob.getAttribute(Attribute.FOLLOW_RANGE);
        if (range != null) range.setBaseValue(Math.max(range.getBaseValue(), 64));
        war.mobs.put(mob.getUniqueId(), new Invader(mob));
    }

    private static double vigour(LivingEntity mob) {
        var most = mob.getAttribute(Attribute.MAX_HEALTH);
        return most == null ? 1 : Math.clamp(mob.getHealth() / most.getValue(), 0, 1);
    }

    private void show(War war) {
        Invader warlord = war.warlord == null ? null : war.mobs.get(war.warlord);
        if (warlord != null) {
            war.bar.progress((float) vigour(warlord.mob));
            war.bar.name(lang.render(Msg.INVASION_BAR_WARLORD, army(war)));
            warlord.mob.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, false, false));
            return;
        }
        int left = Math.max(0, war.size - war.killed);
        war.bar.progress((float) war.progress());
        war.bar.name(lang.render(Msg.INVASION_BAR, army(war), Placeholder.unparsed("percent", String.valueOf((int) (war.progress() * 100))),
                Placeholder.unparsed("left", String.valueOf(left))));
        if (left <= 5) for (Invader invader : war.mobs.values())
            invader.mob.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, false, false));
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
        war.mobs.values().forEach(invader -> invader.mob.remove());
        war.mobs.clear();
        for (Player p : plugin.getServer().getOnlinePlayers()) p.hideBossBar(war.bar);
    }

    private static boolean fighting(Player player) {
        return !player.isDead() && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE);
    }

    private War war(UUID invader) {
        for (War war : wars.values()) if (war.mobs.containsKey(invader)) return war;
        return null;
    }

    private void fell(War war, UUID id) {
        war.mobs.remove(id);
        if (id.equals(war.warlord)) war.beaten = true;
        else if (!war.crowned) war.killed++;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        UUID id = event.getEntity().getUniqueId();
        War war = war(id);
        if (war == null) return;
        Player killer = event.getEntity().getKiller();
        if (killer != null) war.fighters.add(killer.getUniqueId());
        fell(war, id);
    }

    /** A creeper that blows up is spent, and counts. Like the rest of the army it breaks nothing. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        War war = war(event.getEntity().getUniqueId());
        if (war == null) return;
        event.blockList().clear();
        if (event.getEntity() instanceof Creeper) fell(war, event.getEntity().getUniqueId());
    }

    /** An army that came by night, or was called by day, does not burn in the sun. */
    @EventHandler(ignoreCancelled = true)
    public void onSun(EntityCombustEvent event) {
        if (event instanceof EntityCombustByBlockEvent || event instanceof EntityCombustByEntityEvent) return;
        if (war(event.getEntity().getUniqueId()) != null) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onGrief(EntityChangeBlockEvent event) {
        if (war(event.getEntity().getUniqueId()) != null) event.setCancelled(true);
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
