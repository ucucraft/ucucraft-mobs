package net.ucucraft.mobs.variant;

import eu.northsoft.bettermob.api.BetterMobAPI;
import io.papermc.paper.event.entity.EntityMoveEvent;
import net.ucucraft.mobs.companion.Stables;
import net.ucucraft.mobs.mob.MobTags;
import net.ucucraft.mobs.pirate.Hulls;
import net.ucucraft.mobs.scaling.SpawnGuard;
import net.ucucraft.mobs.variant.Roster.Variant;
import net.ucucraft.mobs.variant.SeaLife.Mood;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/**
 * Meets players at sea with wildlife and steers it. Vanilla swimming goals ignore ships, so each creature's
 * own AI is off and this class sets its velocity. Nothing is saved with the world.
 */
final class Voyages implements Listener {
    static final class Swimmer {
        final LivingEntity entity;
        final Variant variant;
        final SeaLife life;
        final Sound sound;
        int side;
        double angle, scale, wounds;
        ShipAttacks.Run run;
        SeaTricks.Act act;
        /** Ticks spent closing in, and a jump over somebody's rail. */
        int eager, ashore;
        boolean raiding;
        /** On the way back into the water by a jump of its own. */
        boolean homing;
        Vector jump;
        /** Creatures that go for both take turns: a hull, then somebody aboard. */
        boolean fed;
        UUID provoked, parent;
        boolean nudged;
        Location refuge;
        int flee, airborneTicks, lastHurt;
        int age, cooldown = 60, leap, strike;
        Vector heading;
        boolean airborne;

        Swimmer(LivingEntity entity, Variant variant, RandomGenerator random) {
            this.entity = entity;
            this.variant = variant;
            life = SeaLife.of(variant.slug());
            sound = Registry.SOUNDS.getOrThrow(NamespacedKey.minecraft(life.sound));
            side = random.nextBoolean() ? 1 : -1;
            angle = random.nextDouble(2 * Math.PI);
            leap = 100 + random.nextInt(200);
            heading = new Vector(Math.cos(angle), 0, Math.sin(angle));
        }
    }

    /** Ticks a creature stays around before it leaves. */
    private static final int STAY = 20 * 300;

    private final JavaPlugin plugin;
    private final RandomGenerator random;
    private final BetterMobAPI engine;
    private final SpawnGuard guard;
    private final Bodies bodies;
    /** Off country land, where trouble may find a player. */
    private final Predicate<Location> wild;
    private final ShipAttacks attacks;
    private final SeaTricks tricks;
    /** When each player last met something that means harm. */
    private final Map<UUID, Integer> threatened = new HashMap<>();
    private final NamespacedKey growth;
    private final Map<UUID, Swimmer> swimmers = new HashMap<>();

