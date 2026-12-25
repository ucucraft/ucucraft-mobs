package net.ucucraft.mobs.variant;

import net.ucucraft.mobs.pirate.Hulls.Hull;
import net.ucucraft.mobs.variant.Voyages.Swimmer;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.*;

/** One warning per run, one damage clock per hull, even for a whole school. */
final class ShipAttacks {
    private static final int WARNING = 26, REST = 80;
    private final JavaPlugin plugin;
    private final Bodies bodies;
    private final Map<UUID, Integer> hits = new HashMap<>();

    static final class Run {
        final UUID ship;
        final int start;
        Vector mark, way;
        /** Blocks a tick the hull moves, for a rammer that has to meet it, and the speed that brings it there in time. */
        Vector drift = new Vector();
        double pace;
        int hold;

        Run(UUID ship, int start, Vector mark) {
            this.ship = ship;
            this.start = start;
            this.mark = mark;
        }
    }

    ShipAttacks(JavaPlugin plugin, Bodies bodies) {
        this.plugin = plugin;
        this.bodies = bodies;
    }

    static double damage(double hp, double max, double share, double floor, double spare, double scale) {
        double leave = Math.max(1, max * Math.clamp(spare, 0, 1));
        double amount = Math.min(hp - leave, Math.max(floor, max * share * scale));
        return Double.isFinite(amount) ? Math.max(0, amount) : 0;
    }

    static boolean ready(int elapsed, int sinceHit, double distance, double reach) {
        return ready(WARNING, elapsed, sinceHit, distance, reach);
    }

    static boolean ready(int warning, int elapsed, int sinceHit, double distance, double reach) {
        return elapsed >= warning && sinceHit >= REST && distance <= reach;
    }

    void prune() { hits.values().removeIf(t -> Bukkit.getCurrentTick() - t >= REST); }

    /** What one blow takes from this hull now, or 0 when it is already as low as sea life may bring it. */
    double blow(Hull hull, double power, double scale) {
        var config = plugin.getConfig();
        return damage(hull.health(), hull.maximum(), config.getDouble("sea-encounters.damage-share", .05) * power,
                config.getDouble("sea-encounters.damage-floor", 3) * power, config.getDouble("sea-encounters.spare-below", .35), scale);
    }

    /** One damage clock per hull, whoever strikes. */
    boolean strike(Swimmer s, Hull hull, double power) {
        int now = Bukkit.getCurrentTick();
        if (now - hits.getOrDefault(hull.id(), now - REST) < REST) return false;
        double amount = blow(hull, power, s.scale);
        if (amount <= .001 || !hull.strike(s.entity, amount)) return false;
        hits.put(hull.id(), now);
        return true;
    }

    boolean allowed(Hull hull, Player sailor) {
        return hull != null && plugin.getConfig().getBoolean("sea-encounters.ship-attacks", true) && Voyages.mortal(sailor)
                && sailor.getWorld().getDifficulty() != Difficulty.PEACEFUL && hull.sailing(sailor);
    }

