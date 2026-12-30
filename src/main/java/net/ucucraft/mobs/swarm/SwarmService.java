package net.ucucraft.mobs.swarm;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.random.RandomGenerator;

import eu.northsoft.bettermob.api.BetterMobAPI;
import net.ucucraft.mobs.cluster.ClusterFinder;
import net.ucucraft.mobs.cluster.PlayerCluster;
import net.ucucraft.mobs.difficulty.DifficultyService;
import net.ucucraft.mobs.mob.MobTags;
import net.ucucraft.mobs.mob.MobTags.Origin;
import net.ucucraft.mobs.scaling.SpawnGuard;
import net.ucucraft.mobs.variant.Warbands;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Encounters: every few seconds a group of players out in the wild may meet a war band of the land's own
 * mobs (see {@link Warbands}), by day as well as by night. It is likely for players on new ground (see
 * {@link Explorers}) and rare for those who stay where they were, and it never happens on country land or
 * in artificial light (see {@link Grounds}). Its size follows the number of players, the world's difficulty and the
 * local difficulty, which comes from the era and gear of the players nearby. Nobody is told it is
 * coming. Its mobs are tagged {@link Origin#SWARM} and carry a reward table, so killing them drops
 * class scrolls and runesmith runes. Where the land has no mobs of its own the configured types come.
 */
public final class SwarmService {

    private final JavaPlugin plugin;
    private final ClusterFinder clusters;
    private final BetterMobAPI engine;
    private final MobTags tags;
    private final SpawnGuard guard;
    private final DifficultyService difficulty;
    private final RandomGenerator random;
    private final Grounds grounds;
    private final Explorers explorers = new Explorers();
    /** When each player may meet the next band, in milliseconds. */
    private final Map<UUID, Long> rested = new HashMap<>();
    private Warbands warbands;

    /** How often positions are noted for {@link Explorers}: a sprinter crosses a cube in about 6 seconds. */
    private static final long TRAIL_TICKS = 40;
    /** Players this close to the one a band comes for meet it together. */
    private static final double COMPANY = 48;

    private BukkitTask task, trail;
    private ConfigurationSection config;
    private boolean enabled = true;
    private long intervalTicks = 20L * 30;
    private double linkRadius = 160.0;
    private int minPlayers = 1;
    private double settledChance = .01, exploringChance = .15;
    private int newGround = 6;
    private long restMillis = 240_000L;
    private List<String> mobs = List.of();
    private double spawnRadius = 12.0;
    private String rewardTable = "swarm";

    public SwarmService(JavaPlugin plugin, ClusterFinder clusters, BetterMobAPI engine, MobTags tags,
                        SpawnGuard guard, DifficultyService difficulty, Grounds grounds, RandomGenerator random) {
        this.plugin = plugin;
        this.clusters = clusters;
        this.engine = engine;
        this.tags = tags;
        this.guard = guard;
        this.difficulty = difficulty;
        this.grounds = grounds;
        this.random = random;
    }

    public void warbands(Warbands warbands) {
        this.warbands = warbands;
        warbands.ground(grounds);
    }

    public void reload(ConfigurationSection section) {
        config = section;
        enabled = section.getBoolean("enabled", true);
        intervalTicks = Math.max(1L, section.getLong("check-seconds", 30)) * 20L;
        ConfigurationSection cluster = section.getConfigurationSection("cluster");
        linkRadius = (cluster != null ? cluster.getDouble("radius-chunks", 10) : 10) * 16.0;
        minPlayers = Math.max(1, cluster != null ? cluster.getInt("min-players", 1) : 1);
        settledChance = section.getDouble("chance.settled", .01);
        exploringChance = section.getDouble("chance.exploring", .15);
        newGround = section.getInt("chance.new-ground", 6);
        restMillis = Math.max(0, section.getLong("rest-seconds", 240)) * 1000L;
        grounds.reload(section.getInt("claim-margin-chunks", 1), section.getInt("max-block-light", 0));
        mobs = section.getStringList("mobs");
        spawnRadius = section.getDouble("spawn-radius", 12.0);
        rewardTable = section.getString("reward-table", "swarm");
        reschedule();
    }

    public void stop() {
        if (task != null) task.cancel();
        if (trail != null) trail.cancel();
        task = trail = null;
    }

    private void reschedule() {
        stop();
        if (!enabled) return;
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, intervalTicks, intervalTicks);
        trail = plugin.getServer().getScheduler().runTaskTimer(plugin, this::follow, TRAIL_TICKS, TRAIL_TICKS);
    }

    private void follow() {
        long now = System.currentTimeMillis();
        for (Player p : plugin.getServer().getOnlinePlayers())
            if (fighting(p)) explorers.visit(p.getUniqueId(), p.getWorld().getName(), p.getLocation().getBlockX(),
                    p.getLocation().getBlockY(), p.getLocation().getBlockZ(), now);
    }

    private void tick() {
        long now = System.currentTimeMillis();
        explorers.keep(plugin.getServer().getOnlinePlayers().stream().map(Player::getUniqueId).toList());
        rested.values().removeIf(until -> until <= now);
        for (World world : plugin.getServer().getWorlds()) {
            if (world.getDifficulty() == Difficulty.PEACEFUL || !Boolean.TRUE.equals(world.getGameRuleValue(GameRules.SPAWN_MOBS))) continue;
            for (PlayerCluster cluster : clusters.find(world, linkRadius, minPlayers)) {
                var open = cluster.members().stream().filter(p -> fighting(p) && !p.isGliding() && !p.isFlying()
                        && !rested.containsKey(p.getUniqueId()) && grounds.test(p.getLocation())).toList();
                if (open.isEmpty()) continue;
                // The band comes for whoever is farthest into new ground, and for the people at their side.
                Player lead = open.stream().max(Comparator.comparingDouble(p -> explorers.score(p.getUniqueId(), newGround, now))).orElseThrow();
                if (random.nextDouble() >= chance(settledChance, exploringChance, explorers.score(lead.getUniqueId(), newGround, now))) continue;
                var company = around(lead, open);
                if (raise(company, false) > 0) for (Player p : company) rested.put(p.getUniqueId(), now + restMillis);
            }
        }
    }

    /** The chance of a band at one check, from the settled one to the exploring one. */
    static double chance(double settled, double exploring, double score) {
        return settled + (exploring - settled) * Math.clamp(score, 0, 1);
    }

    private static List<Player> around(Player lead, List<Player> players) {
        return players.stream().filter(p -> p.getLocation().distanceSquared(lead.getLocation()) <= COMPANY * COMPANY).toList();
    }

    private static boolean fighting(Player player) {
        return switch (player.getGameMode()) {
            case SURVIVAL, ADVENTURE -> !player.isDead();
            default -> false;
        };
    }

    /** Forces an encounter on the player and those close by, wherever they stand. Returns false when nothing could come. */
    public boolean forceAt(Player player) {
        return raise(around(player, player.getWorld().getPlayers()), true) > 0;
    }

    private int raise(List<Player> players, boolean anywhere) {
        Location centre = players.getFirst().getLocation();
        double local = difficulty.localDifficulty(centre);
        double points = Warbands.size(config, players.size(), local, centre.getWorld().getDifficulty());
        if (points < 1) return 0;
        String captainTable = config.getString("captain-reward-table", rewardTable);
        int coming = warbands == null ? Warbands.NO_MOBS : warbands.raise(players, points, local, config, anywhere,
                (mob, captain) -> tags.setRewardTable(mob, captain ? captainTable : rewardTable));
        return coming == Warbands.NO_MOBS ? fallback(centre, (int) Math.round(points)) : coming;
    }

    /** The configured types around the players, where the land has no mobs of its own. */
    private int fallback(Location centre, int count) {
        if (mobs.isEmpty()) return 0;
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            String type = mobs.get(random.nextInt(mobs.size()));
            double angle = random.nextDouble() * Math.PI * 2, distance = spawnRadius * (.6 + .4 * random.nextDouble());
            Location at = centre.clone().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
            if (!grounds.test(at)) continue;
            Entity entity = guard.spawn(engine, type, at, Origin.SWARM);
            if (entity != null) {
                spawned++;
                tags.setRewardTable(entity, rewardTable);
            }
        }
        return spawned;
    }
}
