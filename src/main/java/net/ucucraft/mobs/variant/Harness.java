package net.ucucraft.mobs.variant;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.animation.AnimationIterator;
import kr.toxicity.model.api.animation.AnimationModifier;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.tracker.*;
import net.ucucraft.mobs.companion.Steed;
import net.ucucraft.mobs.companion.Wardrobe;
import net.ucucraft.mobs.variant.Roster.Variant;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;

import java.util.*;
import java.util.function.Function;

/** Bodies of the mounts. Unlike other mobs they show their equipment, because a client steers only what it sees saddled. */
final class Harness implements Wardrobe, Runnable {
    private static final EntityHideOption HIDDEN = new EntityHideOption(false, false, true, true);
    private static final int GALLOP = 12, SWIM = 15, HURT = 20, ACT = 35, TACK = 70;
    /** The clips that a dying animal must drop. Tack stays on. */
    private static final List<String> BUSY = List.of("chase", "swim", "eat", "jump", "hurt", "spawn");

    private static final class Suit {
        final LivingEntity animal;
        final Steed steed;
        final EntityTracker tracker;
        final Set<String> held = new HashSet<>();
        Location last;
        // Read by BetterModel's animation thread.
        volatile float pace = 1, rush = 1;
        volatile boolean moving, galloping, swimming;

        Suit(LivingEntity animal, Steed steed, EntityTracker tracker) {
            this.animal = animal;
            this.steed = steed;
            this.tracker = tracker;
            last = animal.getLocation();
        }
    }

    private final Map<UUID, Suit> suits = new HashMap<>();
    private final Bodies bodies;
    private final Function<String, Variant> roster;
    private final Function<Location, String> land;
    private final Function<LivingEntity, Variant> variant;
    private final java.util.function.Predicate<Location> below;

    Harness(Bodies bodies, Function<String, Variant> roster, Function<LivingEntity, Variant> variant, Function<Location, String> land,
            java.util.function.Predicate<Location> below) {
        this.bodies = bodies;
        this.roster = roster;
        this.variant = variant;
        this.land = land;
        this.below = below;
    }

    @Override public boolean harness(LivingEntity animal, Steed steed, String model, double size) {
        var renderer = BetterModel.modelOrNull(model);
        if (renderer == null) renderer = BetterModel.modelOrNull("sea_" + steed.slug());
        if (renderer == null) return false;
        var tracker = renderer.getOrCreate(BukkitAdapter.adapt(animal), TrackerModifier.DEFAULT, created -> {
            created.hideOption(HIDDEN);
            created.spawnCondition(p -> bodies.sees(p.uuid()));
        });
        tracker.hideOption(HIDDEN);
        tracker.scaler(ModelScaler.value((float) (steed.drawn() * size)));
        tracker.rotator(steed.swims() && !steed.raft() ? Bodies.PITCHED : ModelRotator.YAW);
        // Point exactly where the animal goes. The default lets a body trail up to 15 degrees behind.
        tracker.bodyRotator().setValue(data -> {
            data.setStable(0);
            data.setPlayerMode(true);
        });
        var old = suits.get(animal.getUniqueId());
        if (old != null && old.tracker == tracker) return true;
        var suit = new Suit(animal, steed, tracker);
        suits.put(animal.getUniqueId(), suit);
        tracker.replace("walk", "walk", AnimationModifier.builder().start(4).end(4).type(AnimationIterator.Type.LOOP)
                .predicate(() -> suit.moving).speed(() -> suit.pace).build());
        loop(tracker, "chase", GALLOP, () -> suit.galloping, () -> suit.rush);
        loop(tracker, "swim", SWIM, () -> suit.swimming, () -> 1f);
        return true;
    }

    /** The same for tamed animals as {@link Bodies#refresh} does for wild ones. */
    void refresh(org.bukkit.plugin.java.JavaPlugin plugin, org.bukkit.entity.Player player) {
        for (Suit suit : suits.values()) {
            var animal = suit.animal;
            if (animal.isValid() && player.canSee(animal) && animal.getWorld() == player.getWorld() && !animal.getPassengers().contains(player)
                    && animal.getLocation().distanceSquared(player.getLocation()) <= 128 * 128) Bodies.again(plugin, player, animal);
        }
    }

