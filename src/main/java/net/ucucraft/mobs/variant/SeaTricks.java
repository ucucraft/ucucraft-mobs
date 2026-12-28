package net.ucucraft.mobs.variant;

import net.ucucraft.mobs.pirate.Hulls.Hull;
import net.ucucraft.mobs.variant.SeaLife.Trick;
import net.ucucraft.mobs.variant.Voyages.Swimmer;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.entity.Shulker;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * What sea creatures do to people. Every trick shows itself first and can be dodged, blocked or broken off.
 * One person faces one trick at a time, however many creatures are about.
 */
final class SeaTricks {
    private static final int BREATHER = 34, PATIENCE = 120, DASH = 36, DIVE = 64, TUNE = 60, HAUL = 90;
    private final Bodies bodies;
    private final ShipAttacks ships;
    /** Until which tick somebody has had enough. */
    private final Map<UUID, Integer> busy = new HashMap<>();

    static final class Act {
        final UUID victim;
        final int start;
        Vector mark, way;
        /** Middle of the ship under the victim at the last step, so that a mark on deck sails along. */
        Vector mid;
        boolean landed;
        /** Age at which it took hold, or 0. */
        int held;
        /** Whoever a slam caught, who need not be the one it aimed at. */
        UUID caught;

        Act(UUID victim, int start) {
            this.victim = victim;
            this.start = start;
        }
    }

    SeaTricks(Bodies bodies, ShipAttacks ships) {
        this.bodies = bodies;
        this.ships = ships;
    }

    static boolean reachable(Trick trick, double distance, boolean swimming, double aboveSurface) {
        if (trick == Trick.NONE || distance > trick.range || trick.wet && !swimming) return false;
        return trick == Trick.BOLT ? aboveSurface < 12 : aboveSurface <= 5.5;
    }

    void prune() {
        int now = Bukkit.getCurrentTick();
        busy.values().removeIf(t -> t < now);
    }

    /** Break off, for instance after a good hit. */
    static void stop(Swimmer s) {
        if (s.act == null) return;
        s.act = null;
        s.fed = false;
        s.eager = 0;
        s.cooldown = Math.max(s.cooldown, s.life.trick.rest);
        s.angle += Math.PI / 2;
    }

    /** Where to go next, or null to keep circling. */
    Vector steer(Swimmer s, Player prey, Hull hull, Location at, double surface) {
        Trick trick = s.life.trick;
        if (trick == Trick.NONE || s.run != null) return null;
        if (s.act != null) {
            Player victim = Bukkit.getPlayer(s.act.victim);
            if (victim == null || victim.getWorld() != at.getWorld() || !Voyages.mortal(victim) || s.flee > s.age) {
                stop(s);
                return null;
            }
            return play(s, trick, victim, hull, at, surface);
        }
        if (prey == null || s.cooldown > 0) {
            s.eager = 0;
            return null;
        }
        Vector person = prey.getLocation().toVector();
        double gap = person.clone().setY(at.getY()).distance(at.toVector());
        int now = Bukkit.getCurrentTick();
        if (gap > trick.close * Math.max(.8, s.scale)) {
            // Come closer, but not for ever.
            if ((s.eager += 2) > PATIENCE) {
                s.eager = 0;
                s.fed = false;
                s.cooldown = trick.rest / 2;
                return null;
            }
            if (s.life.mood.flies()) return person.setY(surface - s.life.depth);
            Vector spot = hull == null ? person : hull.beside(at.toVector(), person, s.entity.getWidth() / 2 + .6);
            return spot.setY(Math.min(surface - s.life.draft(s.scale), prey.isInWater() ? prey.getY() : surface));
        }
        if (busy.getOrDefault(prey.getUniqueId(), 0) >= now || !trick.wet && !s.entity.hasLineOfSight(prey)) return null;
        busy.put(prey.getUniqueId(), now + trick.lands + BREATHER);
        s.eager = 0;
        s.act = new Act(prey.getUniqueId(), s.age);
        s.act.mark = person;
        begin(s, trick, at);
        return at.toVector();
    }