    /** A ship can turn out of the marked water. An angler that gets a grip moves with the keel. */
    Vector steer(Swimmer s, Player sailor, Hull hull, Location at, double surface, Collection<Swimmer> school) {
        var life = s.life;
        var siege = life.siege;
        if (siege == SeaLife.Siege.NONE) return null;
        boolean whale = life.whale(), serpent = siege == SeaLife.Siege.COIL, latch = siege.below();
        if (s.run == null && (s.cooldown > 0 || s.strike > 0 || s.act != null || whale && s.provoked == null)) return null;
        // A held ship may be stopped dead, which is no reason to let go of it.
        boolean held = s.run != null && s.run.hold > 0 && hull != null && siege.hold > 0;
        if (!allowed(hull, sailor) && !(held && Voyages.mortal(sailor))
                || whale && !hull.id().equals(s.provoked) || s.run != null && !hull.id().equals(s.run.ship)) return stop(s);
        Vector mid = hull.middle();
        if (Voyages.depth(mid.toLocation(at.getWorld()), surface, 8) < 8) return stop(s);
        if (siege == SeaLife.Siege.LOB) return lob(s, hull, at, surface, mid);
        if (siege == SeaLife.Siege.MINE) return mine(s, hull, at, surface, mid);
        if (siege == SeaLife.Siege.WHIRL) return whirl(s, hull, at, surface, mid, school);
        boolean harmless = siege.power == 0;
        if (!harmless && blow(hull, siege.power, s.scale) <= .001 && !held) return stop(s);
        double room = s.entity.getWidth() / 2 + .22;
        double along = siege == SeaLife.Siege.RAKE ? s.run != null && s.run.hold > 0 ? 1 - 2. * (s.run.hold - s.age) / siege.hold : -.9 : 0;
        Vector point = latch ? mid.clone().setY(Math.min(hull.keel(), surface - 1) - s.entity.getHeight())
                : (siege == SeaLife.Siege.RAKE ? hull.rail(at.toVector(), along, room) : hull.beside(at.toVector(), mid, room)).setY(surface - s.life.draft(s.scale));
        int now = Bukkit.getCurrentTick(), since = now - hits.getOrDefault(hull.id(), now - REST);
        if (s.run == null) {
            if (since < REST || point.distanceSquared(at.toVector()) > (whale || siege == SeaLife.Siege.RAM ? 900 : 400) || crowded(school, hull)) return null;
            s.run = new Run(hull.id(), s.age, point.clone());
            at.getWorld().playSound(point.clone().setY(surface).toLocation(at.getWorld()), warning(s), SoundCategory.HOSTILE, 2.4f, serpent ? .65f : .85f);
        }
        Run run = s.run;
        int elapsed = s.age - run.start;
        double gap = point.distance(at.toVector()), reach = Math.max(1, s.scale * (serpent ? 1.65 : 1.3));
        if (run.hold > 0) {
            if (s.age >= run.hold || latch && gap > reach + 1.5 || !latch && siege.hold > 0 && gap > reach + 5) return stop(s);
            if (since >= 2) hull.drag(siege.hold > 0 ? siege.drag : .88);
            if (s.age % 6 == 0) grind(s, at, point, surface);
            if (life == SeaLife.ABYSSAL_KRAKEN && (s.age - run.start) % 32 == 0) bodies.play(s.entity, "grip");
            if (siege == SeaLife.Siege.BORE && since >= REST && strike(s, hull, siege.power)) crack(at, point, surface);
            return siege.hold > 0 ? point : null;
        }
        // Track the hull during the approach, then commit to the last patch of foam. What hunts well aims ahead of
        // the ship, so a steady course is hit and a turn is missed. What takes hold just swims after it.
        boolean ram = siege == SeaLife.Siege.RAM;
        Vector spot = ram ? mid : point;
        Vector drift = run.way == null ? new Vector() : spot.clone().subtract(run.way).multiply(.5).setY(0);
        run.way = spot.clone();
        if (ram && elapsed < aim(siege)) {
            // A run-up beside a ship under full sail needs more than cruising speed.
            run.drift.multiply(.6).add(drift.clone().multiply(.4));
            run.pace = Math.clamp(run.drift.length() * 1.7, life.speed(s.scale) * 1.65, .85);
        }
        // A rammer picks its line early, so there is time to see it come and put the helm over.
        if (elapsed < aim(siege) || life.clings()) run.mark = point.clone();
        else if (elapsed < aim(siege) + 2 && ram) {
            double ticks = meeting(at.toVector(), point, run.drift, run.pace, siege.warning - elapsed);
            run.mark = point.clone().add(run.drift.clone().multiply(ticks));
            run.pace = Math.max(.25, run.mark.distance(at.toVector()) / (ticks - 3));
        }
        else if (elapsed < siege.warning - 2 && life.leads() && drift.lengthSquared() < 1)
            run.mark = point.clone().add(drift.multiply(Math.min(40, 4 + gap / (life.speed(s.scale) * 1.5))));
        if (elapsed > (whale ? 100 : 44 + siege.warning) || since < REST || run.mark.distanceSquared(point) > (life.leads() ? 400 : 64)) return stop(s);
        if (elapsed <= siege.warning && s.age % 4 == 0) {
            wake(at, run.mark, surface, latch ? Particle.BUBBLE_COLUMN_UP : serpent ? Particle.FISHING : Particle.SPLASH);
            if (!latch) wake(at, at.toVector(), surface, s.variant.trait().equals("frost") ? Particle.SNOWFLAKE : Particle.SPLASH);
        }
        if (elapsed == Math.max(0, siege.warning - (serpent ? 10 : 18)) / 2 * 2 && !whale) bodies.play(s.entity, "rear");
        if (ready(siege.warning, elapsed, since, gap, reach)) {
            if (whale) {
                hull.drag(.65);
                s.provoked = null;
                hits.put(hull.id(), now);
            } else if (!harmless && !strike(s, hull, siege.power)) return stop(s);
            at.getWorld().playSound(at, harmless ? Sound.BLOCK_WET_GRASS_BREAK : Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, SoundCategory.HOSTILE, 2.5f, .65f);
            wake(at, point, surface, Particle.SPLASH);
            if (siege == SeaLife.Siege.RAM) {
                hull.drag(siege.drag);
                crack(at, point, surface);
            }
            if (!serpent && !whale) bodies.strike(s.entity);
            if (serpent) Voyages.spit(s, sailor);
            if (siege.hold > 0 || life == SeaLife.FROSTFIN_SHARK) {
                run.hold = s.age + Math.max(36, siege.hold);
                return point;
            }
            return stop(s);
        }
        // Rise from below, curl along the rail, take a run-up, or turn a fin in from the circling lane.
        if (elapsed < siege.warning && latch) return point.clone().setY(point.getY() - 4 * (1 - elapsed / (double) siege.warning));
        if (elapsed < 16 && serpent) return hull.beside(at.toVector(), mid, room + 3).setY(point.getY());
        if (ram && elapsed < aim(siege)) return hull.beside(at.toVector(), mid, room + 10).setY(point.getY()).add(run.drift.clone().multiply(12));
        return run.mark.clone();
    }

