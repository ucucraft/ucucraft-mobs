package net.ucucraft.mobs.variant;

import com.destroystokyo.paper.entity.ai.VanillaGoal;
import com.google.gson.JsonObject;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.animation.AnimationModifier;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.tracker.*;
import net.ucucraft.mobs.variant.Roster.Variant;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Puts a full animated body over a hidden vanilla mob and drives its clips.
 * BetterModel starts idle and walk by itself. Everything else depends on what the mob is doing.
 */
final class Bodies implements Runnable {
    private static final int AIM = 10, CHASE = 12, CARRY = 13, SWIM = 15, HURT = 20, STRIKE = 30, ACT = 35, SWELL = 40, ARRIVE = 60, DEATH = 100;
    /** Hide the vanilla body, held items and outline. Flames stay visible so players can see a mob burning. */
    private static final EntityHideOption HIDDEN = new EntityHideOption(true, false, true, true);
    /** Clips that leave some bones to whatever plays below, such as legs that keep running during a swing. */
    private static final Set<String> PARTIAL = Set.of("attack", "shoot", "hurt");
    static final ModelRotator PITCHED = pitched();
    private final Map<UUID, Body> bodies = new HashMap<>();
    /** Players whose client reported the model pack. Everyone else keeps seeing the vanilla mob. */
    private final Set<UUID> equipped = ConcurrentHashMap.newKeySet();
    private volatile boolean packRequired;
    private final JavaPlugin plugin;
    /** Share of its size that a hidden spider keeps until its model has landed. */
    private static final double SPECK = .07;
    private final NamespacedKey rooted, coat, calf;
    private final Lights lights = new Lights();
    private boolean glowing = true;
    /** Glowing animals that are kept elsewhere. */
    private java.util.function.Supplier<List<Lights.Lamp>> lamps = List::of;
    private int tick;

    private static final class Body {
        final LivingEntity entity;
        final Variant variant;
        final EntityTracker tracker;
        final Coat coat;
        Location last;
        boolean swelling;
        /** On its way under the ground: see shrink. */
        boolean shrinking;
        /** Share of the fuse that has burned. */
        float fuse;
        int dead;
        /** Server tick when the spawn clip ends. */
        int arrived;
        /** Ground covered by a ship underneath since the last look. */
        double rideX, rideZ;
        // Written on the server thread and read by BetterModel's animation thread.
        volatile float pace, rush;
        volatile boolean moving, hostile, swimming, carrying;

        Body(LivingEntity entity, Variant variant, EntityTracker tracker) {
            this.entity = entity;
            this.variant = variant;
            this.tracker = tracker;
            coat = variant.fauna() && entity instanceof Animals animal ? new Coat(tracker, animal) : null;
            last = entity.getLocation();
        }
    }

    Bodies(JavaPlugin plugin) {
        this.plugin = plugin;
        rooted = new NamespacedKey(plugin, "arriving");
        coat = new NamespacedKey(plugin, "coat");
        calf = new NamespacedKey(plugin, "calf");
        Bukkit.getScheduler().runTaskTimer(plugin, this, 2, 2);
    }

    private static ModelRotator pitched() {
        var json = new JsonObject();
        json.addProperty("name", "default");
        return ModelRotator.deserialize(json);
    }

    /** Living land mobs wearing a body within the given distance. */
    long near(Location at, double range) {
        return bodies.values().stream().filter(b -> !b.variant.sea() && !b.variant.plain() && !b.variant.fauna() && !b.entity.isDead()
                && b.entity.getWorld() == at.getWorld() && b.entity.getLocation().distanceSquared(at) < range * range).count();
    }
    /** Ordinary mobs in other clothes near a place. They keep their spot in the mob cap, so only drawing costs count. */
    long clothed(Location at, double range) {
        return bodies.values().stream().filter(b -> b.variant.plain() && b.entity.getWorld() == at.getWorld()
                && b.entity.getLocation().distanceSquared(at) < range * range).count();
    }
    boolean sees(UUID player) { return !packRequired || equipped.contains(player); }
    void lamps(java.util.function.Supplier<List<Lights.Lamp>> more) { lamps = more; }
    void glowing(boolean value) { glowing = value; }
    void packRequired(boolean value) { packRequired = value; }
    void equipped(UUID player, boolean loaded) {
        if (loaded) equipped.add(player); else equipped.remove(player);
    }