    private void begin(Swimmer s, Trick trick, Location at) {
        bodies.play(s.entity, trick == Trick.BOLT || trick == Trick.CINDER || trick == Trick.JET ? "attack" : "rear");
        Sound sound = switch (trick) {
            case GRAB -> Sound.ENTITY_SQUID_SQUIRT;
            case SHOCK -> Sound.ENTITY_GUARDIAN_ATTACK;
            case JET -> Sound.ITEM_BUCKET_FILL;
            case SONG -> Sound.BLOCK_AMETHYST_BLOCK_RESONATE;
            case QUILLS -> Sound.ENTITY_PUFFER_FISH_BLOW_UP;
            case LEAP -> Sound.ENTITY_DOLPHIN_JUMP;
            case SLAM -> Sound.ENTITY_ELDER_GUARDIAN_AMBIENT;
            case LANCE -> Sound.ITEM_TRIDENT_RIPTIDE_1;
            case REACH -> Sound.ENTITY_RAVAGER_ROAR;
            case SCREAM -> Sound.ENTITY_GHAST_WARN;
            case BOLT -> Sound.ITEM_TRIDENT_THUNDER;
            default -> Sound.ITEM_FIRECHARGE_USE;
        };
        at.getWorld().playSound(at, sound, SoundCategory.HOSTILE, 2, trick == Trick.SLAM || trick == Trick.REACH ? .7f : 1);
    }

