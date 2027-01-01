package net.ucucraft.mobs.variant;

import eu.northsoft.bettermob.api.BetterMobAPI;
import eu.northsoft.bettermob.api.event.mob.BetterMobSpawnEvent;
import eu.northsoft.bettermob.api.event.mob.BetterMobLoadEvent;
import kr.toxicity.model.api.BetterModel;
import net.kyori.adventure.text.Component;
import net.ucucraft.mobs.companion.Stables;
import net.ucucraft.mobs.drops.DropTables;
import net.ucucraft.mobs.drops.Loot;
import net.ucucraft.mobs.drops.Tier;
import net.ucucraft.mobs.mob.MobTags;
import net.ucucraft.mobs.pirate.Stage;
import net.ucucraft.mobs.scaling.SpawnGuard;
import net.ucucraft.mobs.swarm.Grounds;
import net.ucucraft.mobs.variant.Roster.Variant;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.player.PlayerBucketEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.*;
import java.util.random.RandomGenerator;

public final class RegionalVariants implements Listener, Stage {
    private record Find(Material supply, String pattern, String profession) {}
    private final Map<String, Find> finds = new HashMap<>();
    private final MobTags tags;
    private final JavaPlugin plugin;
    private final NamespacedKey identity;
    private static final NamespacedKey ECLIPSE = new NamespacedKey("ucucraftweather", "eclipse_mob");
    private final RandomGenerator random;
    private final BetterMobAPI engine;
    private final SpawnGuard guard;
    private final Bodies bodies;
    private final Voyages voyages;
    private final Moves moves;
    private final Fauna fauna;
    private final Harness harness;
    private final Seasons seasons;
    private final Warbands warbands;
    private Stables stables;
    private net.ucucraft.mobs.drops.DropService drops;
    private Roster roster;
    private final Rave rave;
    private final Grounds grounds;

    public RegionalVariants(JavaPlugin plugin, RandomGenerator random, MobTags tags, BetterMobAPI engine, SpawnGuard guard, Grounds grounds) {
        this.tags = tags;
        this.grounds = grounds;
        this.plugin = plugin;
        this.random = random;
        this.engine = engine;
        this.guard = guard;
        identity = new NamespacedKey(plugin, "regional_variant");
        bodies = new Bodies(plugin);
        voyages = new Voyages(plugin, random, engine, guard, bodies, grounds::wild);
        fauna = new Fauna(plugin, bodies, engine, random, identity);
        moves = new Moves(plugin, random, bodies);
        seasons = new Seasons(plugin, random);
        warbands = new Warbands(plugin, this, seasons, random);
        rave = new Rave(plugin, random, bodies, this::variant);
        Bukkit.getPluginManager().registerEvents(rave, plugin);
        new SeasonAnimals(plugin, random, seasons);
        harness = new Harness(bodies, id -> roster.byId.get(id), this::variant, this::land, at -> underground(at, at.getBlock().getBiome().getKey().toString()));
        bodies.lamps(harness::lamps);
        Bukkit.getScheduler().runTaskTimer(plugin, harness, 2, 2);
        Bukkit.getPluginManager().registerEvents(new Throws(), plugin);
    }

    public net.ucucraft.mobs.companion.Wardrobe wardrobe() { return harness; }
    /** Show every custom body near this player again, wild and tame. */
    void refresh(org.bukkit.entity.Player player) {
        bodies.refresh(plugin, player);
        harness.refresh(plugin, player);
    }
    /** Wild and tame mounts live there. This class only passes them on. */
    public void stables(Stables stables) { this.stables = stables; }
    /** Species, place, artifact, gear and relic drops from drops.yml. */
    public void drops(net.ucucraft.mobs.drops.DropService drops) { this.drops = drops; }
    /** The region where something stands, for the drop perks. */
    public static String regionAt(Location at) { return WorldHooks.region(at); }

