package net.ucucraft.mobs.pirate;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.ucucraft.mobs.difficulty.DifficultyService;
import net.ucucraft.mobs.lang.LangManager;
import net.ucucraft.mobs.lang.Msg;
import net.ucucraft.mobs.pirate.Hand.Role;
import net.ucucraft.mobs.reward.RewardService;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.random.RandomGenerator;

/** Sends Black Sail ships after players at sea. Needs BlockShips and DefCoreLib; without them it is never created. */
public final class Pirates implements Listener {
    static final String SHOT = "ucm_pirate_shot";
    public static final List<String> KINDS = java.util.stream.Stream.concat(Arrays.stream(Kind.values()).map(Kind::id),
            Fleet.LINES.stream().map(Fleet.Line::id)).toList();

    private final JavaPlugin plugin;
    private final Stage stage;
    private final LangManager lang;
    private final RewardService rewards;
    private final DifficultyService difficulty;
    private final RandomGenerator random;
    private final List<Raid> raids = new ArrayList<>();
    private final Map<UUID, Long> rested = new HashMap<>();
    /** Largest hit of each explosion or sweep in the current tick, so one blast counts once per ship. */
    private final Map<UUID, Double> blast = new HashMap<>();
    private int blastTick;
    private final Map<UUID, Long> captured = new HashMap<>();

    public Pirates(JavaPlugin plugin, Stage stage, LangManager lang, RewardService rewards, DifficultyService difficulty, RandomGenerator random) {
        this.plugin = plugin;
        this.stage = stage;
        this.lang = lang;
        this.rewards = rewards;
        this.difficulty = difficulty;
        this.random = random;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        Bukkit.getScheduler().runTaskTimer(plugin, this::lookout, 420, 400);
    }

    public static boolean possible() {
        var plugins = Bukkit.getPluginManager();
        return plugins.isPluginEnabled("BlockShips") && plugins.isPluginEnabled("DefCoreLib");
    }

    private void tick() {
        if (raids.isEmpty()) return;
        for (Raid raid : List.copyOf(raids)) {
            try {
                if (!raid.over()) raid.tick();
            } catch (RuntimeException broken) {
                // One bad encounter must not stop the others or stay behind as a ghost ship.
                plugin.getLogger().log(java.util.logging.Level.WARNING, "A pirate raid failed and was removed", broken);
                raid.finish();
            }
            if (raid.over()) raids.remove(raid);
        }
    }

    // ---------------------------------------------------------------- when they come