    private Vector play(Swimmer s, Trick trick, Player victim, Hull hull, Location at, double surface) {
        var act = s.act;
        World world = at.getWorld();
        int t = s.age - act.start;
        Vector person = victim.getLocation().toVector();
        boolean lands = !act.landed && t >= trick.lands;
        if (lands) act.landed = true;
        // Follow the target while winding up, then commit to that spot of the deck or the water.
        Vector mid = hull == null ? null : hull.middle();
        Vector drift = mid == null || act.mid == null || act.mid.distanceSquared(mid) > 9 ? new Vector() : mid.clone().subtract(act.mid).setY(0);
        act.mid = mid;
        if (t < trick.lands - 8) act.mark = person.clone();
        else act.mark.add(drift);
        Vector stay = face(at, act.mark);
        switch (trick) {
            case GRAB -> {
                if (act.held > 0) return hold(s, act, victim, at, surface);
                if (!act.landed) {
                    world.spawnParticle(Particle.BUBBLE, at, 10, .6, .4, .6, .1);
                    return stay;
                }
                // Bobbing at the surface is still in reach. Climbing out is not.
                if (t > trick.lands + DASH || !victim.isInWater() && victim.getLocation().getY() > surface + .6) return end(s);
                if (near(s, victim, 1.4)) {
                    act.held = s.age;
                    bodies.strike(s.entity);
                    hurt(s, victim, trick.power);
                    world.playSound(at, Sound.ENTITY_SQUID_SQUIRT, SoundCategory.HOSTILE, 2, .6f);
                }
                return person;
            }
            case SHOCK -> {
                if (!lands) {
                    if (s.age % 4 == 0) {
                        world.spawnParticle(Particle.ELECTRIC_SPARK, at, 14, .7, .4, .7, .1);
                        ShipAttacks.ring(world, at.toVector(), Math.min(surface, at.getY() + .5), SHOCK, Particle.ELECTRIC_SPARK, 26);
                    }
                    return stay;
                }
                world.spawnParticle(Particle.ELECTRIC_SPARK, at, 160, SHOCK * .45, .8, SHOCK * .45, .4);
                world.playSound(at, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, SoundCategory.HOSTILE, 1.6f, 1.5f);
                for (Player other : at.getNearbyPlayers(SHOCK)) if (other.isInWater()) hurt(s, other, trick.power);
                return end(s);
            }
            case JET, CINDER -> {
                if (!act.landed) return stay;
                int shot = t - trick.lands;
                if (shot % 6 < 2 && shot < 18) shoot(s, victim, at, trick == Trick.JET ? Material.PRISMARINE_CRYSTALS : Material.MAGMA_BLOCK, trick, 0, drift);
                return shot >= 16 ? end(s) : face(at, person);
            }
            case QUILLS -> {
                if (!lands) return stay;
                for (int turn = -45; turn <= 45; turn += 15) shoot(s, victim, at, Material.POINTED_DRIPSTONE, trick, turn, drift);
                // Water stops a quill quickly, so whoever crowds the fish is pricked at once.
                for (Player other : at.getNearbyPlayers(2.6)) hurt(s, other, trick.power);
                return end(s);
            }
            case SONG -> {
                if (t > TUNE) return end(s);
                if (t % 8 == 0) {
                    world.spawnParticle(Particle.NOTE, at.clone().add(0, 2.4 * s.scale, 0), 3, .5, .3, .5, 1);
                    float[] tune = {.8f, 1f, 1.2f, 1.6f, 1.2f, 1f, .9f, .6f};
                    world.playSound(at, Sound.BLOCK_NOTE_BLOCK_FLUTE, SoundCategory.HOSTILE, 2, tune[t / 8 % tune.length]);
                }
                if (act.landed) for (Player listener : at.getNearbyPlayers(trick.close + 1)) lure(listener, at, victim);
                if (act.landed && victim.isInWater() && near(s, victim, .8)) {
                    bodies.strike(s.entity);
                    hurt(s, victim, trick.power);
                    return end(s);
                }
                // Somebody in the water is met halfway.
                return act.landed && victim.isInWater() ? person : stay;
            }
            case LEAP -> {
                if (!lands) return stay;
                // They may have stepped ashore since it took aim.
                if (!Voyages.overWater(victim, hull)) return end(s);
                Vector jump = leap(at.toVector(), person.clone().add(new Vector(0, .6, 0))).add(drift.multiply(1 / GLIDE));
                s.airborne = s.raiding = true;
                s.airborneTicks = 0;
                s.jump = jump.clone();
                s.entity.setVelocity(jump);
                world.spawnParticle(Particle.SPLASH, at.getX(), surface + .2, at.getZ(), 40, .3, .1, .3, .2);
                world.playSound(at, Sound.ENTITY_DOLPHIN_SPLASH, SoundCategory.HOSTILE, 1.4f, 1.4f);
                return null;
            }
            case SLAM, REACH -> {
                if (act.held > 0) return haul(s, act, at, surface);
                double radius = trick == Trick.SLAM ? 2.6 : 1.7;
                if (!lands) {
                    if (t % 4 == 0) ShipAttacks.ring(world, act.mark, act.mark.getY(), radius, Particle.CRIT, 20);
                    return stay;
                }
                Player caught = bodyBlow(s, act.mark, radius, trick, world);
                world.spawnParticle(Particle.SPLASH, act.mark.toLocation(world), 90, radius * .5, .2, radius * .5, .3);
                world.playSound(act.mark.toLocation(world), trick == Trick.SLAM ? Sound.ENTITY_GENERIC_EXPLODE : Sound.ENTITY_EVOKER_FANGS_ATTACK, SoundCategory.HOSTILE, 1.6f, .7f);
                // An arm that lands on somebody wraps round them. Whoever holds a wheel or a seat is only knocked flat.
                if (caught == null || caught.isInsideVehicle()) return end(s);
                act.caught = caught.getUniqueId();
                act.held = s.age;
                busy.put(caught.getUniqueId(), Bukkit.getCurrentTick() + HAUL + BREATHER);
                world.playSound(caught.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.HOSTILE, 1.4f, 1.3f);
                return face(at, caught.getLocation().toVector());
            }
            case LANCE -> {
                if (!act.landed) {
                    act.way = act.mark.clone().subtract(at.toVector());
                    for (double d = 1; d < 13 && t % 4 == 0; d += 1) {
                        Vector dot = at.toVector().add(act.way.clone().normalize().multiply(d));
                        world.spawnParticle(Particle.CRIT, dot.toLocation(world), 2, .1, .1, .1, 0);
                    }
                    return stay;
                }
                if (act.way == null || act.way.lengthSquared() < .01 || t > trick.lands + 22) return end(s);
                if (near(s, victim, .7)) {
                    hurt(s, victim, trick.power);
                    return end(s);
                }
                return at.toVector().add(act.way.clone().normalize().multiply(8));
            }
            case SCREAM -> {
                if (!lands) {
                    if (t % 4 == 0) world.spawnParticle(Particle.SCULK_SOUL, at.clone().add(0, 1.5, 0), 8, .8, .5, .8, .04);
                    return stay;
                }
                world.spawnParticle(Particle.SONIC_BOOM, at.clone().add(0, 1.5, 0), 1);
                world.playSound(at, Sound.ENTITY_GHAST_SCREAM, SoundCategory.HOSTILE, 2.5f, .6f);
                for (Player other : at.getNearbyPlayers(SCREAM)) if (hurt(s, other, trick.power)) shove(other, at.toVector(), .55);
                return end(s);
            }
            case BOLT -> {
                if (!lands) {
                    if (t % 4 == 0) ShipAttacks.ring(world, act.mark, act.mark.getY(), BOLT, Particle.ELECTRIC_SPARK, 24);
                    return act.mark.clone().setY(surface - s.life.depth);
                }
                world.strikeLightningEffect(act.mark.toLocation(world));
                bodyBlow(s, act.mark, BOLT, trick, world);
                if (ships.allowed(hull, victim) && hull.clear(act.mark, .5) != null) ships.strike(s, hull, .8);
                return end(s);
            }
            default -> { return end(s); }
        }
    }

