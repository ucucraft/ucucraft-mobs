package net.ucucraft.mobs.variant;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.random.RandomGenerator;

import net.ucucraft.mobs.variant.Roster.Variant;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * The rave crab throws a party. Every crab near it stops fighting, stands still and dances, and the
 * players around hear its note block song. When the rave crab dies or wanders off, the crabs
 * go back to normal. It turns up now and then beside a crab that has just spawned, with a few more
 * crabs of its own; {@code /mobs test rave_crab} calls one up.
 */
final class Rave implements Listener {
    static final String SLUG = "rave_crab";

    /**
     * The note block sequence the server's players sent: for each block, the right-clicks on the note
     * block (0 is F#3) and the repeater delay after it in redstone ticks (1 = 2 game ticks). Harp,
     * looping; 32 steps, 3.2 seconds a pass.
     */
    static final int[][] SEQUENCE = {
            {8, 2}, {16, 2}, {13, 2}, {13, 1},     // opening phrase
            {8, 2}, {8, 1}, {15, 2}, {11, 2},      // drop
            {11, 1}, {8, 2}, {8, 1}, {15, 2},      // turnaround
            {11, 2}, {11, 1}, {6, 2}, {6, 2},      // climb
            {10, 2}, {10, 1}, {11, 1}, {10, 1}};   // resolve
    private static final String[] CLICKS = {"F#3", "G3", "G#3", "A3", "A#3", "B3", "C4", "C#4", "D4", "D#4", "E4", "F4",
            "F#4", "G4", "G#4", "A4", "A#4", "B4", "C5", "C#5", "D5", "D#5", "E5", "F5", "F#5"};
    static final Map<String, String> CRAB_SEQUENCE = Map.of("harp", java.util.Arrays.stream(SEQUENCE)
            .map(b -> CLICKS[b[0]] + " .".repeat(b[1] - 1)).collect(java.util.stream.Collectors.joining(" ")));
    private static final Tune TUNE = Tune.of(2, CRAB_SEQUENCE);

    /** A party: its host and the crabs dancing with it. */
    private static final class Party {
        final LivingEntity host;
        final Set<UUID> crowd = new HashSet<>();
        BukkitTask music;
        int beat;

        Party(LivingEntity host) { this.host = host; }
    }

    private final JavaPlugin plugin;
    private final RandomGenerator random;
    private final Bodies bodies;
    private final Function<Entity, Variant> identify;
    private final Map<UUID, Party> parties = new HashMap<>();
    /** Dancer to the host it dances for. */
    private final Map<UUID, UUID> dancers = new HashMap<>();
    private Roster roster;
    private RegionalVariants variants;
    private BukkitTask ticker;
    /** The built-in tune, or the song file named in rave.song. */
    private Tune tune = TUNE;

    Rave(JavaPlugin plugin, RandomGenerator random, Bodies bodies, Function<Entity, Variant> identify) {
        this.plugin = plugin;
        this.random = random;
        this.bodies = bodies;
        this.identify = identify;
    }