    /** Resend nearby variants once a late pack download finishes. */
    void refresh(JavaPlugin plugin, Player player) {
        for (Body body : bodies.values()) {
            if (!body.entity.isValid() || !player.canSee(body.entity) || body.entity.getWorld() != player.getWorld()
                    || body.entity.getLocation().distanceSquared(player.getLocation()) > 128 * 128) continue;
            again(plugin, player, body.entity);
        }
    }

    /** Hide and show in one go, which makes BetterModel spawn the body for this player. */
    static void again(JavaPlugin plugin, Player player, LivingEntity entity) {
        player.hideEntity(plugin, entity);
        player.showEntity(plugin, entity);
    }

    /** Keep the first coat through storms, travel and tracker reloads. */
    String model(LivingEntity entity, Variant v) {
        if (v.morphs().isEmpty()) return v.model();
        var data = entity.getPersistentDataContainer();
        String name = data.get(coat, PersistentDataType.STRING);
        if (name == null || !v.models().contains(name)) {
            name = v.morph(entity.getUniqueId(), v.sea() ? Voyages.waters(entity.getLocation()) : List.of());
            if (BetterModel.modelOrNull(name) == null) name = v.model();
            data.set(coat, PersistentDataType.STRING, name);
        }
        return name;
    }

    double size(LivingEntity entity, Variant v) {
        double roll = v.size(entity.getUniqueId());
        return entity.getPersistentDataContainer().has(calf) ? v.small() + .18 * (roll - v.small()) : roll;
    }

    /** A calf is picked when the pod forms, before its first frame. */
    void calf(LivingEntity entity, Variant v) {
        entity.getPersistentDataContainer().set(calf, PersistentDataType.BYTE, (byte) 1);
        var body = bodies.get(entity.getUniqueId());
        var life = SeaLife.of(v.slug());
        double size = size(entity, v);
        if (body != null) body.tracker.scaler(ModelScaler.value((float) (life.size * size)));
        attribute(entity, Attribute.SCALE, life.hitbox * size);
    }

    boolean dress(LivingEntity entity, Variant v) { return dress(entity, v, false); }

    /** Set fresh for a mob that arrives right after. */
    boolean dress(LivingEntity entity, Variant v, boolean fresh) {
        var renderer = BetterModel.modelOrNull(model(entity, v));
        if (renderer == null) renderer = BetterModel.modelOrNull(v.model());
        if (renderer == null || !entity.getType().name().equals(v.species())) return false;
        if (fresh && entity instanceof Spider) share(entity, Attribute.SCALE, SPECK);
        var tracker = renderer.getOrCreate(BukkitAdapter.adapt(entity), TrackerModifier.DEFAULT, created -> {
            created.hideOption(HIDDEN);
            created.spawnCondition(p -> !packRequired || equipped.contains(p.uuid()));
        });
        tracker.hideOption(HIDDEN);
        // BetterModel may have restored this tracker before we saw the chunk.
        if (v.fauna()) tracker.spawnCondition(p -> !packRequired || equipped.contains(p.uuid()));
        SeaLife life = v.sea() ? SeaLife.of(v.slug()) : null;
        double size = size(entity, v);
        tracker.scaler(ModelScaler.value((float) ((life == null ? 1 : life.size) * size)));
        double hidden = size;
        if (life != null) {
            // The vanilla animal only supplies a hitbox. The model keeps its own size.
            hidden *= life.hitbox;
            tracker.rotator(life.upright() ? ModelRotator.YAW : PITCHED);
        } else if (entity instanceof Spider) {
            // Clients draw spider eyes even on a hidden spider. Shrink it so they stay inside the new head.
            hidden *= .86;
        } else if (entity instanceof Enderman) {
            // The same goes for enderman eyes. At this size they sit inside the solid maw, screaming or not.
            hidden *= .96;
        } else if (v.kin() != null || entity instanceof Silverfish) {
            // Crabs are too flat to cover a spider's eyes. A large silverfish has none.
            hidden *= v.kin() == null ? 2.4 : v.kin().hitbox;
        } else if (!v.slug().equals("captain_blacktide")) {
            // Tall ones stoop. A hitbox over two blocks would no longer fit through a door or a mine.
            hidden = Math.min(size, entity instanceof Zombie ? 1.025 : entity instanceof AbstractSkeleton ? 1.005 : size);
        }
        if (!v.fauna()) attribute(entity, Attribute.SCALE, hidden);
        if (entity instanceof Silverfish crab) { // It must not burrow into stone.
            Bukkit.getMobGoals().removeGoal(crab, VanillaGoal.SILVERFISH_MERGE_WITH_STONE);
            Bukkit.getMobGoals().removeGoal(crab, VanillaGoal.SILVERFISH_WAKE_UP_FRIENDS);
            entity.setSilent(true);
        }
        if (v.elemental()) attribute(entity, Attribute.SAFE_FALL_DISTANCE, 64);
        if (v.kin() != null) {
            if (!v.salamander()) attribute(entity, Attribute.STEP_HEIGHT, 1.1);
            if (entity instanceof Zombie) attribute(entity, Attribute.SPAWN_REINFORCEMENTS, 0);
            entity.setSilent(true);
        }
        var body = new Body(entity, v, tracker);
        bodies.put(entity.getUniqueId(), body);
        // Match the stride to real ground speed. Sea life has no navigator for the built-in check to read.
        tracker.replace("walk", "walk", AnimationModifier.builder().start(4).end(4).type(AnimationIterator.Type.LOOP)
                .predicate(() -> body.moving).speed(() -> body.pace).build());
        if (body.coat != null) {
            tracker.animate("run", AnimationModifier.builder().start(2).end(3).priority(CHASE)
                    .type(AnimationIterator.Type.LOOP).predicate(() -> body.hostile && body.moving).speed(() -> body.rush).build());
            return true;
        }
        // A clip that moves only the arms must let the legs keep walking, hence the override.
        tracker.animate("aggro", AnimationModifier.builder().start(5).end(5).priority(AIM).override(true)
                .type(AnimationIterator.Type.LOOP).predicate(() -> body.hostile).build());
        tracker.animate("chase", AnimationModifier.builder().start(4).end(4).priority(CHASE)
                .type(AnimationIterator.Type.LOOP).predicate(() -> body.hostile && body.moving).speed(() -> body.rush).build());
        tracker.animate("carry", AnimationModifier.builder().start(5).end(5).priority(CARRY).override(true)
                .type(AnimationIterator.Type.LOOP).predicate(() -> body.carrying).build());
        tracker.animate("swim", AnimationModifier.builder().start(6).end(6).priority(SWIM)
                .type(AnimationIterator.Type.LOOP).predicate(() -> body.swimming).build());
        return true;
    }