    private static void loop(EntityTracker tracker, String clip, int priority, java.util.function.BooleanSupplier when, java.util.function.Supplier<Float> speed) {
        tracker.animate(clip, AnimationModifier.builder().start(4).end(4).priority(priority).type(AnimationIterator.Type.LOOP)
                .predicate(when).speed(speed::get).build());
    }

    @Override public List<String> coats(Steed steed) { return roster.apply("sea_" + steed.slug()).models(); }

    @Override public void layer(LivingEntity animal, String clip, boolean on) {
        var suit = suits.get(animal.getUniqueId());
        if (suit == null || on == suit.held.contains(clip)) return;
        suit.tracker.stopAnimation(clip);
        if (!on) {
            suit.held.remove(clip);
            return;
        }
        suit.held.add(clip);
        suit.tracker.animate(clip, AnimationModifier.builder().start(0).end(0).priority(TACK).override(true)
                .type(AnimationIterator.Type.LOOP).build());
    }

    @Override public void act(LivingEntity animal, String clip) {
        var suit = suits.get(animal.getUniqueId());
        if (suit == null) return;
        suit.tracker.stopAnimation(clip);
        suit.tracker.animate(clip, AnimationModifier.builder().start(2).end(4).priority(clip.equals("hurt") ? HURT : ACT).override(clip.equals("hurt"))
                .type(AnimationIterator.Type.PLAY_ONCE).build());
    }

    @Override public void fall(LivingEntity animal) {
        var suit = suits.get(animal.getUniqueId());
        if (suit == null) return;
        suit.moving = suit.galloping = suit.swimming = false;
        for (String clip : BUSY) suit.tracker.stopAnimation(clip);
    }

    @Override public String land(Location at) { return land.apply(at); }
    @Override public boolean below(Location at) { return below.test(at); }
    @Override public String slug(LivingEntity animal) {
        var v = variant.apply(animal);
        return v == null ? null : v.slug();
    }
    @Override public String coat(LivingEntity animal) { return bodies.model(animal, variant.apply(animal)); }
    @Override public double size(LivingEntity animal) { return bodies.size(animal, variant.apply(animal)); }

    /** Every second tick. */
    @Override public void run() {
        for (var all = suits.values().iterator(); all.hasNext();) {
            var suit = all.next();
            if (!suit.animal.isValid() || suit.tracker.isClosed()) {
                if (!suit.animal.isDead() || suit.tracker.isClosed()) all.remove();
                continue;
            }
            Location now = suit.animal.getLocation();
            double step = now.getWorld() != suit.last.getWorld() ? 0 : Math.hypot(now.getX() - suit.last.getX(), now.getZ() - suit.last.getZ()) / 2;
            suit.swimming = !suit.steed.swims() && suit.animal.isInWater() && !suit.animal.isOnGround();
            suit.last = now;
            var scale = suit.animal.getAttribute(Attribute.SCALE);
            // A small one takes more steps for the same ground.
            double small = scale == null ? 1 : Math.max(.4, scale.getBaseValue() / suit.steed.hidden);
            if (suit.animal instanceof org.bukkit.entity.Ageable age && !age.isAdult()) small *= .5;
            suit.moving = step > .012;
            suit.galloping = step > suit.steed.runFrom;
            suit.pace = (float) Math.clamp(step / (suit.steed.walkAt * small), .4, 2.2);
            suit.rush = (float) Math.clamp(step / (suit.steed.runAt * small), .6, 1.8);
        }
    }

    List<Lights.Lamp> lamps() {
        return suits.values().stream().filter(s -> s.steed == Steed.GREAT_SALAMANDER && s.animal.isValid())
                .map(s -> new Lights.Lamp(s.animal, roster.apply("sea_" + s.steed.slug()).light())).toList();
    }
}