    static final double GLIDE = 1.91;
    private static final double SHOCK = 5.5, SCREAM = 10, BOLT = 2.4;

    /** Dive with a swimmer. It lets go after three seconds, when it is hurt, or before the air runs out. */
    private Vector hold(Swimmer s, Act act, Player victim, Location at, double surface) {
        int t = s.age - act.held;
        if (t > DIVE || victim.getRemainingAir() < 60 || victim.getLocation().distanceSquared(at) > 30 || victim.isInsideVehicle()) {
            at.getWorld().spawnParticle(Particle.SQUID_INK, at, 40, .6, .6, .6, .1);
            return end(s);
        }
        Vector pull = at.toVector().subtract(victim.getLocation().toVector()).multiply(.12);
        victim.setVelocity(pull.setY(Math.clamp(pull.getY(), -.22, -.08)));
        if (t % 4 == 0) at.getWorld().spawnParticle(Particle.BUBBLE, victim.getLocation(), 12, .4, .8, .4, .1);
        if (t > 0 && t % 24 == 0) hurt(s, victim, s.life.trick.power);
        return at.toVector().setY(Math.max(at.getY() - 2, surface - 9));
    }

    /** Listeners drift toward the singer. Sneaking, sitting or having someone hold the rail stops it. */
    private static void lure(Player listener, Location at, Player victim) {
        if (!Voyages.mortal(listener) || listener.isSneaking() || listener.isInsideVehicle() || !listener.hasLineOfSight(at.clone().add(0, 1.5, 0))) return;
        Vector way = at.toVector().subtract(listener.getLocation().toVector()).setY(0);
        if (way.lengthSquared() < 1) return;
        Vector now = listener.getVelocity();
        Vector next = way.normalize().multiply(listener.isInWater() ? .1 : .16);
        listener.setVelocity(next.setY(now.getY()));
    }