    boolean wearing(Animals animal) {
        var body = bodies.get(animal.getUniqueId());
        return body != null && body.entity == animal && !body.tracker.isClosed();
    }

    void shed(Animals animal, Variant v) {
        var registry = EntityTrackerRegistry.registry(animal.getUniqueId());
        var tracker = registry == null ? null : registry.tracker(v.model());
        if (tracker != null) tracker.close();
        bodies.remove(animal.getUniqueId());
    }

    /** Play the spawn clip with its dust and sound, and keep the mob on the spot until it has arrived. */
    void arrive(LivingEntity entity) {
        var body = bodies.get(entity.getUniqueId());
        if (body == null || body.dead > 0) return;
        int ticks = (int) Math.ceil(20 * BetterModel.modelOrNull(body.variant.model()).animation("spawn").map(a -> a.length()).orElse(0f));
        if (ticks == 0) return;
        body.tracker.stopAnimation("spawn");
        body.tracker.animate("spawn", AnimationModifier.builder().start(0).end(3).priority(ARRIVE)
                .type(AnimationIterator.Type.PLAY_ONCE).build());
        if (body.variant.fauna()) return;
        body.arrived = Bukkit.getCurrentTick() + ticks;
        Arrivals.play(plugin, entity, body.variant.spawn(), body.variant.trait(), ticks);
        if (body.variant.sea()) return;
        share(entity, Attribute.MOVEMENT_SPEED, 0);
        Bukkit.getScheduler().runTaskLater(plugin, () -> share(entity, Attribute.MOVEMENT_SPEED, 1), ticks);
        if (entity instanceof Spider) grow(entity, ticks);
    }

    /**
     * A spider drops in or digs out while its hidden body stands still, and the eyes of that body would give the
     * place away. So it starts as a speck and grows under the crouching model. The model rides on the hidden body
     * and lags a tick behind its height, so the growth must be gradual.
     */
    private void grow(LivingEntity entity, int ticks) {
        int from = (int) (ticks * .72), to = (int) (ticks * .96);
        share(entity, Attribute.SCALE, SPECK);
        new BukkitRunnable() {
            private int age;
            @Override public void run() {
                if (++age < from) return;
                double done = Math.min(1, (age - from) / (double) (to - from));
                share(entity, Attribute.SCALE, SPECK + (1 - SPECK) * done);
                if (done == 1 || !entity.isValid()) cancel();
            }
        }.runTaskTimer(plugin, 1, 1);
    }