    /** Ticks into the run at which a rammer stops following the ship and holds its line. */
    private static int aim(SeaLife.Siege siege) { return siege == SeaLife.Siege.RAM ? siege.warning / 3 / 2 * 2 : siege.warning - 4; }

    /** Ticks until something this fast meets a point that keeps its course, from the least to fifty. */
    static double meeting(Vector from, Vector point, Vector drift, double speed, int least) {
        double ticks = least;
        for (int i = 0; i < 6; i++) ticks = Math.clamp(point.clone().add(drift.clone().multiply(ticks)).distance(from) / speed, least, 50);
        return ticks;
    }

    private static boolean crowded(Collection<Swimmer> school, Hull hull) {
        return school.stream().filter(other -> other.run != null && other.life.siege != SeaLife.Siege.MINE && other.run.ship.equals(hull.id())).count() >= 2;
    }

    private static Sound warning(Swimmer s) {
        return switch (s.life.siege) {
            case LATCH, CLAMP -> Sound.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_INSIDE;
            case BORE -> Sound.BLOCK_GRINDSTONE_USE;
            case COIL, GRIP -> Sound.ENTITY_ELDER_GUARDIAN_CURSE;
            case NUDGE -> Sound.ENTITY_DOLPHIN_AMBIENT_WATER;
            case RAM -> s.life == SeaLife.HOLLOW_FIGUREHEAD ? Sound.ENTITY_GHAST_WARN : s.life == SeaLife.ANVILHEAD_SHARK ? Sound.BLOCK_ANVIL_LAND : Sound.ENTITY_DOLPHIN_ATTACK;
            case SNARE -> Sound.BLOCK_WET_GRASS_PLACE;
            default -> Sound.ENTITY_DOLPHIN_ATTACK;
        };
    }

    /** A shot on marked water. It leads the ship by half, so one that holds its course at speed or turns gets away. */
    private Vector lob(Swimmer s, Hull hull, Location at, double surface, Vector mid) {
        World world = at.getWorld();
        double range = mid.distance(at.toVector());
        if (s.run == null) {
            int now = Bukkit.getCurrentTick();
            if (now - hits.getOrDefault(hull.id(), now - REST) < REST || range < hull.length() + 4 || range > hull.length() + 24 || blow(hull, 1, s.scale) <= .001) return null;
            s.run = new Run(hull.id(), s.age, mid.clone());
            bodies.play(s.entity, "rear");
            world.playSound(at, Sound.ENTITY_TNT_PRIMED, SoundCategory.HOSTILE, 2.4f, .6f);
        }
        Run run = s.run;
        int elapsed = s.age - run.start;
        if (elapsed == 2) run.way = mid.clone();
        if (elapsed == WARNING) {
            if (run.way != null) run.mark = mid.clone().add(mid.clone().subtract(run.way).multiply(.5 * FLIGHT / (WARNING - 2.)));
            run.mark.setY(surface);
            boolean fire = s.variant.trait().equals("ember");
            bodies.strike(s.entity);
            Location mouth = at.clone().add(0, 1.6 * s.scale, 0);
            Throws.launch(s.entity, mouth, arc(mouth.toVector(), run.mark.clone().add(new Vector(0, 1, 0)), FLIGHT), new org.bukkit.inventory.ItemStack(fire ? Material.MAGMA_BLOCK : Material.HEART_OF_THE_SEA))
                    .addScoreboardTag(Throws.SHOW);
            world.playSound(at, fire ? Sound.ENTITY_BLAZE_SHOOT : Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 2, 1.4f);
        }
        if (elapsed > WARNING && s.age % 4 == 0) ring(world, run.mark, surface, 2.6, s.variant.trait().equals("ember") ? Particle.FLAME : Particle.SPLASH, 18);
        if (elapsed >= WARNING + FLIGHT) {
            wake(at, run.mark, surface, Particle.EXPLOSION);
            world.playSound(run.mark.toLocation(world), Sound.ENTITY_GENERIC_SPLASH, SoundCategory.HOSTILE, 2.5f, .7f);
            if (hull.clear(run.mark, 1) != null) strike(s, hull, 1);
            return stop(s);
        }
        return hover(at, mid);
    }