    /** The first person a slam hurts is caught instead of thrown. */
    private Player bodyBlow(Swimmer s, Vector mark, double radius, Trick trick, World world) {
        Player caught = null;
        for (Player other : mark.toLocation(world).getNearbyPlayers(radius + 1, 3.5)) {
            Vector off = other.getLocation().toVector().subtract(mark);
            if (off.getX() * off.getX() + off.getZ() * off.getZ() > radius * radius || Math.abs(off.getY()) > 3) continue;
            if (!hurt(s, other, trick.power) || trick != Trick.SLAM) continue;
            if (caught == null && !other.isInsideVehicle()) caught = other;
            else shove(other, s.entity.getLocation().toVector(), .5);
        }
        return caught;
    }

    /**
     * Over the rail and under. It lets go after four and a half seconds, before the air runs out, or once it is hurt
     * enough to flee, and it leaves a cloud of ink behind.
     */
    private Vector haul(Swimmer s, Act act, Location at, double surface) {
        World world = at.getWorld();
        Player held = act.caught == null ? null : Bukkit.getPlayer(act.caught);
        int t = s.age - act.held;
        if (held == null || held.getWorld() != world || !Voyages.mortal(held) || held.isInsideVehicle() || t > HAUL
                || held.getRemainingAir() < 60 || held.getLocation().distanceSquared(at) > 196) {
            ink(at, held);
            return end(s);
        }
        Location body = held.getLocation();
        Vector way = at.toVector().setY(surface - 1.6).subtract(body.toVector());
        double flat = Math.hypot(way.getX(), way.getZ());
        if (!held.isInWater() && body.getY() > surface - .5) {
            // Up only while a rail stands in the way, over the deck to its edge, then down into the water.
            Vector across = flat < .01 ? new Vector() : way.clone().setY(0).normalize().multiply(Math.min(.55, .2 + flat * .25));
            var self = held.getBoundingBox();
            boolean rail = flat > .6 && solid(world, self.clone().expand(across.clone().normalize().multiply(.8)));
            boolean deck = flat > .6 && solid(world, self.clone().shift(0, -.6, 0));
            held.setVelocity(across.setY(rail ? .34 : deck ? 0 : -.42));
        } else {
            Vector pull = way.multiply(.12);
            held.setVelocity(pull.setY(Math.clamp(pull.getY(), -.24, -.08)));
            if (t > 0 && t % 24 == 0) hurt(s, held, .25);
        }
        held.setFallDistance(0);
        if (t % 4 == 0) world.spawnParticle(held.isInWater() ? Particle.BUBBLE : Particle.SPLASH, body.clone().add(0, 1, 0), 10, .4, .6, .4, .1);
        if (t % 32 == 8) bodies.play(s.entity, "grip");
        Vector toward = body.toVector().subtract(at.toVector()).setY(0);
        Vector stay = at.toVector().add(toward.lengthSquared() < .01 ? toward : toward.normalize().multiply(.12));
        return stay.setY(Math.max(surface - 4, at.getY() - .6));
    }

    /** Whether a hull or a block fills any of this space. A ship is solid through its shulkers. */
    private static boolean solid(World world, BoundingBox box) {
        if (!world.getNearbyEntities(box, e -> e instanceof Shulker).isEmpty()) return true;
        for (int x = (int) Math.floor(box.getMinX()); x <= Math.floor(box.getMaxX()); x++)
            for (int y = (int) Math.floor(box.getMinY()); y <= Math.floor(box.getMaxY()); y++)
                for (int z = (int) Math.floor(box.getMinZ()); z <= Math.floor(box.getMaxZ()); z++)
                    if (!world.getBlockAt(x, y, z).isPassable()) return true;
        return false;
    }