    Voyages(JavaPlugin plugin, RandomGenerator random, BetterMobAPI engine, SpawnGuard guard, Bodies bodies, Predicate<Location> wild) {
        this.plugin = plugin;
        this.random = random;
        this.engine = engine;
        this.guard = guard;
        this.bodies = bodies;
        this.wild = wild;
        attacks = new ShipAttacks(plugin, bodies);
        tricks = new SeaTricks(bodies, attacks);
        growth = new NamespacedKey(plugin, "sea_size");
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::steer, 1, 2);
    }

    /** Every spawned sea creature comes through here, including operator tests. */
    void adopt(LivingEntity entity, Variant v, boolean fresh) {
        if (!(entity instanceof Mob mob)) return;
        mob.setAware(false);
        mob.setPersistent(false);
        mob.setRemoveWhenFarAway(false); // The steering loop removes it once nobody is near.
        mob.setSilent(true);
        mob.setGravity(false);
        mob.setCanPickupItems(false);
        var s = new Swimmer(entity, v, random);
        swimmers.put(entity.getUniqueId(), s);
        grow(s, fresh);
    }

    /** Replacing the modifier keeps country bonuses and never compounds on a reload. */
    private void grow(Swimmer s, boolean fresh) {
        var entity = s.entity;
        s.scale = bodies.size(entity, s.variant);
        for (Attribute key : List.of(Attribute.MAX_HEALTH, Attribute.ATTACK_DAMAGE)) {
            var attribute = entity.getAttribute(key);
            if (attribute == null) continue;
            attribute.removeModifier(growth);
            attribute.addTransientModifier(new AttributeModifier(growth, s.scale - 1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
            if (key == Attribute.MAX_HEALTH) entity.setHealth(fresh ? attribute.getValue() : Math.min(entity.getHealth(), attribute.getValue()));
        }
    }

    void hurt(LivingEntity entity, EntityDamageEvent event) {
        Swimmer s = swimmers.get(entity.getUniqueId());
        if (s == null || s.life.mood.flies()) return;
        var at = entity.getLocation();
        at.getWorld().spawnParticle(Particle.BUBBLE, at, 20, .55, .35, .55, .08);
        at.getWorld().playSound(at, Sound.ENTITY_DOLPHIN_HURT, SoundCategory.NEUTRAL, 1, s.life.whale() ? .5f : 1);
        if (s.life.whale() && !s.nudged && event.getDamageSource().getCausingEntity() instanceof Player sailor && mortal(sailor)) {
            var hull = Hulls.of(sailor);
            if (hull != null && hull.sailing(sailor)) {
                s.lastHurt = s.age;
                s.nudged = true;
                s.provoked = hull.id();
                s.cooldown = 0;
            }
        }
        if (!s.life.mood.hostile()) return;
        if (s.age - s.lastHurt > 80) s.wounds = 0;
        s.lastHurt = s.age;
        s.wounds += event.getFinalDamage();
        var health = entity.getAttribute(Attribute.MAX_HEALTH);
        if (s.life.siege == SeaLife.Siege.MINE || s.wounds < s.life.nerve(s.scale, health == null ? 0 : health.getValue())) return;
        s.wounds = 0;
        Player held = s.act == null || s.act.caught == null ? null : Bukkit.getPlayer(s.act.caught);
        ShipAttacks.stop(s);
        SeaTricks.stop(s);
        s.strike = 0;
        s.flee = s.age + 80;
        s.cooldown = Math.max(s.cooldown, 140);
        s.heading.multiply(-1).setY(-.4);
        splash(at, at.getWorld().getSeaLevel() - .1, s.life);
        if (s.life == SeaLife.ABYSSAL_KRAKEN) SeaTricks.ink(at, held);
    }

    // ---------------------------------------------------------------- encounters

    void encounters(Roster roster, Predicate<Variant> installed) {
        var config = plugin.getConfig();
        if (!config.getBoolean("sea-encounters.enabled", true)) return;
        double chance = config.getDouble("sea-encounters.chance", .35);
        int cap = config.getInt("sea-encounters.nearby-cap", 12);
        for (Player player : Bukkit.getOnlinePlayers()) {
            World world = player.getWorld();
            if (world.getEnvironment() != World.Environment.NORMAL || !Boolean.TRUE.equals(world.getGameRuleValue(GameRules.SPAWN_MOBS))
                    || !mortal(player) || random.nextDouble() >= chance) continue;
            Location at = player.getLocation();
            double surface = world.getSeaLevel() - .1;
            if (!ocean(at) || at.getY() < surface - 12 || at.getY() > surface + 30) continue;
            // Trouble comes now and then, and only the kind that has some business with this player.
            boolean threat = world.getDifficulty() != Difficulty.PEACEFUL && random.nextDouble() < config.getDouble("sea-encounters.threat-chance", .45)
                    && Bukkit.getCurrentTick() - threatened.getOrDefault(player.getUniqueId(), -1_000_000) >= 20 * config.getInt("sea-encounters.threat-rest-seconds", 60)
                    && swimmers.values().stream().filter(s -> s.life.mood.hostile() && s.entity.getWorld() == world
                    && s.entity.getLocation().distanceSquared(at) < 80 * 80).count() < config.getInt("sea-encounters.threat-cap", 5)
                    && wild.test(at);
            // Calm company has its own limit and never keeps trouble away: that one counts above.
            if (!threat && swimmers.values().stream().filter(s -> !s.life.mood.hostile() && s.entity.getWorld() == world
                    && s.entity.getLocation().distanceSquared(at) < 80 * 80).count() >= cap) continue;
            var hull = Hulls.of(player);
            boolean sailing = hull != null, swimming = player.isInWater() && !sailing && !Stables.afloat(player);
            var options = roster.waters(waters(at)).stream().filter(v -> {
                SeaLife life = SeaLife.of(v.slug());
                Mood mood = life.mood;
                if (mood.hostile() != threat || !life.suits(sailing, swimming)) return false;
                return installed.test(v) && (mood != Mood.SOAR || world.isDayTime())
                        && swimmers.values().stream().noneMatch(s -> s.variant == v && s.life.orbit >= 10
                        && s.entity.getWorld() == world && s.entity.getLocation().distanceSquared(at) < 120 * 120);
            }).toList();
            if (options.isEmpty()) continue;
            if (threat) threatened.put(player.getUniqueId(), Bukkit.getCurrentTick());
            arrive(player, Roster.pick(options, random), surface);
        }
    }

    static List<String> waters(Location at) {
        String biome = at.getBlock().getBiome().getKey().getKey();
        var kinds = new ArrayList<>(List.of("open"));
        kinds.add(biome.contains("cold") || biome.contains("frozen") ? "cold" : "warm");
        if (biome.contains("deep")) kinds.add("deep");
        if (at.getWorld().hasStorm() || WorldHooks.storm(at)) kinds.add("storm");
        return kinds;
    }

    private static boolean ocean(Location at) {
        return at.getBlock().getBiome().getKey().getKey().contains("ocean");
    }

    private void arrive(Player player, Variant v, double surface) {
        SeaLife life = SeaLife.of(v.slug());
        Location at = player.getLocation();
        // Prefer the bow so travellers sail toward the encounter.
        double course = Math.toRadians(at.getYaw() + 90) + random.nextDouble(-1.1, 1.1) * (life.siege == SeaLife.Siege.MINE ? .2 : 1);
        Location centre = null;
        for (int tries = 0; tries < 6 && centre == null; tries++) {
            double angle = course + tries * Math.PI / 3, range = random.nextDouble(26, 38);
            var spot = new Location(at.getWorld(), at.getX() + Math.cos(angle) * range, surface - (life.mood.flies() ? life.depth : Math.max(life.depth, life.draft(v.large()))), at.getZ() + Math.sin(angle) * range);
            if (spot.isChunkLoaded() && at.getWorld().getWorldBorder().isInside(spot) && depth(spot, surface, 24) >= life.water) centre = spot;
        }
        if (centre == null) return;
        int count = random.nextInt(life.least, life.most + 1);
        for (int i = 0; i < count; i++) {
            var spot = centre.clone().add(random.nextDouble(-4, 4) * Math.min(1, i), 0, random.nextDouble(-4, 4) * Math.min(1, i));
            if (!spot.isChunkLoaded() || !at.getWorld().getWorldBorder().isInside(spot) || depth(spot, surface, 24) < life.water) continue;
            var adult = guard.spawn(engine, v.id(), spot, MobTags.Origin.VARIANT);
            if (adult == null || !life.whale() || bodies.size(adult, v) < .85 || random.nextInt(3) != 0) continue;
            var beside = spot.clone().add(5, 0, 0);
            if (!beside.isChunkLoaded() || !at.getWorld().getWorldBorder().isInside(beside) || depth(beside, surface, 24) < life.water) continue;
            var calf = guard.spawn(engine, v.id(), beside, MobTags.Origin.VARIANT);
            if (calf == null) continue;
            Swimmer young = swimmers.get(calf.getUniqueId());
            if (young == null) continue;
            young.parent = adult.getUniqueId();
            bodies.calf(calf, v);
            grow(young, true);
        }
    }

    static int depth(Location spot, double surface, int limit) {
        if (!spot.isChunkLoaded()) return 0;
        int depth = 0, y = (int) Math.floor(surface);
        while (depth < limit && wet(spot.getWorld(), spot.getBlockX(), y - depth, spot.getBlockZ())) depth++;
        return depth;
    }

    /** Kelp, seagrass and coral hold water too. */
    private static boolean wet(World world, int x, int y, int z) {
        if (y < world.getMinHeight() || y >= world.getMaxHeight()) return false;
        var fluid = world.getFluidData(x, y, z);
        return fluid.getFluidType() == Fluid.WATER && fluid.isSource() && world.getBlockAt(x, y, z).isPassable();
    }

    // ---------------------------------------------------------------- steering, every second tick

    /** Reject a dry step even between steering ticks, including pushes from ships and knockback. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void carried(EntityTeleportEvent event) {
        var s = swimmers.get(event.getEntity().getUniqueId());
        if (s != null && !s.raiding && s.entity.hasAI() && !s.life.mood.flies() && event.getTo() != null
                && !safe(s, event.getTo(), false)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void step(EntityMoveEvent event) {
        var s = swimmers.get(event.getEntity().getUniqueId());
        if (s == null || s.raiding || s.life.mood.flies() || !s.entity.hasAI()) return;
        // Steering already checked the whole body for this stretch. Here only the swimmer's own column matters.
        Location to = event.getTo();
        double below = to.getWorld().getSeaLevel() - .1 - to.getY();
        if (s.life.safe(below, depth(to, below + to.getY(), Math.max(2, (int) Math.ceil(below + .35))), s.scale, s.airborne, false)) return;
        event.setCancelled(true);
        s.entity.setVelocity(new Vector());
    }

    /** The nearest clear course, so a creature in a narrow bay turns away once instead of shivering on the spot. */
    private static Vector clearWay(Swimmer s, Location at, double reach) {
        Vector flat = s.heading.clone().setY(0);
        if (flat.lengthSquared() < .001) flat = new Vector(1, 0, 0);
        flat.normalize();
        Vector was = s.heading;
        for (int turn : new int[]{35, 70, -35, 105, -70, 140, -105, 180}) {
            Vector way = flat.clone().rotateAroundY(Math.toRadians(turn * s.side));
            s.heading = way;
            if (safe(s, at.clone().add(way.clone().multiply(reach)), false)) {
                s.side = turn < 0 ? -s.side : s.side;
                return way;
            }
        }
        s.heading = was;
        return null;
    }

    private static boolean safe(Swimmer s, Location at, boolean breach) {
        World world = at.getWorld();
        double surface = world.getSeaLevel() - .1, below = surface - at.getY();
        if (!at.isChunkLoaded() || !world.getWorldBorder().isInside(at) || below > 24) return false;
        int need = Math.max(2, (int) Math.ceil(below + .35));
        double room = s.entity.getWidth() * .5;
        boolean blocked = breach && !at.getNearbyEntitiesByType(Shulker.class, room + 1, s.entity.getHeight() + 1, room + 1).isEmpty();
        if (!s.life.safe(below, depth(at, surface, need), s.scale, breach, blocked)) return false;
        int top = (int) Math.floor(Math.max(surface, at.getY() + s.entity.getHeight()));
        for (int y = world.getSeaLevel(); y <= top; y++)
            if (!world.getBlockAt(at.getBlockX(), y, at.getBlockZ()).isPassable()) return false;
        for (int i = 0; i < 4; i++) {
            Location edge = at.clone().add((i & 1) == 0 ? room : -room, 0, i < 2 ? room : -room);
            if (depth(edge, surface, need) < need) return false;
            for (int y = world.getSeaLevel(); y <= top; y++)
                if (!world.getBlockAt(edge.getBlockX(), y, edge.getBlockZ()).isPassable()) return false;
        }
        if (s.life == SeaLife.TIDECOIL_SERPENT) {
            Vector spine = s.heading.clone().setY(0);
            if (spine.lengthSquared() < .001) spine = at.getDirection().setY(0);
            if (spine.lengthSquared() < .001) return false;
            spine.normalize();
            for (double d = -2.4 * s.scale; d < 7.7 * s.scale; d += .8) {
                var joint = at.clone().subtract(spine.clone().multiply(d));
                if (depth(joint, surface, need) < need || !world.getBlockAt(joint.getBlockX(), world.getSeaLevel(), joint.getBlockZ()).isPassable()) return false;
            }
        }
        return true;
    }

    /** Whether a jump at this person comes down in water or on a deck, and not on a beach. */
    static boolean overWater(Player player, Hulls.Hull hull) {
        return hull != null || depth(player.getLocation(), player.getWorld().getSeaLevel() - .1, 2) >= 2;
    }

    /** Open water within a jump, clear of hulls: the last wet spot, or the nearest one around. */
    private static Location waterNear(Swimmer s, Location at) {
        double y = at.getWorld().getSeaLevel() - .15 - s.life.draft(s.scale);
        Location back = s.refuge;
        if (back != null && back.getWorld() == at.getWorld() && back.distanceSquared(at) <= 144) {
            back = back.clone();
            back.setY(y);
            if (safe(s, back, true)) return back;
        }
        for (int reach = 2; reach <= 10; reach += 2) for (int turn = 0; turn < 12; turn++) {
            Location spot = at.clone().add(Math.cos(turn * Math.PI / 6) * reach, 0, Math.sin(turn * Math.PI / 6) * reach);
            spot.setY(y);
            if (safe(s, spot, true)) return spot;
        }
        return null;
    }

    /** Out of its element, a creature jumps back into the water where everyone can see it. */
    private static boolean hop(Swimmer s, Location at) {
        if (s.homing || s.life.size > 2 || s.life.mood.flies()) return false;
        Location back = waterNear(s, at);
        if (back == null || back.distanceSquared(at) < 2) return false;
        ShipAttacks.stop(s);
        SeaTricks.stop(s);
        s.homing = s.raiding = s.airborne = true;
        s.ashore = s.strike = s.airborneTicks = 0;
        s.jump = SeaTricks.leap(at.toVector(), back.toVector().setY(at.getWorld().getSeaLevel() - .5), 10);
        s.entity.setVelocity(s.jump.clone());
        at.getWorld().playSound(at, Sound.ENTITY_COD_FLOP, SoundCategory.HOSTILE, 1, .8f);
        return true;
    }

    /** Settle in the water here, else jump back to it. Only a creature that can't do either is moved to its last wet spot. */
    private static boolean recover(Swimmer s, Location at) {
        Location here = at.clone();
        here.setY(at.getWorld().getSeaLevel() - .15 - s.life.draft(s.scale));
        double above = at.getY() - at.getWorld().getSeaLevel();
        boolean stranded = above > .5 || above > -.5 && s.entity.isOnGround();
        if ((stranded || !safe(s, here, false)) && hop(s, at)) return true;
        s.homing = false;
        s.airborne = s.raiding = false;
        s.ashore = 0;
        s.strike = 0;
        ShipAttacks.stop(s);
        SeaTricks.stop(s);
        s.entity.setVelocity(new Vector());
        Location back = at.clone();
        back.setY(at.getWorld().getSeaLevel() - .15 - s.life.draft(s.scale));
        if (!safe(s, back, false)) back = s.refuge;
        return back != null && back.getWorld() == at.getWorld() && back.distanceSquared(at) <= 144
                && safe(s, back, false) && s.entity.teleport(back);
    }

    private void steer() {
        attacks.prune();
        tricks.prune();
        for (Swimmer s : List.copyOf(swimmers.values())) {
            try {
                if (s.entity.isValid() && (!s.entity.hasAI() || advance(s))) continue;
            } catch (RuntimeException broken) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Removed stranded " + s.variant.slug(), broken);
            }
            swimmers.remove(s.entity.getUniqueId());
            if (s.entity.isValid()) s.entity.remove();
        }
    }

    private boolean advance(Swimmer s) {
        var entity = s.entity;
        Location at = entity.getLocation();
        s.age += 2;
        if (s.life.mood.hostile() && entity.getWorld().getDifficulty() == Difficulty.PEACEFUL) return false;
        if (s.raiding) return raid(s, at);
        if (!s.life.mood.flies()) {
            if (!safe(s, at, s.airborne)) return recover(s, at);
            if (!s.airborne) s.refuge = at;
        }
        if (bodies.arriving(entity)) {
            entity.setVelocity(new Vector());
            return true;
        }
        Player near = nearest(at, s.life == SeaLife.PLUNDER_MACAW ? 130 : 72);
        if (near == null) {
            ShipAttacks.stop(s);
            SeaTricks.stop(s);
            if (s.airborne) return recover(s, at);
            entity.setVelocity(new Vector());
            return s.age <= 100;
        }
        if (s.age > STAY && s.run == null && s.act == null && !s.airborne) {
            // Its time is up. It swims or flies off, and nothing keeps pace with a ship for ever.
            if (near.getLocation().distanceSquared(at) > 40 * 40 || s.age > STAY + 20 * 60) return false;
            s.provoked = null;
            s.flee = s.age + 20;
        }
        if (s.airborne) {
            if ((s.airborneTicks += 2) > 48 || entity.isOnGround()) return recover(s, at);
            fall(s, at, at.getWorld().getSeaLevel() - .1);
        } else move(s, near);
        return true;
    }

    /** Over the rail, one bite on the way, a moment of flapping on deck and back into the water. */
    private boolean raid(Swimmer s, Location at) {
        var entity = s.entity;
        double surface = at.getWorld().getSeaLevel() - .1;
        s.airborneTicks += 2;
        if (s.act != null) {
            Player victim = Bukkit.getPlayer(s.act.victim);
            if (victim != null && victim.getWorld() == at.getWorld() && entity.getBoundingBox().expand(.45).overlaps(victim.getBoundingBox())) {
                bodies.strike(entity);
                tricks.hurt(s, victim, s.life.trick.power);
                SeaTricks.stop(s);
            }
        }
        if (s.ashore > 0 || s.airborneTicks > 6 && entity.isOnGround()) {
            if (s.homing) return recover(s, at);
            if ((s.ashore += 2) > 34) return recover(s, at);
            // Its own arc again, or it would drift up into the air.
            if (entity.isOnGround() && s.jump.getY() <= 0) {
                s.jump = new Vector(random.nextDouble(-.08, .08), .2, random.nextDouble(-.08, .08));
                at.getWorld().playSound(at, Sound.ENTITY_COD_FLOP, SoundCategory.HOSTILE, 1, .8f);
            } else s.jump.setY(s.jump.getY() - .085);
            entity.setVelocity(s.jump.clone());
            return true;
        }
        if (s.airborneTicks > 60) return recover(s, at);
        // Speed read back from the server has already been slowed by the air, so the arc is kept here.
        Vector v = s.jump.setY(s.jump.getY() - .085).clone();
        entity.setVelocity(v);
        if (v.lengthSquared() > .01) face(entity, v.clone().normalize(), 1);
        if (at.getY() <= surface - .3 && v.getY() < 0) {
            splash(at, surface, s.life);
            return recover(s, at);
        }
        return true;
    }

    private void move(Swimmer s, Player near) {
        LivingEntity entity = s.entity;
        SeaLife life = s.life;
        Location at = entity.getLocation();
        World world = at.getWorld();
        double surface = world.getSeaLevel() - .1;
        if (s.cooldown > 0) s.cooldown -= 2;
        if (random.nextInt(140) == 0) world.playSound(at, s.sound, SoundCategory.NEUTRAL, life.size > 2 ? 3 : 1, life.size > 2 ? .45f : 1);
        Hulls.Hull hull = Hulls.of(near);
        double room = entity.getWidth() / 2 + .7;
        if (life.leaps() && s.run == null && s.provoked == null && (s.leap -= 2) <= 0 && at.getY() > surface - life.depth - 2) {
            s.leap = 240 + random.nextInt(500);
            Vector across = s.heading.clone().setY(0);
            if (across.lengthSquared() > .01 && clearLeap(s, at, across.normalize(), hull, room)) {
                s.airborne = true;
                s.airborneTicks = 0;
                entity.setVelocity(across.multiply(life.whale() ? .4 : .55).setY(life.whale() ? 1.15 : life == SeaLife.SUNSCALE_FLYINGFISH ? .5 : .75));
                splash(at, surface, life);
                return;
            }
        }

        Player prey = life.mood.hostile() && s.flee <= s.age ? prey(s, near, hull) : null;
        if (entity instanceof Mob mob && mob.getTarget() != prey) {
            mob.setTarget(prey);
            if (prey != null && mob.getTarget() != prey) prey = null;
        }
        if (s.provoked != null && s.age - s.lastHurt > 160 && s.run == null) s.provoked = null;
        Vector goal = s.fed && s.run == null ? tricks.steer(s, prey, hull, at, surface) : null;
        if (goal == null && !s.raiding) goal = attacks.steer(s, near, hull, at, surface, swimmers.values());
        if (!entity.isValid()) return; // A mine that has just gone off.
        if (goal == null && s.run == null && !s.fed) goal = tricks.steer(s, prey, hull, at, surface);
        if (s.raiding) return;
        boolean charging = goal != null;
        double speed = life.speed(s.scale);
        Location person = near.getLocation();
        if (prey == null || charging) s.strike = 0;
        if (charging) {
            speed = s.run != null && s.run.pace > 0 ? s.run.pace : speed * (life.whale() ? 1.8 : 1.65);
        } else if (s.flee > s.age) {
            goal = at.toVector().multiply(2).subtract(person.toVector()).setY(life.mood.flies() ? surface - life.depth + 10 : surface - 4);
            speed *= 1.4;
        } else if (prey != null && (life.mood == Mood.HUNT || s.strike > 0)) {
            goal = person.toVector().add(new Vector(0, .4, 0));
            speed *= life.mood == Mood.HUNT ? 1.25 : 1.7;
            boolean rail = hull != null && life.mood == Mood.STALK;
            if (rail) goal = hull.beside(at.toVector(), goal, room - .4).setY(surface - life.draft(s.scale));
            if (s.strike > 0 && (s.strike -= 2) == 0) s.cooldown = 60;
            double reach = 1.2 + entity.getWidth() / 2;
            if (rail ? person.getY() <= surface + 1.6 * s.scale && at.distance(person) <= reach + 1.2 * s.scale
                    : entity.getBoundingBox().getCenter().distance(prey.getBoundingBox().getCenter()) < reach + .5) {
                bite(s, prey);
                s.strike = 0;
            }
        } else {
            if (prey != null && s.cooldown <= 0 && s.run == null && life.trick == SeaLife.Trick.NONE) {
                if (life.mood == Mood.STALK && at.distance(person) > 8 && random.nextBoolean()) {
                    bodies.play(entity, "rear");
                    spit(s, prey);
                } else s.strike = 44;
            }
            s.angle += s.side * speed * 2 / (life.orbit + (hull == null ? 0 : hull.length()));
            double wobble = life.orbit * (1 + .25 * Math.sin(s.age * .013 + s.side));
            goal = hull != null ? hull.lane(s.angle, wobble)
                    : person.toVector().add(new Vector(Math.cos(s.angle) * wobble, 0, Math.sin(s.angle) * wobble));
            goal.setY(surface - life.depth + Math.sin(s.age * .03) * Math.min(1.2, Math.abs(life.depth) * .25 + .15));
            if (life.mood == Mood.STALK) goal.setY(surface - life.draft(s.scale));
            Swimmer parent = swimmers.get(s.parent);
            if (parent != null && parent.entity.getWorld() == world) {
                goal = parent.entity.getLocation().toVector().add(new Vector(4 * s.side, -1, 0));
                speed *= 1.6;
            } else if (at.distanceSquared(person) > life.orbit * life.orbit * 4) speed *= 1.6;
        }
        double ceiling = surface - life.draft(s.scale);
        if (!life.mood.flies()) goal.setY(Math.min(goal.getY(), ceiling));
        Vector want = goal.subtract(at.toVector());
        double distance = want.length();
        if (distance > .1) want.normalize();
        avoid(s, at, want, surface);
        if (hull != null && !life.mood.flies() && !charging && at.getY() + entity.getHeight() > hull.keel()) {
            Vector out = hull.clear(at.toVector().add(s.heading.clone().multiply(2)), room);
            if (out != null) want.multiply(.4).add(out.multiply(1.4));
        }
        double turn = charging ? .62 : prey != null && life == SeaLife.NEEDLE_BARRACUDA ? .45 : .14;
        s.heading.multiply(1 - turn).add(want.multiply(turn));
        if (s.heading.lengthSquared() < .02) s.heading = new Vector(Math.cos(s.angle), 0, Math.sin(s.angle));
        s.heading.normalize();
        // Something holding a hull keeps facing it, so its arms stay over the rail.
        if (s.run != null && s.run.hold > 0 && hull != null && life.siege == SeaLife.Siege.GRIP) {
            Vector in = hull.middle().subtract(at.toVector()).setY(0);
            if (in.lengthSquared() > .01) s.heading = in.normalize();
        }
        Vector velocity = s.heading.clone().multiply(charging ? Math.min(speed, distance * .5) : speed);
        if (!life.mood.flies()) {
            velocity.setY(Math.min(velocity.getY(), (ceiling - at.getY()) * .5));
            if (!safe(s, at.clone().add(velocity.clone().multiply(2)), false)) {
                Vector way = clearWay(s, at, 1.2);
                if (way == null) velocity.zero();
                else velocity = way.clone().multiply(speed * .6).setY(Math.min(0, velocity.getY()));
            }
        }
        entity.setVelocity(velocity);
        face(entity, s.heading, life.mood == Mood.DRIFT || life.mood == Mood.STALK || life.upright() ? 0 : 1);

        if (life.mood == Mood.DRIFT && world.getDifficulty() != Difficulty.PEACEFUL && s.cooldown <= 0) {
            for (Player swimmer : at.getNearbyPlayers(1.6 + entity.getWidth() / 2)) if (mortal(swimmer) && swimmer.isInWater()) bite(s, swimmer);
        }
        if (s.variant.trait().equals("fortune") && s.age % 100 < 2) {
            for (Player sailor : at.getNearbyPlayers(24))
                sailor.addPotionEffect(new PotionEffect(PotionEffectType.LUCK, 600, 0, true, false, true));
        }
        if (life.mood == Mood.HUNT && Math.abs(at.getY() - surface) < 1.6 && s.age % 6 == 0)
            world.spawnParticle(Particle.SPLASH, at.getX(), surface + .1, at.getZ(), 4, .3, .02, .3, 0);
    }

    private static boolean clearLeap(Swimmer s, Location at, Vector across, Hulls.Hull hull, double room) {
        for (int d = 0; d <= 14; d++) {
            var point = at.clone().add(across.clone().multiply(d));
            if (hull != null && hull.clear(point.toVector(), room) != null || !safe(s, point, true)) return false;
            for (int y = 0; y < 8; y++)
                if (!at.getWorld().getBlockAt(point.getBlockX(), at.getWorld().getSeaLevel() + y, point.getBlockZ()).isPassable()) return false;
        }
        return true;
    }

    /** Ballistic half of a leap, with the nose following the arc. */
    private void fall(Swimmer s, Location at, double surface) {
        Vector v = s.entity.getVelocity();
        v.setY(v.getY() - .085);
        s.entity.setVelocity(v);
        if (v.lengthSquared() > .01) face(s.entity, v.clone().normalize(), 1);
        if (at.getY() <= surface - s.life.draft(s.scale) && v.getY() < 0) {
            s.airborne = false;
            s.entity.setVelocity(new Vector());
            s.heading = v.lengthSquared() > .01 ? v.clone().normalize() : s.heading;
            splash(at, surface, s.life);
        }
    }

    private static void splash(Location at, double surface, SeaLife life) {
        double r = life.size * .7;
        at.getWorld().spawnParticle(Particle.SPLASH, at.getX(), surface + .3, at.getZ(), (int) (60 * life.size), r, .2, r, .2);
        at.getWorld().spawnParticle(Particle.BUBBLE_POP, at.getX(), surface + .2, at.getZ(), (int) (20 * life.size), r, .1, r, .05);
        at.getWorld().playSound(at, life.size > 2 ? Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED : Sound.ENTITY_DOLPHIN_SPLASH,
                SoundCategory.NEUTRAL, life.size > 2 ? 2.5f : .8f, life.size > 2 ? .6f : 1);
    }

    /** Turn away from shores and the seabed. Birds rise over obstacles. */
    private static void avoid(Swimmer s, Location at, Vector want, double surface) {
        Vector ahead = s.heading.clone().setY(0);
        if (ahead.lengthSquared() < .01) return;
        ahead.normalize();
        double look = 3 + s.entity.getWidth() * 1.5;
        var front = at.clone().add(ahead.clone().multiply(look));
        if (!front.isChunkLoaded()) return;
        if (s.life.mood.flies()) {
            if (!front.getBlock().isPassable()) want.setY(1);
            return;
        }
        front.setY(Math.min(front.getY() + .5, surface - .5));
        if (!wet(front.getWorld(), front.getBlockX(), front.getBlockY(), front.getBlockZ())) {
            Vector turn = new Vector(-ahead.getZ() * s.side, 0, ahead.getX() * s.side);
            want.multiply(.15).add(turn).subtract(ahead.multiply(.4));
        }
        if (at.clone().subtract(0, 1.2, 0).getBlock().getType().isSolid()) want.setY(Math.max(want.getY(), .5));
    }

    private static void face(LivingEntity entity, Vector way, double tilt) {
        float yaw = (float) Math.toDegrees(Math.atan2(-way.getX(), way.getZ()));
        float pitch = (float) (-Math.toDegrees(Math.asin(Math.clamp(way.getY(), -1, 1))) * tilt);
        entity.setRotation(yaw, pitch);
        entity.setBodyYaw(yaw);
    }

    private Player prey(Swimmer s, Player near, Hulls.Hull hull) {
        if (!mortal(near) || near.getWorld().getDifficulty() == Difficulty.PEACEFUL) return null;
        double range = near.getLocation().distance(s.entity.getLocation());
        return switch (s.life.mood) {
            case HUNT -> near.isInWater() && !Stables.afloat(near) && range < 22 && s.cooldown <= 0 ? near : null;
            case STALK -> range < 24 && (near.isInWater() || hull != null && hull.sailing(near)
                    && near.getY() <= near.getWorld().getSeaLevel() + 5) ? near : null;
            case SWOOP -> range < 26 && near.getLocation().getBlock().getLightFromSky() > 10 ? near : null;
            case PROWL, HOVER -> (s.life.trick != SeaLife.Trick.LEAP || overWater(near, hull)) && SeaTricks.reachable(s.life.trick, range, near.isInWater() && !Stables.afloat(near),
                    near.getY() - near.getWorld().getSeaLevel()) ? near : null;
            default -> null;
        };
    }

    private void bite(Swimmer s, Player player) {
        if (s.life == SeaLife.TIDECOIL_SERPENT) bodies.play(s.entity, "rear");
        else bodies.strike(s.entity);
        var power = s.entity.getAttribute(Attribute.ATTACK_DAMAGE);
        player.damage(power == null ? 3 * s.scale : power.getValue(), s.entity);
        s.cooldown = switch (s.life.mood) { case HUNT -> s.life.pause(); case STALK -> 110; case SWOOP -> 130; default -> 50; };
        // Peel away after the hit.
        s.angle = Math.atan2(s.heading.getZ(), s.heading.getX());
    }

    static void spit(Swimmer s, Player player) {
        if (player.getY() > player.getWorld().getSeaLevel() + 5 || !s.entity.hasLineOfSight(player)) return;
        s.cooldown = 70;
        Location mouth = s.entity.getLocation().add(s.heading.clone().setY(0).multiply(1.8 * s.scale)).add(0, 1.6 * s.scale, 0);
        if (!mouth.isChunkLoaded() || !mouth.getBlock().isPassable()) return;
        Vector aim = player.getEyeLocation().toVector().subtract(mouth.toVector());
        if (aim.lengthSquared() < .01) return;
        double lift = aim.length() * .012;
        Throws.launch(s.entity, mouth, aim.normalize().multiply(1.15).add(new Vector(0, lift, 0)), new ItemStack(Material.PRISMARINE_SHARD));
        mouth.getWorld().playSound(mouth, Sound.ENTITY_LLAMA_SPIT, SoundCategory.HOSTILE, 1.6f, .6f);
    }

    private static Player nearest(Location at, double range) {
        Player best = null;
        double closest = range * range;
        for (Player player : at.getWorld().getPlayers()) {
            if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR) continue;
            double d = player.getLocation().distanceSquared(at);
            if (d < closest) {
                closest = d;
                best = player;
            }
        }
        return best;
    }

    static boolean mortal(Player player) {
        return !player.isDead() && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE);
    }

    void stop() {
        swimmers.values().forEach(s -> s.entity.remove());
        swimmers.clear();
        threatened.clear();
    }
}