    /** A step toward the ship, small enough to turn the head and stay in place. */
    private static Vector hover(Location at, Vector mid) {
        Vector way = mid.clone().subtract(at.toVector()).setY(0);
        return at.toVector().add(way.lengthSquared() < .01 ? way : way.normalize().multiply(.12));
    }

    /** Velocity that brings a thrown item to a spot in the given number of ticks: gravity .03 and drag .99 a tick. */
    static Vector arc(Vector from, Vector to, int ticks) {
        double carry = 0, fall = 0, speed = 1, drop = 0;
        for (int i = 0; i < ticks; i++) {
            carry += speed;
            fall += drop;
            speed *= .99;
            drop = drop * .99 + .03;
        }
        Vector way = to.clone().subtract(from);
        return new Vector(way.getX() / carry, (way.getY() + fall) / carry, way.getZ() / carry);
    }

    /** Drifts toward the ship at walking pace, so there is time to steer round it or to shoot it. */
    private Vector mine(Swimmer s, Hull hull, Location at, double surface, Vector mid) {
        World world = at.getWorld();
        if (s.run == null) {
            if (hull.clear(at.toVector(), 2.2) == null) return mid.distanceSquared(at.toVector()) < 40 * 40 ? mid.clone().setY(surface - s.life.draft(s.scale)) : at.toVector();
            s.run = new Run(hull.id(), s.age, at.toVector());
            bodies.play(s.entity, "swell");
            world.playSound(at, Sound.ENTITY_CREEPER_PRIMED, SoundCategory.HOSTILE, 2.4f, .7f);
        }
        int elapsed = s.age - s.run.start;
        if (elapsed % 4 == 0) world.spawnParticle(Particle.FLAME, at.getX(), surface + .8, at.getZ(), 6, .3, .2, .3, .02);
        if (elapsed < s.life.siege.warning) return at.toVector();
        if (hull.clear(at.toVector(), 3.2) != null && strike(s, hull, s.life.siege.power)) hull.drag(s.life.siege.drag);
        world.spawnParticle(Particle.EXPLOSION, at, 3, .6, .4, .6, 0);
        world.spawnParticle(Particle.SPLASH, at.getX(), surface + .2, at.getZ(), 120, 1.2, .4, 1.2, .3);
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 2.5f, .9f);
        s.entity.remove();
        return at.toVector();
    }

    private Vector whirl(Swimmer s, Hull hull, Location at, double surface, Vector mid, Collection<Swimmer> school) {
        World world = at.getWorld();
        var siege = s.life.siege;
        if (s.run == null) {
            if (mid.distanceSquared(at.toVector()) > 400 || crowded(school, hull)) return null;
            s.run = new Run(hull.id(), s.age, mid.clone().setY(surface));
            world.playSound(mid.toLocation(world), Sound.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, SoundCategory.HOSTILE, 3, .5f);
        }
        Run run = s.run;
        int elapsed = s.age - run.start;
        // It opens where the ship will be when the water starts to pull.
        if (elapsed == 2) run.way = mid.clone();
        if (elapsed == 6) run.mark.add(mid.clone().subtract(run.way).setY(0).multiply(siege.warning / 4.));
        if (elapsed <= 6) return at.toVector();
        double off = mid.clone().setY(surface).distance(run.mark);
        if (elapsed % 32 == 0) bodies.play(s.entity, "rear");
        if (elapsed % 4 == 0) {
            // White arms and a dark eye: blue splashes alone are lost on blue water.
            double turn = elapsed * .16;
            for (double r = 1.5; r <= WHIRL; r += .75) for (int arm = 0; arm < 3; arm++) {
                double a = turn - r * .5 + arm * 2.094, x = run.mark.getX() + Math.cos(a) * r, z = run.mark.getZ() + Math.sin(a) * r;
                world.spawnParticle(Particle.DUST, x, surface + .25, z, 2, .12, .03, .12, 0, FOAM, true);
                if (r % 1.5 < .1) world.spawnParticle(Particle.SPLASH, x, surface + .2, z, 3, .15, .02, .15, 0, null, true);
            }
            world.spawnParticle(Particle.DUST, run.mark.getX(), surface + .2, run.mark.getZ(), 14, .6, .02, .6, 0, EYE, true);
        }
        if (elapsed % 24 == 0) world.playSound(run.mark.toLocation(world), Sound.BLOCK_BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundCategory.HOSTILE, 2, .6f);
        if (off > WHIRL + (elapsed < siege.warning ? 14 : 6)) return stop(s);
        // Dropping the sails inside does not calm it.
        run.hold = elapsed >= siege.warning && off < WHIRL ? s.age + 4 : 0;
        if (run.hold > 0) hull.drag(siege.drag);
        if (elapsed >= siege.warning + siege.hold) {
            if (off < WHIRL && strike(s, hull, siege.power)) crack(at, mid, surface);
            return stop(s);
        }
        return run.mark.clone().setY(surface - s.life.depth);
    }

    private static final int FLIGHT = 34;
    private static final double WHIRL = 7;
    private static final Particle.DustOptions FOAM = new Particle.DustOptions(Color.fromRGB(236, 248, 252), 2.6f),
            EYE = new Particle.DustOptions(Color.fromRGB(12, 38, 58), 3.2f);

    static void ring(World world, Vector mark, double y, double radius, Particle kind, int points) {
        for (int i = 0; i < points; i++) {
            double a = 2 * Math.PI * i / points;
            world.spawnParticle(kind, mark.getX() + Math.cos(a) * radius, y + .15, mark.getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    /** Splinters, for looks only. No block is ever touched. */
    private static void crack(Location at, Vector point, double surface) {
        World world = at.getWorld();
        world.spawnParticle(Particle.BLOCK, point.getX(), surface + .4, point.getZ(), 40, .8, .4, .8, .1, Material.SPRUCE_PLANKS.createBlockData());
        world.playSound(point.toLocation(world), Sound.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR, SoundCategory.HOSTILE, 1.6f, .7f);
    }

    private static void grind(Swimmer s, Location at, Vector point, double surface) {
        World world = at.getWorld();
        switch (s.life.siege) {
            case BORE, RAKE -> {
                world.spawnParticle(Particle.BLOCK, point.getX(), surface + .3, point.getZ(), 10, .5, .2, .5, .05, Material.SPRUCE_PLANKS.createBlockData());
                if (s.age % 18 == 0) world.playSound(at, Sound.BLOCK_GRINDSTONE_USE, SoundCategory.HOSTILE, 1.4f, .6f);
            }
            case SNARE -> wake(at, point, surface, Particle.FALLING_SPORE_BLOSSOM);
            case BITE, NUDGE -> wake(at, point, surface, Particle.SNOWFLAKE);
            case CLAMP, GRIP -> {
                wake(at, point, surface, Particle.SPLASH);
                if (s.age % 24 == 0) world.playSound(at, Sound.BLOCK_CHAIN_PLACE, SoundCategory.HOSTILE, 1.4f, .5f);
            }
            default -> wake(at, point, surface, Particle.BUBBLE_COLUMN_UP);
        }
    }

    private static void wake(Location at, Vector point, double surface, Particle kind) {
        // Since 26.4 a rising bubble needs a number with it. Without one the call throws.
        boolean rising = kind == Particle.BUBBLE_COLUMN_UP;
        at.getWorld().spawnParticle(kind, point.getX(), surface + (rising ? -.4 : .12),
                point.getZ(), 22, .6, .12, .6, .06, rising ? 1f : null);
    }

    static Vector stop(Swimmer s) {
        if (s.run != null) {
            s.run = null;
            s.cooldown = 120;
            s.fed = s.life.trick != SeaLife.Trick.NONE;
            s.angle += Math.PI;
        }
        return null;
    }
}