    /** What a kraken leaves when it lets go: a black cloud that blinds whoever it held and whoever swims near it. */
    static void ink(Location at, Player held) {
        World world = at.getWorld();
        // Single specks are lost on dark water, so big puffs above and below the surface make the cloud.
        double surface = world.getSeaLevel() - .1;
        var black = new Particle.DustOptions(Color.fromRGB(8, 8, 14), 4);
        for (double y : new double[]{surface - 1.6, surface + .4})
            world.spawnParticle(Particle.DUST, at.getX(), y, at.getZ(), 220, 2.4, .7, 2.4, 0, black, true);
        world.spawnParticle(Particle.SQUID_INK, at.getX(), surface, at.getZ(), 260, 2.4, .8, 2.4, .05, null, true);
        if (held != null && held.getWorld() == world && Voyages.mortal(held) && held.getLocation().distanceSquared(at) < 196)
            held.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 50, 0, true, false, true));
        world.playSound(at, Sound.ENTITY_SQUID_SQUIRT, SoundCategory.HOSTILE, 2.2f, .5f);
        for (Player near : at.getNearbyPlayers(7))
            if (near.isInWater() && Voyages.mortal(near)) near.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 50, 0, true, false, true));
    }

    private void shoot(Swimmer s, Player victim, Location at, Material look, Trick trick, int turn, Vector drift) {
        Location mouth = at.clone().add(0, Math.max(.6, s.entity.getHeight() * .7), 0);
        Vector aim = victim.getEyeLocation().toVector().subtract(mouth.toVector());
        if (aim.lengthSquared() < .01) return;
        double lift = aim.length() * .011;
        var ball = Throws.launch(s.entity, mouth, aim.normalize().multiply(trick == Trick.QUILLS ? 1.5 : 1.25).rotateAroundY(Math.toRadians(turn)).add(new Vector(0, lift, 0)).add(drift.clone().multiply(.5)), new ItemStack(look));
        ball.addScoreboardTag(Throws.SEA);
        ball.addScoreboardTag(Throws.SHARE + (int) (trick.power * 100));
        if (turn % 45 == 0) at.getWorld().playSound(at, trick == Trick.JET ? Sound.ENTITY_LLAMA_SPIT : trick == Trick.CINDER ? Sound.ENTITY_BLAZE_SHOOT : Sound.ENTITY_ARROW_SHOOT, SoundCategory.HOSTILE, 1.4f, .8f);
    }

    /** Damage follows the creature's attack strength, so country scaling and shields apply. */
    boolean hurt(Swimmer s, Player player, double share) {
        if (!Voyages.mortal(player) || player.getWorld().getDifficulty() == Difficulty.PEACEFUL) return false;
        var power = s.entity.getAttribute(Attribute.ATTACK_DAMAGE);
        double before = player.getHealth() + player.getAbsorptionAmount();
        player.damage((power == null ? 3 * s.scale : power.getValue()) * share, s.entity);
        return player.getHealth() + player.getAbsorptionAmount() < before;
    }

    private static void shove(Player player, Vector from, double force) {
        Vector out = player.getLocation().toVector().subtract(from).setY(0);
        if (out.lengthSquared() < .01) return;
        player.setVelocity(out.normalize().multiply(force).setY(.3));
    }

    private static boolean near(Swimmer s, Player victim, double slack) {
        return s.entity.getBoundingBox().expand(slack).overlaps(victim.getBoundingBox());
    }

    private static Vector face(Location at, Vector mark) {
        Vector way = mark.clone().subtract(at.toVector()).setY(0);
        return at.toVector().add(way.lengthSquared() < .01 ? way : way.normalize().multiply(.12));
    }

    private static Vector end(Swimmer s) {
        stop(s);
        return null;
    }

    /**
     * A jump over the rail. Voyages sets the speed anew every second tick and takes .085 off the climb. The air takes
     * nine percent of the speed on the tick between, so a step covers 1.91 times the speed.
     */
    static Vector leap(Vector from, Vector to) { return leap(from, to, 7); }

    /** The least number of steps sets how high even a short jump goes. */
    static Vector leap(Vector from, Vector to, int least) {
        Vector way = to.clone().subtract(from);
        double flat = Math.hypot(way.getX(), way.getZ());
        int steps = (int) Math.clamp(Math.round(flat * 1.3), least, 13);
        double sink = GLIDE * .085 * steps * (steps - 1) / 2;
        return new Vector(way.getX() / (GLIDE * steps), Math.min(1.3, (way.getY() + sink) / (GLIDE * steps)), way.getZ() / (GLIDE * steps));
    }
}