    /** Every 20 seconds, for each crewed ship on the open sea. */
    private void lookout() {
        var config = plugin.getConfig();
        if (!config.getBoolean("pirates.enabled", true) || raids.stream().map(r -> r.fleet).distinct().count() >= config.getInt("pirates.max-raids", 2)) return;
        double chance = config.getDouble("pirates.chance", .04);
        long now = System.currentTimeMillis(), rest = (long) (config.getDouble("pirates.cooldown-minutes", 30) * 60_000);
        captured.values().removeIf(until -> until < now);
        rested.values().removeIf(until -> until < now);
        var seen = new HashSet<UUID>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            World world = player.getWorld();
            if (world.getEnvironment() != World.Environment.NORMAL || world.getDifficulty() == Difficulty.PEACEFUL || !Raid.mortal(player)
                    || !Boolean.TRUE.equals(world.getGameRuleValue(GameRules.SPAWN_MOBS)) || rested.containsKey(player.getUniqueId())
                    || !player.getLocation().getBlock().getBiome().getKey().getKey().contains("ocean")) continue;
            Quarry ship = Quarry.under(player);
            if (ship == null || !seen.add(ship.id()) || Math.abs(ship.y - world.getSeaLevel()) > 6 || busy(ship)) continue;
            if (random.nextDouble() >= chance) continue;
            if (ship.crew().stream().anyMatch(p -> rested.containsKey(p.getUniqueId()))) continue;
            if (send(null, player, ship) == null) {
                for (Player sailor : ship.crew()) rested.put(sailor.getUniqueId(), now + rest);
                return;
            }
        }
    }

    private boolean busy(Quarry ship) {
        return raids.stream().anyMatch(r -> r.quarry != null && r.quarry.id().equals(ship.id())
                || r.ship.world == ship.world && Math.hypot(r.ship.x - ship.x, r.ship.z - ship.z) < 160);
    }

    private static boolean haunted(Location at) {
        World world = at.getWorld();
        if (world.hasStorm() || world.getTime() >= 13000 && world.getTime() < 23000) return true;
        if (!Bukkit.getPluginManager().isPluginEnabled("UcucraftWeather")) return false;
        var weather = Bukkit.getServicesManager().load(net.ucucraft.weather.api.WeatherApi.class);
        if (weather == null) return false;
        var here = weather.weather(at);
        return here != null && (here.conditions().contains("storm") || here.conditions().contains("fog"))
                || weather.eventsAt(at).stream().anyMatch(e -> e.contains("fog"));
    }

    /** Reserve the whole fleet before announcing it. A failed escort leaves no flagship behind. */
    private Msg send(String request, Player player, Quarry ship) {
        var config = plugin.getConfig();
        int slots = config.getInt("pirates.max-ships", 5) - raids.size();
        int budget = config.getInt("pirates.max-displays", 2000) - raids.stream().mapToInt(r -> r.ship.plan.displays()).sum();
        var plans = new EnumMap<Kind, Blueprint>(Kind.class);
        for (Kind kind : Kind.values()) {
            try {
                plans.put(kind, plan(kind.id()));
            } catch (FileNotFoundException missing) {
                // Servers can install the drawings one at a time.
            } catch (IOException bad) {
                plugin.getLogger().warning(kind.id() + ": " + bad.getMessage());
            }
        }
        var lines = new ArrayList<>(Fleet.LINES);
        if (request != null) for (Kind kind : Kind.values()) if (kind.id().equals(request)) lines.add(new Fleet.Line(request, 1, kind));
        lines.removeIf(line -> line.ships().size() > slots || !plans.keySet().containsAll(line.ships())
                || line.ships().stream().mapToInt(k -> plans.get(k).displays()).sum() > budget);
        List<Player> aboard = ship.crew().stream().filter(Raid::mortal).toList();
        double local = difficulty.localDifficulty(ship.middle().toLocation(ship.world));
        int power = Fleet.strength(aboard.size(), ship.length, ship.health(), ship.maxHealth(), local);
        Fleet.Line line = request == null ? Fleet.choose(lines, power, haunted(player.getLocation()), random)
                : lines.stream().filter(l -> l.id().equals(request)).findFirst().orElse(null);
        if (line == null) return Msg.PIRATES_NO_ROOM;
        // Near a coast the first choice may not fit. Try weaker fleets before giving up.
        var berths = new ArrayList<Fleet.Line>(List.of(line));
        if (request == null) lines.stream().filter(l -> l != line && l.strength() <= line.strength() && l.ships().size() <= line.ships().size()
                && (haunted(player.getLocation()) || !l.ships().contains(Kind.WRAITH)))
                .sorted(Comparator.comparingInt(Fleet.Line::strength).reversed()).limit(3).forEach(berths::add);
        for (Fleet.Line option : berths) {
            Fleet fleet = muster(option, player, ship, aboard, plans, local);
            if (fleet == null) continue;
            for (Player sailor : ship.crew()) {
                for (Raid raid : fleet.ships) lang.send(sailor, Msg.PIRATES_SIGHTED, Placeholder.component("ship", raid.name()));
                sailor.playSound(sailor.getLocation(), Sound.BLOCK_BELL_USE, SoundCategory.HOSTILE, 1.5f, .6f);
            }
            return null;
        }
        return Msg.PIRATES_NO_ROOM;
    }

    /** The flag must find water. An escort that does not stays home. */
    private Fleet muster(Fleet.Line line, Player player, Quarry ship, List<Player> aboard, Map<Kind, Blueprint> plans, double local) {
        var config = plugin.getConfig();
        var fleet = new Fleet(line, raids);
        aboard.forEach(p -> fleet.party.add(p.getUniqueId()));
        fleet.party.add(player.getUniqueId());
        var rules = new Raid.Rules(config.getDouble("pirates.ship-damage-share", .08), config.getDouble("pirates.ship-damage-least", 2),
                config.getDouble("pirates.spare-below", .35), config.getDouble("pirates.cannonball-damage", 5),
                config.getInt("pirates.volleys-before-boarding", 3));
        double course = player.getYaw() + random.nextDouble(-60, 60);
        boolean ready = false;
        try {
            for (Kind kind : line.ships()) {
                int index = fleet.ships.size();
                Blueprint plan = plans.get(kind);
                Vessel vessel = launch(ship, kind, plan, course + index * 360.0 / line.ships().size(), local);
                if (vessel == null) {
                    if (index == 0) return null;
                    continue;
                }
                var raid = new Raid(kind, vessel, ship, stage, lang, random, rules, fleet,
                        new Hoard(fleet.party, rewards, difficulty, index == 0 && line.ships().size() > 1));
                fleet.ships.add(raid);
                raids.add(raid);
                crew(raid, plan, kind);
                if (raid.hands.stream().noneMatch(h -> h.leader && h.alive())) return null;
            }
            ready = true;
            return fleet;
        } catch (RuntimeException bad) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Cannot launch " + line.id(), bad);
            return null;
        } finally {
            if (!ready) {
                fleet.ships.forEach(Raid::finish);
                raids.removeAll(fleet.ships);
            }
        }
    }

    private Vessel launch(Quarry ship, Kind kind, Blueprint plan, double course, double local) {
        World world = ship.world;
        Vector middle = ship.middle();
        for (int tries = 0; tries < 14; tries++) {
            Vector way = Platform.heading(course + (tries % 2 == 0 ? 1 : -1) * tries * 13);
            Vector at = middle.clone().add(way.multiply(74 - tries % 4 * 6)).setY(world.getSeaLevel() - .1);
            if (!world.getWorldBorder().isInside(at.toLocation(world)) || !open(world, middle, at, ship)) continue;
            float yaw = Platform.wrap(Math.toDegrees(Math.atan2(way.getX(), -way.getZ())));
            var hull = new Sailing.Hull(at.getX(), at.getZ(), plan.beam, plan.length, yaw);
            if (hull.overlaps(new Sailing.Hull(middle.getX(), middle.getZ(), ship.beam, ship.length, ship.yaw))
                    || raids.stream().anyMatch(r -> r.ship.world == world && hull.overlaps(new Sailing.Hull(
                    r.ship.x, r.ship.z, r.ship.plan.beam, r.ship.plan.length, r.ship.yaw)))) continue;
            if (kind == Kind.WRAITH) at.subtract(new Vector(0, 5, 0));
            var vessel = new Vessel(plan, at.toLocation(world), yaw, kind.hull * (1 + Math.clamp(local, 0, 100) / 200));
            if (vessel.clear(vessel.x, vessel.z, yaw)) return vessel;
            vessel.destroy();
        }
        return null;
    }

    /** Sea all the way from the meeting point to the player, with room to turn. */
    private static boolean open(World world, Vector from, Vector to, Quarry ship) {
        Vector way = to.clone().subtract(from).setY(0);
        double far = way.length();
        way.multiply(1 / far);
        for (double d = ship.length + 4; d <= far + 10; d += 6)
            for (int s = -1; s <= 1; s++)
                if (!Vessel.open(world, from.getX() + way.getX() * d - way.getZ() * s * 9, from.getZ() + way.getZ() * d + way.getX() * s * 9)) return false;
        return true;
    }

    private void crew(Raid raid, Blueprint plan, Kind kind) {
        Vessel ship = raid.ship;
        Blueprint.Point helm = plan.post("helm").getFirst();
        raid.muster(kind.leader, ship.at(helm), helm, true);
        boolean drowned = kind == Kind.WRAITH;
        for (Blueprint.Point p : plan.post("gunner")) {
            Hand hand = raid.muster(drowned ? Role.KEEPER : Role.GUNNER, ship.at(p), p, false);
            if (hand != null) hand.gunner = true;
        }
        for (Blueprint.Point p : plan.post("nest")) raid.muster(drowned ? Role.DIVER : Role.MARKSMAN, ship.at(p), p, false);
        for (Blueprint.Point p : plan.post("hermit")) raid.muster(drowned ? Role.KEELHAULED : Role.HERMIT, ship.at(p), p, false);
        var decks = plan.post("deck");
        for (int i = 0; i < decks.size(); i++)
            raid.muster(kind.deck.get(i % kind.deck.size()), ship.at(decks.get(i)), decks.get(i), false);
        if (!drowned) raid.muster(Role.MACAW, ship.at(helm).add(0, 9, 0), null, false);
    }

    /** An edited copy in the plugin folder wins over the bundled drawing. */
    private Blueprint plan(String kind) throws IOException {
        return Blueprint.read(drawing(kind, ".txt"));
    }

    private Reader drawing(String kind, String extension) throws IOException {
        String path = "ships/" + kind + extension;
        File own = new File(plugin.getDataFolder(), path);
        InputStream source = own.isFile() ? new FileInputStream(own) : plugin.getResource(path);
        if (source == null) throw new FileNotFoundException("no such ship");
        return new InputStreamReader(source, StandardCharsets.UTF_8);
    }

    // ---------------------------------------------------------------- operators

    public void command(CommandSender sender, String[] args) {
        String what = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
        if (what.equals("clear")) {
            raids.forEach(Raid::finish);
            lang.send(sender, Msg.PIRATES_CLEARED, Placeholder.unparsed("count", String.valueOf(raids.size())));
            raids.clear();
            return;
        }
        if (what.equals("info")) {
            if (raids.isEmpty()) lang.send(sender, Msg.PIRATES_EMPTY);
            for (Raid r : raids) lang.send(sender, Msg.PIRATES_INFO,
                    Placeholder.unparsed("fleet", r.fleet.line.id()), Placeholder.component("ship", r.name()),
                    Placeholder.unparsed("phase", r.phase().name()), Placeholder.unparsed("pos", Math.round(r.ship.x) + " " + Math.round(r.ship.z)),
                    Placeholder.unparsed("hp", Math.round(r.ship.health) + "/" + Math.round(r.ship.maxHealth)),
                    Placeholder.unparsed("parts", String.valueOf(r.ship.plan.displays())),
                    Placeholder.unparsed("crew", r.hands.stream().map(h -> h.role + ":" + h.state).toList().toString()));
            return;
        }
        if (what.equals("win") && sender instanceof Player player) {
            if (!player.isOp()) { lang.send(player, Msg.NO_PERMISSION); return; }
            raids.stream().filter(r -> r.fighting() && r.ship.world == player.getWorld())
                    .min(Comparator.comparingDouble(r -> player.getLocation().distanceSquared(r.ship.at(r.ship.plan.coffer))))
                    .ifPresentOrElse(r -> {
                        r.loot.party.add(player.getUniqueId());
                        r.victory();
                    }, () -> lang.send(player, Msg.PIRATES_EMPTY));
            return;
        }
        if (!(sender instanceof Player player) || !KINDS.contains(what)) {
            lang.send(sender, Msg.PIRATES_USAGE, Placeholder.unparsed("names", String.join("|", KINDS)));
            return;
        }
        Quarry ship = Quarry.under(player);
        Msg problem = ship == null ? Msg.PIRATES_NEED_SHIP : busy(ship) ? Msg.PIRATES_NO_ROOM : send(what, player, ship);
        if (problem != null) lang.send(player, problem);
    }

    // ---------------------------------------------------------------- the hull under fire

    private Raid of(Entity collider) {
        if (raids.isEmpty() || !(collider instanceof Shulker || collider instanceof Interaction)) return null;
        for (Raid raid : raids) if (raid.ship.owns(collider)) return raid;
        return null;
    }

    /** LOWEST, so a pirate hull never reaches the plugins that look for player ships. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onHull(EntityDamageEvent event) {
        Raid raid = of(event.getEntity());
        if (raid == null) {
            // A powder monkey scorches a player's deck about as much as one cannonball, not a third of the ship.
            if (event instanceof EntityDamageByEntityEvent by && by.getDamager() instanceof Creeper && by.getEntity() instanceof Shulker
                    && raids.stream().anyMatch(r -> r.crewed(by.getDamager()))) event.setDamage(Math.min(event.getDamage(), 4));
            return;
        }
        event.setCancelled(true);
        double amount = switch (event.getCause()) {
            case ENTITY_EXPLOSION, BLOCK_EXPLOSION -> event.getDamage() * .6;
            case ENTITY_ATTACK -> Math.min(3, event.getDamage() * .25);
            default -> 0;
        };
        if (amount <= 0) return;
        if (blastTick != Bukkit.getCurrentTick()) {
            blast.clear();
            blastTick = Bukkit.getCurrentTick();
        }
        double before = blast.getOrDefault(raid.ship.id(), 0d);
        if (amount <= before) return;
        blast.put(raid.ship.id(), amount);
        if (raid.fighting() && event.getDamageSource().getCausingEntity() instanceof Player player) raid.loot.party.add(player.getUniqueId());
        raid.hull(amount - before, event.getEntity().getLocation().add(0, .5, 0));
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onShot(ProjectileHitEvent event) {
        if (!(event.getHitEntity() instanceof Shulker hull) || Quarry.mechanism(hull) == null) return;
        Projectile shot = event.getEntity();
        if (shot.getScoreboardTags().contains(SHOT)) {
            // A marksman shoots at people. Arrows in a plank do not sink ships.
            event.setCancelled(true);
            shot.remove();
            return;
        }
        Raid raid = of(hull);
        if (raid == null) return;
        boolean hand = shot.getShooter() instanceof Player;
        double amount = switch (shot) {
            case Trident t -> 8;
            case AbstractArrow a -> hand ? 2.5 : 6;
            case SmallFireball f -> 10;
            case Fireball f -> 16;
            case Firework f -> 8;
            case ThrowableProjectile t -> 0;
            default -> 1;
        };
        if (raid.fighting() && shot.getShooter() instanceof Player shooter) raid.loot.party.add(shooter.getUniqueId());
        raid.hull(amount, shot.getLocation());
        if (!(shot instanceof Trident) && !(shot instanceof ThrowableProjectile)) {
            event.setCancelled(true);
            shot.remove();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(PlayerInteractEntityEvent event) {
        Raid raid = of(event.getRightClicked());
        if (raid == null) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND || raid.over() || raid.claiming) return;
        if (raid.ship.isCoffer(event.getRightClicked())) raid.open(event.getPlayer());
        else if (raid.ship.isHelm(event.getRightClicked())) claim(raid, event.getPlayer());
    }

    private void claim(Raid raid, Player player) {
        if (raid.phase() != Raid.Phase.PLUNDER || player.getGameMode() == GameMode.SPECTATOR) return;
        UUID id = player.getUniqueId();
        if (!plugin.getConfig().getBoolean("pirates.capture", true)) { lang.send(player, Msg.PIRATES_DISABLED); return; }
        if (!raid.loot.party.contains(id)) { lang.send(player, Msg.PIRATES_PARTY); return; }
        long now = System.currentTimeMillis();
        if (captured.getOrDefault(id, 0L) > now) { lang.send(player, Msg.PIRATES_COOLDOWN); return; }
        int tick = Bukkit.getCurrentTick();
        Integer asked = raid.confirm.get(id);
        // One click arrives as two packets, now and then in two ticks.
        if (asked != null && tick - asked < 6) return;
        if (!player.isSneaking() || asked == null || tick - asked > 160) {
            raid.confirm.put(id, tick);
            lang.send(player, Msg.PIRATES_CONFIRM);
            return;
        }
        raid.confirm.remove(id);
        raid.claiming = true;
        Msg result;
        try {
            var plan = BlockPlan.read(drawing(raid.kind.id(), ".blocks"));
            result = new Capture(raid, player, plan).place();
        } catch (FileNotFoundException absent) {
            result = Msg.PIRATES_MISSING;
        } catch (IOException | RuntimeException | LinkageError failed) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Capture failed for " + raid.kind.id(), failed);
            result = Msg.PIRATES_FAILED;
        } finally {
            raid.claiming = false;
        }
        if (result == Msg.PIRATES_CAPTURED || result == Msg.PIRATES_MOORED) {
            long cooldown = (long) (plugin.getConfig().getDouble("pirates.capture-cooldown-minutes", 0) * 60_000);
            if (cooldown > 0) captured.put(id, now + cooldown);
            raid.finish();
        }
        lang.send(player, result);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPoint(PlayerInteractAtEntityEvent event) { onClick(event); }

    @EventHandler(ignoreCancelled = true)
    public void onBlast(EntityExplodeEvent event) {
        if (raids.stream().anyMatch(r -> r.crewed(event.getEntity()))) event.blockList().clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFight(EntityDamageByEntityEvent event) {
        if (raids.isEmpty() || !(event.getDamageSource().getCausingEntity() instanceof Player player)) return;
        for (Raid r : raids) if (r.fighting() && r.holds(event.getEntity())) {
            r.loot.party.add(player.getUniqueId());
            if (event.getDamager() instanceof Projectile)
                for (Hand h : r.hands) if (h.mob.equals(event.getEntity())) h.cover = 32;
        }
    }

    /** The sun never clears a deck, since a night raid may last past dawn. Fire and burning arrows still do. */
    @EventHandler(ignoreCancelled = true)
    public void onSunburn(EntityCombustEvent event) {
        if (event.getClass() == EntityCombustEvent.class && event.getEntity() instanceof Mob mob && raids.stream().anyMatch(r -> r.holds(mob)))
            event.setCancelled(true);
    }

    /** Planks, waves and each other's shots do not hurt a crew. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (raids.isEmpty() || !(event.getEntity() instanceof Mob mob) || raids.stream().noneMatch(r -> r.holds(mob))) return;
        switch (event.getCause()) {
            case FALL, DROWNING, SUFFOCATION, CRAMMING, HOT_FLOOR, FLY_INTO_WALL -> event.setCancelled(true);
            case PROJECTILE -> {
                if (event instanceof EntityDamageByEntityEvent by && by.getDamager().getScoreboardTags().contains(SHOT)) event.setCancelled(true);
            }
            default -> { }
        }
    }

    public void stop() {
        raids.forEach(Raid::finish);
        raids.clear();
    }
}