    private String land(Location at) {
        return roster.land(WorldHooks.region(at), at.getBlock().getBiome().getKey().toString());
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "variants.yml");
        if (!file.exists()) plugin.saveResource("variants.yml", false);
        var yaml = YamlConfiguration.loadConfiguration(file);
        roster = new Roster(Objects.requireNonNull(plugin.getResource("roster.tsv")));
        fauna.reload(roster);
        rave.use(this, roster);
        roster.biome("mushroom_fields", "mooshroom");
        // Without a configured pack the server must supply the models some other way, so show them to everyone.
        bodies.packRequired(packConfigured(plugin.getConfig().getString("model-pack.url", ""),
                plugin.getConfig().getString("model-pack.sha1", "")));
        bodies.glowing(plugin.getConfig().getBoolean("mob-light", true));
        moves.enabled(plugin.getConfig().getBoolean("special-moves", true));
        finds.clear();
        for (String region : yaml.getKeys(false)) {
            try {
                for (String biome : yaml.getStringList(region + ".biomes")) roster.biome(biome, region);
                String custom = yaml.getString(region + ".custom-pattern");
                if (custom != null && custom.isBlank()) throw new IllegalArgumentException("empty custom-pattern");
                String pattern = custom != null ? custom
                        : Material.valueOf(yaml.getString(region + ".trim") + "_ARMOR_TRIM_SMITHING_TEMPLATE").name()
                                .replace("_ARMOR_TRIM_SMITHING_TEMPLATE", "").toLowerCase(java.util.Locale.ROOT);
                var find = new Find(Material.valueOf(yaml.getString(region + ".supply")), pattern,
                        yaml.getString(region + ".profession"));
                if (find.profession() == null || find.profession().isBlank()) throw new IllegalArgumentException("missing profession");
                for (Variant v : roster.byId.values()) if (v.pool().equals(region)) finds.put(v.slug(), find);
            } catch (RuntimeException invalid) {
                plugin.getLogger().warning("Invalid mob habitat " + region + " in variants.yml: " + invalid.getMessage());
            }
        }
        var missing = roster.byId.values().stream().filter(v -> !defined(v)).map(Variant::id).toList();
        if (!missing.isEmpty()) plugin.getLogger().warning("Missing or mismatched BetterMob definitions: "
                + missing.size() + " (first: " + missing.getFirst() + "). Check BetterMob/mobs/sea.yml.");
    }

    static boolean packConfigured(String url, String sha1) {
        return url.matches("https?://[^\\s]+") && sha1.matches("[a-f0-9]{40}");
    }

    boolean installed(Variant v) {
        return defined(v) && BetterModel.modelOrNull(v.model()) != null;
    }

    private boolean defined(Variant v) {
        return engine.getMob(v.id()).filter(info -> info.type().name().equals(v.species())
                && info.modelId().isEmpty()).isPresent();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (!(event.getEntity() instanceof Mob mob)) return;
        if (mob instanceof Animals animal && roster.animal(mob.getType().name())) {
            fauna.spawn(animal, event.getSpawnReason());
            return;
        }
        boolean eclipse = event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.CUSTOM
                && mob.getPersistentDataContainer().has(ECLIPSE, PersistentDataType.BYTE);
        if (!eclipse && event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) return;
        String type = mob.getType().name();
        if (!roster.eligible(type) || mob.getWorld().getEnvironment() != World.Environment.NORMAL) return;
        Location at = mob.getLocation();
        var config = plugin.getConfig();
        var block = at.getBlock();
        String biome = block.getBiome().getKey().toString();
        boolean below = !eclipse && underground(at, biome);
        var options = eclipse ? roster.options("solar_eclipse", type)
                // Storms and eclipses stay above ground.
                : below ? roster.event(WorldHooks.events(at).stream().filter(BURIED::contains).toList(), false, type)
                : roster.event(WorldHooks.events(at), Roster.bloodMoon(mob.getWorld().getFullTime(),
                        config.getInt("blood-moon-every", 3)), type);
        double chance = config.getDouble("event-variant-chance", 0.65);
        // The season comes after events and before the land: its own roll already decided it.
        if (options.isEmpty() && !eclipse && !below) {
            options = seasons.pool(roster, at, type);
            if (!options.isEmpty()) chance = 1;
        }
        if (options.isEmpty() && !eclipse) {
            String region = WorldHooks.region(at);
            options = below ? roster.underground(region, biome, at.getBlockY(), type) : roster.regional(region, biome, type);
            chance = type.equals("ENDERMAN") ? config.getDouble("enderman-variant-chance", 0.5)
                    : below ? config.getDouble("cave-variant-chance", 0.3) : config.getDouble("regional-variant-chance", 0.18);
        }
        boolean themed = !options.isEmpty() && random.nextDouble() < chance;
        if (!themed) {
            options = eclipse || random.nextDouble() >= config.getDouble("everyday-variant-chance", 0.35) ? List.of() : roster.everyday(type);
            if (options.isEmpty()) {
                // Still an ordinary mob: it may wear something for the season.
                if (!eclipse) Bukkit.getScheduler().runTask(plugin, () -> {
                    if (untouched(mob)) seasons.headwear(mob);
                });
                return;
            }
        }
        Variant selected = Roster.pick(options, random);
        // Wait until the original spawn is accepted. Do not cancel natural spawn attempts or retry failed ones.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (themed) replace(mob, selected, eclipse);
            else clothe(mob, selected);
        });
    }

    static final Set<String> BURIED = Set.of("earthquake", "volcanic_eruption", "global_volcanic_eruption");

    /** Inside a cave biome, or in the dark well under the surface. A roof or a cellar is not a cave. */
    boolean underground(Location at, String biome) {
        if (roster.cave(biome)) return true;
        return at.getBlock().getLightFromSky() == 0
                && at.getBlockY() < at.getWorld().getHighestBlockYAt(at, HeightMap.OCEAN_FLOOR) - 8;
    }

    /** Dress the natural mob itself. It keeps its strength, its drops and its place in the mob cap. */
    private void clothe(Mob mob, Variant v) {
        if (!untouched(mob) || BetterModel.modelOrNull(v.model()) == null
                || bodies.clothed(mob.getLocation(), 96) >= plugin.getConfig().getInt("everyday-cap", 24)) return;
        // Clothes would hide real armour and weapons, which players need to see.
        var gear = mob.getEquipment();
        for (var piece : gear.getArmorContents()) if (piece != null && !piece.isEmpty()) return;
        if (!gear.getItemInOffHand().isEmpty()) return;
        boolean archer = mob instanceof AbstractSkeleton;
        if (archer ? gear.getItemInMainHand().getType() != Material.BOW : !gear.getItemInMainHand().isEmpty()) return;
        if (!bodies.dress(mob, v, true)) return;
        mob.setCanPickupItems(false);
        mob.getPersistentDataContainer().set(identity, PersistentDataType.STRING, v.slug());
        bodies.arrive(mob);
    }

    /** BetterMob reloads its own mobs. Clothed natural ones are ours to dress again. */
    @EventHandler
    public void onReturn(EntitiesLoadEvent event) {
        boolean fresh = fauna.generated(event.getChunk());
        for (Entity entity : event.getEntities()) {
            if (fresh && entity instanceof Animals animal && roster.animal(animal.getType().name())
                    && !animal.getPersistentDataContainer().has(identity)) fauna.generated(animal);
            if (!(entity instanceof Mob mob) || !mob.getPersistentDataContainer().has(identity, PersistentDataType.STRING)) continue;
            var v = variant(mob);
            if (v != null && v.fauna() && mob instanceof Animals animal && !engine.isBetterMob(mob))
                fauna.restore(animal, v);
            if (v != null && v.plain() && !engine.isBetterMob(mob)) bodies.dress(mob, v);
        }
    }

    private boolean untouched(Mob mob) {
        return mob.isValid() && !mob.isDead() && mob.customName() == null && mob.getVehicle() == null
                && mob.getPassengers().isEmpty() && !mob.isLeashed() && mob.getLastDamageCause() == null
                && !(mob instanceof Ageable age && !age.isAdult()) && !engine.isBetterMob(mob);
    }

    private void replace(Mob original, Variant v, boolean eclipse) {
        if (!untouched(original) || !installed(v)) return;
        // Plugin spawns do not count toward the natural mob cap, so without this each swap would free a slot.
        if (bodies.near(original.getLocation(), 128) >= plugin.getConfig().getInt("variant-cap", 35)) return;
        LivingEntity next = guard.spawn(engine, v.id(), original.getLocation(), MobTags.Origin.VARIANT);
        if (next == null) return;
        next.addPotionEffects(original.getActivePotionEffects());
        if (eclipse) next.getPersistentDataContainer().set(ECLIPSE, PersistentDataType.BYTE, (byte) 1);
        original.remove();
        rave.maybe(next, v);
    }

    @EventHandler
    public void onModel(BetterMobSpawnEvent event) {
        Variant v = roster.byId.get(event.getMob().id());
        if (v == null || !event.getMob().modelId().isEmpty()) return;
        var entity = event.getEntity();
        if (v.mount()) {
            // A mount is an animal of our own. The one from the mob engine only marks the place.
            Location at = entity.getLocation();
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (entity.isValid()) entity.remove();
                if (stables != null) stables.hatch(net.ucucraft.mobs.companion.Steed.of(v.slug()), at, true);
            });
            return;
        }
        entity.getPersistentDataContainer().set(identity, PersistentDataType.STRING, v.slug());
        if (entity instanceof Enemy) {
            entity.setRemoveWhenFarAway(true);
        }
        if (entity instanceof Ageable age) age.setAdult();
        if (bodies.dress(entity, v, true)) bodies.arrive(entity);
        if (v.fauna() && entity instanceof Animals animal) fauna.show(animal, v);
        moves.enlist(entity, v);
        if (v.sea() && SeaLife.of(v.slug()).mood.hostile()) tags.setHostile(entity);
        if (v.sea()) voyages.adopt(entity, v, true);
        if (Rave.SLUG.equals(v.slug())) rave.host(entity);
    }

    @EventHandler
    public void onLoad(BetterMobLoadEvent event) {
        Variant v = roster.byId.get(event.getMob().id());
        if (v == null || !event.getMob().modelId().isEmpty()) return;
        LivingEntity entity = event.getEntity();
        if (v.mount()) return;
        // BetterModel hides the body per viewer. An older build saved the real invisibility flag in the world.
        if (entity.isInvisible() && !entity.hasPotionEffect(PotionEffectType.INVISIBILITY)
                && v.slug().equals(entity.getPersistentDataContainer().get(identity, PersistentDataType.STRING))) {
            entity.setInvisible(false);
        }
        bodies.dress(entity, v);
        if (v.fauna() && entity instanceof Animals animal) fauna.show(animal, v);
        moves.enlist(entity, v);
        if (v.sea() && SeaLife.of(v.slug()).mood.hostile()) tags.setHostile(entity);
        if (v.sea()) voyages.adopt(entity, v, false);
        // A crab saved mid-dance wakes up again; a rave crab starts its party again.
        if (Rave.crab(v) && entity instanceof Mob mob && !mob.isAware()) mob.setAware(true);
        if (Rave.SLUG.equals(v.slug())) rave.host(entity);
    }

    Moves moves() { return moves; }
    Roster roster() { return roster; }
    /** War bands drawn from these pools, for the encounter event. */
    public Warbands warbands() { return warbands; }

    /** Spawn a themed mob outside the natural spawn, such as a rave crab and its guests. */
    LivingEntity summon(Variant v, Location at) {
        return installed(v) ? guard.spawn(engine, v.id(), at, MobTags.Origin.VARIANT) : null;
    }

    /** Spawn one mob of a band. Bands are planned, so they ignore the cap on themed mobs. */
    LivingEntity raise(Variant v, Location at) {
        return installed(v) ? guard.spawn(engine, v.id(), at, MobTags.Origin.SWARM) : null;
    }
    Bodies bodies() { return bodies; }

    @Override public LivingEntity enlist(String slug, Location at) {
        var v = roster.byId.get("sea_" + slug);
        return v == null || !installed(v) ? null : guard.spawn(engine, v.id(), at, MobTags.Origin.VARIANT);
    }
    @Override public void play(LivingEntity mob, String clip) { bodies.play(mob, clip); }
    @Override public void hold(LivingEntity mob, String clip, boolean on) { bodies.hold(mob, clip, on); }
    @Override public void carried(LivingEntity mob, double dx, double dz) { bodies.carried(mob, dx, dz); }

    /** Every 20 seconds. Wildlife and raiders that meet players on the open sea. */
    public void voyages() { voyages.encounters(roster, this::installed); }

    public void stop() {
        rave.stop();
        fauna.stop();
        voyages.stop();
        moves.stop();
        bodies.stop();
    }

    /** Season and weather items from UcucraftItems: item-drops.drops.<mob slug or pool:<pool>>.<item id> = chance. */
    private void itemDrops(Variant v, java.util.List<ItemStack> drops, double luck) {
        var section = plugin.getConfig().getConfigurationSection("item-drops");
        if (section == null || !section.getBoolean("enabled", true)) return;
        for (String key : new String[]{v.slug(), "pool:" + v.pool()}) {
            var table = section.getConfigurationSection("drops." + key);
            if (table == null) continue;
            for (String id : table.getKeys(false)) {
                if (random.nextDouble() >= Math.min(1, table.getDouble(id) * luck)) continue;
                ItemStack item = id.startsWith("book:") ? template(id) : id.startsWith("template:") ? template(id.substring(9)) : WorldHooks.item(id);
                if (item != null) drops.add(item);
            }
        }
    }

    /**
     * A trim or a book, see {@link net.ucucraft.mobs.drops.Scrolls#template}.
     */
    static ItemStack template(String id) {
        return net.ucucraft.mobs.drops.Scrolls.template(id);
    }

    /** Everything the bestiary lists for a mob: its body's leavings, drops.yml and item-drops, one row for each item. */
    List<DropTables.Listed> listing(Variant v) {
        var rows = new ArrayList<DropTables.Listed>();
        boolean on = drops != null && drops.enabled();
        if (v.sea()) {
            var life = SeaLife.of(v.slug());
            if (life.loot != null) rows.add(new DropTables.Listed(Loot.item(life.loot, 1), Math.min(1, life.lootChance)));
            if (life.boss()) rows.add(new DropTables.Listed(Loot.item("HEART_OF_THE_SEA", 1), .2));
        }
        Kin kin = v.kin();
        if (kin != null && kin.loot != null && !(on && drops.tables().hasSpecies(v.slug())))
            rows.add(new DropTables.Listed(Loot.item(kin.loot, 1), .6));
        if (on) {
            Tier tier = drops.tables().tier(v.slug());
            if (tier == null) tier = tier(v);
            String cave = "cave:" + (v.pool().equals("the_deep") ? "deep" : v.pool());
            String place = roster.cavePool(v.pool()) ? drops.tables().hasPlace(cave) ? cave : "cave:any"
                    : roster.eventPool(v.pool()) ? "event:" + v.pool() : roster.landPool(v.pool()) ? v.pool() : null;
            if (tier != null || v.plain()) rows.addAll(drops.tables().listing(v.slug(), v.trait(), v.sea(), tier, place, drops::known));
        }
        var section = plugin.getConfig().getConfigurationSection("item-drops");
        if (section != null && section.getBoolean("enabled", true)) for (String key : List.of(v.slug(), "pool:" + v.pool())) {
            var table = section.getConfigurationSection("drops." + key);
            if (table != null) for (String id : table.getKeys(false)) rows.add(new DropTables.Listed(id.startsWith("book:") ? Loot.of(Loot.Kind.TEMPLATE, id, 1) : id.startsWith("template:")
                    ? Loot.of(Loot.Kind.TEMPLATE, id.substring(9), 1) : Loot.item(id, 1), Math.min(1, table.getDouble(id))));
        }
        var merged = new LinkedHashMap<String, DropTables.Listed>();
        for (var row : rows) merged.merge(row.loot().kind() + ":" + row.loot().id(), row, (a, b) -> a.and(b.chance()));
        return List.copyOf(merged.values());
    }

    Variant variant(Entity mob) {
        String slug = mob.getPersistentDataContainer().get(identity, PersistentDataType.STRING);
        if (slug == null) return null;
        Variant v = roster.byId.get("sea_" + slug);
        return v != null ? v : engine.getMobInfo(mob).map(info -> roster.byId.get(info.id())).orElse(null);
    }

    /** Half out of the ground is no time to bite or draw a bow. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void early(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Mob mob && bodies.arriving(mob)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void early(ExplosionPrimeEvent event) {
        if (event.getEntity() instanceof Creeper creeper && bodies.arriving(creeper)) {
            creeper.setIgnited(false);
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlink(EntityTeleportEvent event) {
        if (event.getEntity() instanceof Enderman tall && variant(tall) != null)
            Bukkit.getScheduler().runTask(plugin, () -> bodies.blink(tall));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void hit(EntityDamageByEntityEvent event) {
        Entity source = event.getDamager();
        if (source instanceof Projectile shot && shot.getShooter() instanceof Entity shooter) source = shooter;
        if (source instanceof Creeper || !(source instanceof Mob)) return;
        var v = variant(source);
        if (v == null) return;
        // Sea life and throwers animate when they strike, not when the hit lands. A shield still sees the swing.
        if (event.getDamager() == source && !v.sea() && !v.elemental() && !moves.busy(source)) bodies.strike(source);
        if (event.getEntity() instanceof Player player && event.getFinalDamage() > 0)
            Traits.apply(v.trait(), source.getLocation(), player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (event.getFinalDamage() > 0 && event.getEntity() instanceof LivingEntity entity) {
            bodies.hurt(entity);
            voyages.hurt(entity, event);
        }
    }

    /** Elementals reuse the stray's strafing bow AI. The arrow becomes a clump of their element. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        var v = variant(event.getEntity());
        if (v == null) return;
        if (bodies.arriving(event.getEntity())) {
            event.setCancelled(true);
            return;
        }
        bodies.shoot(event.getEntity());
        if (!v.elemental()) return;
        var arrow = event.getProjectile();
        event.setProjectile(Throws.launch(event.getEntity(), arrow.getLocation(), arrow.getVelocity().multiply(.8),
                new ItemStack(Throws.matter(v.slug()))));
        arrow.getWorld().playSound(arrow.getLocation(), v.trait().equals("ember") ? Sound.ENTITY_BLAZE_SHOOT
                : Sound.ENTITY_BREEZE_SHOOT, SoundCategory.HOSTILE, 1, 1.1f);
    }

    private boolean wild(Entity entity) {
        var v = variant(entity);
        return v != null && v.sea();
    }

    // The hidden animal must not be fed, ridden or scooped into a bucket.
    @EventHandler(ignoreCancelled = true)
    public void onTouch(PlayerInteractEntityEvent event) {
        if (!wild(event.getRightClicked())) return;
        event.setCancelled(true);
        if (stables != null && event.getRightClicked() instanceof LivingEntity animal && event.getHand() == org.bukkit.inventory.EquipmentSlot.HAND)
            stables.court(event.getPlayer(), animal);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucket(PlayerBucketEntityEvent event) {
        if (wild(event.getEntity())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void burst(EntityExplodeEvent event) {
        if (!(event.getEntity() instanceof Creeper creeper)) return;
        var v = variant(creeper);
        // Ordinary creepers in a scarf are still ordinary creepers.
        if (v == null || v.plain()) return;
        // The land breaks as under any creeper, and Countries spares claims. A test and a fight on deck leave blocks alone.
        if (!plugin.getConfig().getBoolean("creeper-block-damage", true) || v.pool().equals("black_sails")
                || tags.origin(creeper) == MobTags.Origin.TEST) event.blockList().clear();
        Location at = event.getLocation();
        for (Player player : at.getNearbyPlayers(4)) {
            if (player.getLocation().distanceSquared(at) <= 16 && player.hasLineOfSight(creeper))
                Traits.apply(v.trait(), at, player);
        }
    }

    /** One chance per exposed player per 30 s. Daylight normally suppresses desert monsters. */
    public void patrols() {
        if (!plugin.getConfig().getBoolean("sandstorm-patrols", true)) return;
        for (Player player : Bukkit.getOnlinePlayers()) {
            var world = player.getWorld();
            if (world.getEnvironment() != World.Environment.NORMAL || !world.isDayTime()
                    || world.getDifficulty() == Difficulty.PEACEFUL || !Boolean.TRUE.equals(world.getGameRuleValue(GameRules.SPAWN_MOBS))
                    || player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) continue;
            Location at = player.getLocation();
            if (!WorldHooks.events(at).contains("sandstorm") || at.getBlockY() < world.getHighestBlockYAt(at)
                    || random.nextDouble() >= plugin.getConfig().getDouble("event-variant-chance", .65)
                    || at.getNearbyEntitiesByType(Monster.class, 48).size() >= 8) continue;
            double angle = random.nextDouble(2 * Math.PI);
            int x = at.getBlockX() + (int) Math.round(26 * Math.cos(angle));
            int z = at.getBlockZ() + (int) Math.round(26 * Math.sin(angle));
            if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
            var ground = world.getHighestBlockAt(x, z);
            var spawn = ground.getLocation().add(.5, 1, .5);
            if (!ground.getType().isSolid() || !spawn.getBlock().getType().isAir()
                    || !spawn.clone().add(0,1,0).getBlock().getType().isAir()
                    || !world.getWorldBorder().isInside(spawn) || !spawn.getNearbyPlayers(16).isEmpty()
                    || !WorldHooks.events(spawn).contains("sandstorm") || !grounds.test(at) || !grounds.test(spawn)) continue;
            var pool = roster.options("sandstorm", random.nextBoolean() ? "HUSK" : "SKELETON");
            if (pool.isEmpty()) continue;
            Variant v = Roster.pick(pool, random);
            if (installed(v)) guard.spawn(engine, v.id(), spawn, MobTags.Origin.VARIANT);
        }
    }

    /** The new drop layers (docs/DROPS.md, docs/RELICS.md) in place of the old regional finds. */
    private void dropsFor(EntityDeathEvent event, LivingEntity entity, Variant v) {
        var tables = drops.tables();
        Tier tier = tables.tier(v.slug());
        if (tier == null) tier = tier(v);
        if (tier == null) {
            // Everyday outfits have no tier and drop only the clothes they wear (DROPS.md).
            if (v.plain()) drops.cosmetics(entity, v.slug(), 1.0 + Math.clamp(tags.difficulty(entity), 0, 100) / 100.0, event.getDrops());
            return;
        }
        Location at = entity.getLocation();
        String biome = at.getBlock().getBiome().getKey().toString();
        String region = WorldHooks.region(at);
        String place = null;
        double scale = 1;
        var extra = new ArrayList<String>();
        if (roster.cavePool(v.pool())) {
            String path = biome.substring(biome.indexOf(':') + 1);
            place = at.getBlockY() < -32 || path.equals("deep_dark") ? "cave:deep"
                    : tables.hasPlace("cave:" + path) ? "cave:" + path : "cave:any";
            scale = tables.depthScale(at.getBlockY());
            if ("geodehaven".equals(roster.habitat(region))) extra.add("geodehaven");
        } else if (roster.eventPool(v.pool())) {
            place = "event:" + v.pool();
        } else if (roster.landPool(v.pool())) {
            place = v.pool();
        }
        drops.kill(entity.getKiller(), entity, v.slug(), v.pool(), tier, v.trait(), v.sea(), place, scale, extra, region,
                1.0 + Math.clamp(tags.difficulty(entity), 0, 100) / 100.0, displayName(v),
                region == null ? net.ucucraft.mobs.drops.DropService.title(v.pool()) : net.ucucraft.mobs.drops.DropService.title(region),
                event.getDrops());
    }

    private static final Set<Kin> SMALL = EnumSet.of(Kin.NEWT, Kin.SALAMANDER, Kin.TORTOISE, Kin.SPORELING, Kin.SNAPPER, Kin.ANTLION, Kin.WASP);

    /** The tier rule of docs/DROPS.md for a mob drops.yml does not list. Null for mobs without a tier. */
    static Tier tier(Variant v) {
        if (v.plain() || v.fauna() || v.mount() || v.pool().equals("companions") || v.pool().equals("rave")) return null;
        Kin kin = v.kin();
        if (kin == Kin.GOLEM || kin == Kin.MIMIC) return Tier.ELITE;
        if (v.elemental() || kin == Kin.IMP || kin == Kin.HARPY || kin == Kin.BORER || v.moves().contains(Move.RALLY)) return Tier.CHAMPION;
        if (!v.moves().isEmpty() || SMALL.contains(kin) || (v.sea() && SeaLife.of(v.slug()).mood.hostile())) return Tier.SKILLED;
        return Tier.COMMON;
    }

    /** "frostglass_archer" -> "Frostglass Archer". The old encounter ids run their words together: "VoidStalker" -> "Void Stalker". */
    static String displayName(Variant v) {
        if (!v.id().startsWith("sea_")) return v.id().replaceAll("(?<=[a-z])(?=[A-Z])", " ");
        return net.ucucraft.mobs.drops.DropService.title(v.slug());
    }

    @EventHandler(ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        var entity = event.getEntity();
        var origin = tags.origin(entity);
        bodies.death(entity);
        var v = variant(entity);
        if (v != null && (v.sea() || v.kin() != null)) {
            // Bones, rotten flesh and raw cod belong to the hidden animal.
            event.getDrops().clear();
            Kin kin = v.kin();
            boolean listed = drops != null && drops.enabled() && drops.tables().hasSpecies(v.slug());
            if (kin != null && kin.loot != null && !listed && origin != MobTags.Origin.TEST && random.nextDouble() < .6)
                event.getDrops().add(new ItemStack(Material.valueOf(kin.loot), random.nextInt(1, kin == Kin.MIMIC || kin == Kin.GOLEM ? 5 : 3)));
            if (v.sea() && origin != MobTags.Origin.TEST) {
                var life = SeaLife.of(v.slug());
                boolean rare = !v.morphs().isEmpty() && bodies.model(entity, v).equals(v.model() + "__" + v.morphs().getLast());
                int count = life.drops(bodies.size(entity, v), rare, random.nextDouble(), life.mood.hostile() ? random.nextInt(1, 4) : 1);
                if (life.loot != null && count > 0) event.getDrops().add(new ItemStack(Material.valueOf(life.loot), count));
                if (life.boss()) {
                    event.setDroppedExp(60);
                    if (random.nextDouble() < .2) event.getDrops().add(new ItemStack(Material.HEART_OF_THE_SEA));
                }
            }
        }
        if (entity.getKiller() == null || (origin != MobTags.Origin.NATURAL && origin != MobTags.Origin.VARIANT)) return;
        if (v != null) itemDrops(v, event.getDrops(), 1.0 + Math.clamp(tags.difficulty(entity), 0, 100) / 100.0);
        if (v != null && drops != null && drops.enabled()) {
            dropsFor(event, entity, v);
            return;
        }
        var find = finds.get(entity.getPersistentDataContainer().get(identity, PersistentDataType.STRING));
        if (find == null) return;
        double multiplier = 1.0 + Math.clamp(tags.difficulty(entity), 0, 100) / 100.0;
        double roll = random.nextDouble() / multiplier;
        var config = plugin.getConfig();
        double scroll = config.getDouble("regional-finds.scroll-chance", 0.008);
        double template = config.getDouble("regional-finds.template-chance", 0.035);
        if (roll < scroll) {
            var item = new ItemStack(Material.PAPER);
            item.editMeta(meta -> {
                String profession = find.profession();
                meta.displayName(Component.text(
                        Character.toUpperCase(profession.charAt(0)) + profession.substring(1) + " Scroll"));
                meta.setEnchantmentGlintOverride(true);
                meta.getPersistentDataContainer().set(new NamespacedKey("ucucraftskills", "scroll_class"),
                        PersistentDataType.STRING, profession);
            });
            event.getDrops().add(item);
        } else if (roll < scroll + template) {
            event.getDrops().add(template(find.pattern()));
        } else if (roll < scroll + template + config.getDouble("regional-finds.supply-chance", 0.12)) {
            event.getDrops().add(new ItemStack(find.supply(), random.nextInt(1, 4)));
        }
    }

}