    /** Hold an attribute at a share of its value. The modifier is never saved with the mob. */
    private void share(LivingEntity entity, Attribute key, double share) {
        var found = entity.getAttribute(key);
        if (found == null) return;
        found.removeModifier(rooted);
        if (share < 1) found.addTransientModifier(new AttributeModifier(rooted, share - 1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }

    /** An enderman folds out of nowhere again after each jump. */
    void blink(LivingEntity entity) {
        var body = bodies.get(entity.getUniqueId());
        if (body != null && body.arrived <= Bukkit.getCurrentTick()) play(body, "spawn", 0, ARRIVE, 1.4f, false);
    }

    boolean arriving(Entity entity) {
        var body = bodies.get(entity.getUniqueId());
        return body != null && body.arrived > Bukkit.getCurrentTick();
    }

    void stop() { lights.stop(); }

    private static void attribute(LivingEntity entity, Attribute key, double value) {
        var found = entity.getAttribute(key);
        if (found == null) {
            entity.registerAttribute(key);
            found = entity.getAttribute(key);
        }
        if (found != null) found.setBaseValue(value);
    }

    @Override
    public void run() {
        if (++tick % 2 == 0) shine();
        for (var all = bodies.values().iterator(); all.hasNext();) {
            Body body = all.next();
            LivingEntity entity = body.entity;
            if (!entity.isValid() || body.tracker.isClosed()) {
                // The renderer closes a dead model when its clip ends. Never leave one standing if that fails.
                boolean over = entity.isDead() && ++body.dead > 15;
                if (over) body.tracker.close();
                if (over || !entity.isDead() || body.tracker.isClosed()) all.remove();
                continue;
            }
            body.dead = 0;
            Location now = entity.getLocation();
            double step = now.getWorld() == body.last.getWorld()
                    ? Math.hypot(now.getX() - body.last.getX() - body.rideX, now.getZ() - body.last.getZ() - body.rideZ) / 2 : 0;
            body.last = now;
            body.rideX = body.rideZ = 0;
            boolean sea = body.variant.sea();
            // The clips were drawn for a zombie's 0.1 blocks per tick. Large swimmers stroke more slowly.
            body.pace = (float) Math.clamp(step / (sea ? .22 : .1), .45, 1.9);
            // Chase clips are drawn for a longer stride.
            body.rush = (float) Math.clamp(step / (sea ? .26 : .12), .6, 2);
            body.moving = step > (sea ? .06 : .012);
            if (body.coat != null && entity instanceof Animals animal) {
                if (tick % 2 == 0) body.coat.update(animal);
                body.hostile = step > .135;
                if (!body.moving && animal.hasAI() && !animal.isInWater() && !animal.isInsideVehicle()
                        && !(animal instanceof Wolf wolf && wolf.isSitting()) && Math.random() < .009) {
                    String feed = animal instanceof Pig ? "root" : animal instanceof Chicken ? "peck" : "graze";
                    boolean nap = (animal instanceof Rabbit || animal instanceof Chicken) && !animal.getWorld().isDayTime();
                    play(body, Math.random() < .4 ? "look" : nap ? "sleep" : feed, 4, AIM, 1, false);
                }
                continue;
            }
            if (entity instanceof Mob mob) body.hostile = mob.isAggressive() || mob.getTarget() != null;
            if (entity instanceof Enderman tall) {
                body.hostile |= tall.isScreaming();
                body.carrying = tall.getCarriedBlock() != null;
            }
            body.swimming = entity instanceof Drowned && entity.isInWater() && !entity.isOnGround();
            if (entity instanceof Creeper creeper) {
                boolean lit = creeper.getFuseTicks() > 0 || creeper.isIgnited();
                if (lit && !body.swelling) play(body, "swell", 2, SWELL, 1, true);
                if (!lit && body.swelling) body.tracker.stopAnimation("swell");
                body.swelling = lit;
                body.fuse = lit ? Math.clamp(creeper.getFuseTicks() / (float) Math.max(1, creeper.getMaxFuseTicks()), 0, 1) : 0;
                if (lit && !body.variant.plain()) smoulder(entity, body.variant.trait());
            }
            if (body.variant.voiced() && Math.random() < (body.variant.elemental() ? .012 : .006)) voice(entity, body.variant, "idle");
            if (entity instanceof Cow && !body.moving && Math.random() < .006) play(body, "graze", 6, AIM, 1, false);
        }
    }

    /** Fuses whose lights chase round a garland, by bulb count. The swell clip draws the chase (art/fuses.py). */
    private static final Map<String, Integer> GARLANDS = Map.of("tinsel_creeper", 5);

    /** A burning fuse lights the cave more and more. Under a chasing garland it flickers with the bulbs. */
    private static int lamp(Body body) {
        int calm = body.variant.light(), flare = body.variant.flare();
        if (!body.swelling || flare <= 0) return calm;
        float level = calm + (flare - calm) * body.fuse;
        Integer bulbs = GARLANDS.get(body.variant.slug());
        if (bulbs != null) level *= .5f + .5f * chased(body.fuse, bulbs);
        return Math.max(1, Math.round(level));
    }

    /** Share of the bulbs lit at this point of the fuse: the same chase the swell clip draws. */
    static float chased(float t, int bulbs) {
        if (t > .88f) return 1;
        int on = 0;
        for (int i = 0; i < bulbs; i++) {
            double phase = 2 * t + 5 * t * t + i / (double) bulbs;
            if (phase - Math.floor(phase) < .3 + .35 * t) on++;
        }
        return on / (float) bulbs;
    }

    private static void smoulder(LivingEntity entity, String trait) {
        Particle kind = switch (trait) {
            case "ember" -> Particle.FLAME;
            case "frost", "slow" -> Particle.SNOWFLAKE;
            case "spore", "root" -> Particle.SPORE_BLOSSOM_AIR;
            case "mark" -> Particle.END_ROD;
            case "hush" -> Particle.SCULK_SOUL;
            default -> Particle.SMOKE;
        };
        double wide = entity.getWidth() * .5;
        entity.getWorld().spawnParticle(kind, entity.getLocation().add(0, entity.getHeight() * .6, 0), 1, wide, entity.getHeight() * .25, wide, .02);
    }

    private void shine() {
        var lit = new ArrayList<Lights.Lamp>();
        if (glowing) {
            for (Body b : bodies.values()) if (lamp(b) > 0 && b.dead == 0 && b.entity.isValid() && !b.entity.isInvisible()) lit.add(new Lights.Lamp(b.entity, lamp(b)));
            lit.addAll(lamps.get());
        }
        lights.update(lit, Bukkit.getOnlinePlayers().stream()
                .filter(p -> !packRequired || equipped.contains(p.getUniqueId())).toList());
    }

    void play(Entity entity, String clip) { play(entity, clip, 1, STRIKE, 1); }

    /** Loop a clip over the stride until it is switched off. */
    void hold(LivingEntity entity, String clip, boolean on) {
        var body = bodies.get(entity.getUniqueId());
        if (body == null) return;
        body.tracker.stopAnimation(clip);
        if (on && body.dead == 0) body.tracker.animate(clip, AnimationModifier.builder().start(2).end(3).priority(SWELL)
                .type(AnimationIterator.Type.LOOP).build());
    }

    void carried(LivingEntity entity, double dx, double dz) {
        var body = bodies.get(entity.getUniqueId());
        if (body == null) return;
        body.rideX += dx;
        body.rideZ += dz;
    }

    /** The wind-up and blow of a special move. It carries the whole body. */
    void act(LivingEntity entity, String clip) { play(entity, clip, 2, ACT, 1); }

    /** Out of sight under the ground. A hidden spider shrinks with it, because its eyes would stay behind. */
    void sink(LivingEntity entity) {
        hold(entity, "burrow_on", true);
        if (entity instanceof Spider) shrink(entity);
    }

    /** The other way round from {@link #grow}: in one step the model would sink for a few frames. */
    private void shrink(LivingEntity entity) {
        var body = bodies.get(entity.getUniqueId());
        if (body == null) return;
        body.shrinking = true;
        new BukkitRunnable() {
            private int age;
            @Override public void run() {
                if (!body.shrinking || !entity.isValid()) { cancel(); return; }
                double done = ++age / 6.0;
                share(entity, Attribute.SCALE, 1 - (1 - SPECK) * Math.min(1, done));
                if (done >= 1) { body.shrinking = false; cancel(); }
            }
        }.runTaskTimer(plugin, 1, 1);
    }

    /** Come up, or unfold, with the spawn clip played faster. */
    void surface(LivingEntity entity, float speed) {
        var body = bodies.get(entity.getUniqueId());
        if (body == null || body.dead > 0) return;
        body.shrinking = false;
        body.tracker.stopAnimation("burrow");
        body.tracker.stopAnimation("burrow_on");
        body.tracker.stopAnimation("blink");
        play(body, "spawn", 0, ARRIVE, speed, false);
        if (entity instanceof Spider) grow(entity, (int) (20 / speed * BetterModel.modelOrNull(body.variant.model()).animation("spawn").map(a -> a.length()).orElse(1f)));
    }

    /** Take on the colour of the ground, or shed it again. */
    void blend(LivingEntity entity, Color ground) {
        var body = bodies.get(entity.getUniqueId());
        if (body == null) return;
        int rgb = 0xffffff;
        // Map colours are darker than the blocks, and a tint can only darken.
        if (ground != null) rgb = Color.fromRGB(Math.min(255, ground.getRed() * 3 / 2 + 20), Math.min(255, ground.getGreen() * 3 / 2 + 20), Math.min(255, ground.getBlue() * 3 / 2 + 20)).asRGB();
        body.tracker.update(TrackerUpdateAction.tint(rgb));
    }

    void strike(Entity entity) { play(entity, "attack", 1, STRIKE, 1); }
    void shoot(Entity entity) { play(entity, "shoot", 1, STRIKE, 1); }
    void hurt(LivingEntity entity) {
        play(entity, "hurt", 1, HURT, 1);
        var body = bodies.get(entity.getUniqueId());
        if (body != null && body.variant.voiced()) voice(entity, body.variant, "hurt");
    }
    /**
     * BetterModel plays the death clip itself at the lowest priority and removes the model when it ends.
     * Anything still layered above would hide the clip and leave a statue, so clear the way first.
     */
    void death(LivingEntity entity) {
        var body = bodies.get(entity.getUniqueId());
        if (body == null) return;
        body.dead = 1;
        body.hostile = body.moving = body.swimming = body.carrying = false;
        for (String clip : List.of("aggro", "chase", "carry", "swim", "attack", "shoot", "hurt", "swell", "graze", "leap", "rear", "spawn")) body.tracker.stopAnimation(clip);
        if (body.coat != null) for (String clip : List.of("look", "root", "peck", "run", "sleep", "paw", "sit",
                "saddle", "baby", "collar", "armour")) body.tracker.stopAnimation(clip);
        for (Move move : body.variant.moves()) {
            body.tracker.stopAnimation(move.clip());
            body.tracker.stopAnimation(move.clip() + "_on");
        }
        if (body.variant.voiced()) voice(entity, body.variant, "death");
    }

    /** Operator preview of one clip, or null when the model has no such clip. */
    boolean preview(LivingEntity entity, String clip) {
        var body = bodies.get(entity.getUniqueId());
        return body != null && body.tracker.animate(clip, AnimationModifier.builder().start(2).end(4).priority(DEATH)
                .type(AnimationIterator.Type.PLAY_ONCE).build());
    }

    private void play(Entity entity, String clip, int start, int priority, float speed) {
        var body = bodies.get(entity.getUniqueId());
        if (body != null) play(body, clip, start, priority, speed, false);
    }

    private static void play(Body body, String clip, int start, int priority, float speed, boolean hold) {
        if (body.dead > 0) return;
        // A repeated hit restarts the clip.
        body.tracker.stopAnimation(clip);
        body.tracker.animate(clip, AnimationModifier.builder().start(start).end(hold ? 0 : 4).priority(priority).speed(speed).override(PARTIAL.contains(clip))
                .type(hold ? AnimationIterator.Type.HOLD_ON_LAST : AnimationIterator.Type.PLAY_ONCE).build());
    }

    private static void voice(LivingEntity entity, Variant v, String kind) {
        Kin kin = v.kin();
        // A chest that breathes fools nobody.
        if (kin == Kin.MIMIC && kind.equals("idle")) return;
        String part = kind.equals("hurt") ? kin.hurt : kind.equals("death") ? kin.death : kin.idle;
        if (kin == Kin.ELEMENTAL && v.trait().equals("ember")) part = "entity.blaze." + (kind.equals("idle") ? "ambient" : kind);
        entity.getWorld().playSound(entity.getLocation(), part, SoundCategory.HOSTILE, .8f, kin.pitch * (.85f + (float) Math.random() * .3f));
    }
}