    void use(RegionalVariants variants, Roster roster) {
        this.variants = variants;
        this.roster = roster;
        if (ticker == null) ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 10, 10);
        tune = song(config().getString("song", ""));
    }

    /** The Note Block Studio song in the plugin folder that rave.song names, or the built-in tune. */
    private Tune song(String name) {
        if (name == null || name.isBlank()) return TUNE;
        java.nio.file.Path folder = plugin.getDataFolder().toPath().toAbsolutePath().normalize();
        java.nio.file.Path file = folder.resolve(name).normalize();
        try {
            if (!file.startsWith(folder)) throw new java.io.IOException("outside the plugin folder");
            Tune song = Tune.nbs(java.nio.file.Files.readAllBytes(file));
            if (song.notes().isEmpty()) throw new java.io.IOException("no notes on vanilla instruments");
            plugin.getLogger().info("The rave crab plays " + name + ": " + song.notes().size() + " notes, " + song.ticks() / 20 + " s.");
            return song;
        } catch (java.io.IOException | RuntimeException e) {
            plugin.getLogger().warning("rave.song " + name + ": " + e.getMessage() + ". The rave crab plays its own tune.");
            return TUNE;
        }
    }

    private ConfigurationSection config() {
        var c = plugin.getConfig().getConfigurationSection("rave");
        return c != null ? c : plugin.getConfig().createSection("rave");
    }

    static boolean crab(Variant v) {
        return v != null && v.slug().endsWith("_crab");
    }

    /** A crab has just spawned: now and then a rave crab turns up beside it. */
    void maybe(LivingEntity crab, Variant v) {
        if (!crab(v) || SLUG.equals(v.slug()) || !config().getBoolean("enabled", true)) return;
        if (random.nextDouble() >= config().getDouble("chance", 0.04)) return;
        if (parties.values().stream().anyMatch(p -> p.host.getWorld() == crab.getWorld()
                && p.host.getLocation().distanceSquared(crab.getLocation()) < 64 * 64)) return;
        Variant host = roster.byId.get("sea_" + SLUG);
        if (host == null || !variants.installed(host)) return;
        Location at = crab.getLocation();
        variants.summon(host, at);
        var crabs = roster.byId.values().stream().filter(x -> crab(x) && !SLUG.equals(x.slug()) && variants.installed(x)).toList();
        if (crabs.isEmpty()) return;
        int extra = random.nextInt(config().getInt("guests.min", 2), config().getInt("guests.max", 5) + 1);
        for (int i = 0; i < extra; i++) {
            double angle = random.nextDouble(Math.PI * 2), distance = random.nextDouble(2, 5);
            Location spot = at.clone().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
            spot.setY(at.getWorld().getHighestBlockYAt(spot) + 1);
            if (Math.abs(spot.getY() - at.getY()) > 3) continue;
            variants.summon(crabs.get(random.nextInt(crabs.size())), spot);
        }
    }

    /** A rave crab is in the world, newly spawned or loaded again. */
    void host(LivingEntity host) {
        if (parties.containsKey(host.getUniqueId())) return;
        Party party = new Party(host);
        parties.put(host.getUniqueId(), party);
        double hear = config().getDouble("hear-radius", 32);
        float volume = (float) config().getDouble("volume", 0.8);
        party.music = tune.play(plugin, () -> host.isValid()
                ? new ArrayList<>(host.getLocation().getNearbyPlayers(hear)) : List.<Player>of(), 0, volume);
    }

    private void tick() {
        double radius = config().getDouble("radius", 16);
        for (var it = parties.values().iterator(); it.hasNext(); ) {
            Party party = it.next();
            if (!party.host.isValid() || party.host.isDead()) {
                end(party);
                it.remove();
                continue;
            }
            party.beat++;
            var present = new HashSet<UUID>();
            dance(party.host, party.beat);
            for (LivingEntity near : party.host.getLocation().getNearbyLivingEntities(radius)) {
                if (near == party.host || parties.containsKey(near.getUniqueId())) continue;
                UUID other = dancers.get(near.getUniqueId());
                if (other != null && !other.equals(party.host.getUniqueId())) continue;
                if (!crab(identify.apply(near))) continue;
                present.add(near.getUniqueId());
                if (party.crowd.add(near.getUniqueId())) join(near, party);
                dance(near, party.beat);
            }
            for (UUID gone : new ArrayList<>(party.crowd)) {
                if (present.contains(gone)) continue;
                party.crowd.remove(gone);
                dancers.remove(gone);
                if (Bukkit.getEntity(gone) instanceof LivingEntity left) leave(left);
            }
            if (party.beat % 2 == 0) notes(party.host.getLocation());
        }
    }

    private void join(LivingEntity crab, Party party) {
        dancers.put(crab.getUniqueId(), party.host.getUniqueId());
        if (crab instanceof Mob mob) mob.setTarget(null);
        bodies.hold(crab, "dance", true);
    }

    private void leave(LivingEntity crab) {
        bodies.hold(crab, "dance", false);
        if (crab instanceof Mob mob) mob.setAware(true);
    }

    /** Stand still, turn a little on every beat and hop now and then. */
    private void dance(LivingEntity crab, int beat) {
        if (crab instanceof Mob mob) {
            if (mob.isAware()) {
                mob.setTarget(null);
                mob.setAware(false);
                bodies.hold(crab, "dance", true);
            }
        }
        // An idle mob does not turn by itself, so a short teleport turns it; a hop on its own beat.
        if (beat % 4 == (crab.getUniqueId().hashCode() & 3) && crab.isOnGround()) {
            crab.setVelocity(crab.getVelocity().setY(.32));
        } else if (crab.isOnGround()) {
            Location turned = crab.getLocation();
            turned.setYaw(turned.getYaw() + (beat % 8 < 4 ? 30 : -30));
            crab.teleport(turned);
        }
    }

    private void notes(Location at) {
        var world = at.getWorld();
        for (int i = 0; i < 3; i++) {
            Location spot = at.clone().add(random.nextDouble(-2, 2), 1.2 + random.nextDouble(), random.nextDouble(-2, 2));
            world.spawnParticle(Particle.NOTE, spot, 0, random.nextInt(25) / 24.0, 0, 0, 1);
        }
    }

    private void end(Party party) {
        if (party.music != null) party.music.cancel();
        for (UUID id : party.crowd) {
            dancers.remove(id);
            if (Bukkit.getEntity(id) instanceof LivingEntity crab) leave(crab);
        }
        party.crowd.clear();
    }

    void stop() {
        parties.values().forEach(this::end);
        parties.clear();
        dancers.clear();
        if (ticker != null) ticker.cancel();
        ticker = null;
    }

    private boolean raving(Entity e) {
        return parties.containsKey(e.getUniqueId()) || dancers.containsKey(e.getUniqueId());
    }

    /** Nobody at the party picks a fight. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (raving(event.getEntity()) && event.getTarget() instanceof Player) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (raving(event.getDamager()) && event.getEntity() instanceof Player) event.setCancelled(true);
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        Party party = parties.remove(event.getEntity().getUniqueId());
        if (party != null) end(party);
        UUID host = dancers.remove(event.getEntity().getUniqueId());
        if (host != null && parties.get(host) != null) parties.get(host).crowd.remove(event.getEntity().getUniqueId());
    }
}
