package net.ucucraft.mobs.variant;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

import net.ucucraft.mobs.variant.Roster.Variant;
import org.bukkit.FluidCollisionMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * War bands: a group of players meets the mobs of the land they stand in, in squads with roles. A
 * band follows one of thirteen plans (a war band, an ambush, a raid from three sides, waves, a
 * pincer, stalkers, snipers, a horde...), and each squad comes from its own side and sometimes a
 * little later. A squad may come from a running event, the season or a land close by instead. Its
 * leaders, menders and captain depend on the local difficulty. The players' last bands are
 * remembered, so the next one brings other mobs and another plan. In sunlight only mobs that stand
 * it come. Squads arrive out of sight, off claimed and lit ground, and nobody is told they are coming.
 */
public final class Warbands {

    /** What a mob does in a band, and what it costs of the band's size. */
    enum Role {
        VANGUARD(1), ARCHER(1), FLANKER(1), SAPPER(1.5), BRUTE(2.5), MENDER(2), LEADER(2.5);

        final double cost;

        Role(double cost) { this.cost = cost; }
    }

    /** One squad of a plan: its mix of roles, the side it comes from (degrees from the band's heading),
     * its share of the band, how much farther out it starts and how many seconds after the first. */
    record Squad(Map<Role, Integer> mix, double bearing, double share, double farther, int delay) {}

    enum Plan {
        /** Fighters in front, archers behind them, creepers last. */
        WARBAND(List.of(new Squad(Map.of(Role.VANGUARD, 3, Role.BRUTE, 1), 0, .55, 0, 0),
                new Squad(Map.of(Role.ARCHER, 1), 20, .3, 6, 0),
                new Squad(Map.of(Role.SAPPER, 1), -15, .15, 4, 8))),
        /** Two flanks close in from the sides while archers shoot from behind the players. */
        AMBUSH(List.of(new Squad(Map.of(Role.FLANKER, 2, Role.VANGUARD, 1), 75, .38, 0, 0),
                new Squad(Map.of(Role.FLANKER, 2, Role.VANGUARD, 1), -75, .38, 0, 0),
                new Squad(Map.of(Role.ARCHER, 1), 180, .24, 4, 5))),
        /** Fast hunters with a big one behind them. */
        PACK(List.of(new Squad(Map.of(Role.FLANKER, 1), 0, .7, 0, 0),
                new Squad(Map.of(Role.BRUTE, 2, Role.VANGUARD, 1), 25, .3, 6, 6))),
        /** Creepers under escort, with a second escort on the side. */
        SIEGE(List.of(new Squad(Map.of(Role.SAPPER, 2, Role.VANGUARD, 1), 0, .5, 0, 0),
                new Squad(Map.of(Role.BRUTE, 1, Role.VANGUARD, 2), 40, .5, 2, 4))),
        /** A line of archers behind a screen of fighters. */
        SKIRMISH(List.of(new Squad(Map.of(Role.VANGUARD, 1, Role.FLANKER, 1), 0, .4, 0, 0),
                new Squad(Map.of(Role.ARCHER, 1), 0, .6, 8, 0))),
        /** Three squads at once from three sides. */
        RAID(List.of(new Squad(Map.of(Role.VANGUARD, 2, Role.FLANKER, 1), 0, .4, 0, 0),
                new Squad(Map.of(Role.VANGUARD, 1, Role.ARCHER, 1), 120, .3, 0, 0),
                new Squad(Map.of(Role.FLANKER, 1, Role.SAPPER, 1), -120, .3, 0, 0))),
        /** Wave after wave from one side. */
        WAVES(List.of(new Squad(Map.of(Role.VANGUARD, 2, Role.FLANKER, 1), 0, .35, 0, 0),
                new Squad(Map.of(Role.VANGUARD, 1, Role.ARCHER, 1), 15, .35, 2, 12),
                new Squad(Map.of(Role.BRUTE, 1, Role.SAPPER, 1, Role.VANGUARD, 1), -10, .3, 4, 24))),
        /** Fighters in front while hunters close in from behind. */
        PINCER(List.of(new Squad(Map.of(Role.VANGUARD, 2, Role.BRUTE, 1), 0, .55, 0, 0),
                new Squad(Map.of(Role.FLANKER, 2, Role.VANGUARD, 1), 180, .45, 0, 3))),
        /** Hunters one at a time from all around. */
        STALKERS(List.of(new Squad(Map.of(Role.FLANKER, 1), 0, .2, 0, 0),
                new Squad(Map.of(Role.FLANKER, 1), 140, .2, 0, 7),
                new Squad(Map.of(Role.FLANKER, 1), -100, .2, 0, 14),
                new Squad(Map.of(Role.FLANKER, 1, Role.VANGUARD, 1), 60, .2, 0, 21),
                new Squad(Map.of(Role.FLANKER, 1, Role.ARCHER, 1), -160, .2, 0, 28))),
        /** Archers far out on two sides while creepers and hunters walk in. */
        SNIPERS(List.of(new Squad(Map.of(Role.ARCHER, 1), 50, .35, 10, 0),
                new Squad(Map.of(Role.ARCHER, 1), -50, .35, 10, 0),
                new Squad(Map.of(Role.SAPPER, 1, Role.FLANKER, 1), 0, .3, 0, 6))),
        /** A crowd of fighters with hunters on its edges. */
        HORDE(List.of(new Squad(Map.of(Role.VANGUARD, 1), 0, .65, 0, 0),
                new Squad(Map.of(Role.FLANKER, 1), 35, .175, 2, 0),
                new Squad(Map.of(Role.FLANKER, 1), -35, .175, 2, 0))),
        /** The big ones in front and the rest behind them. */
        JUGGERNAUT(List.of(new Squad(Map.of(Role.BRUTE, 1), 0, .5, 0, 0),
                new Squad(Map.of(Role.VANGUARD, 1, Role.ARCHER, 1), 0, .5, 6, 5))),
        /** Creepers from three sides, one squad after another. */
        BLITZ(List.of(new Squad(Map.of(Role.SAPPER, 1), 0, .34, 0, 0),
                new Squad(Map.of(Role.SAPPER, 1, Role.FLANKER, 1), 120, .33, 0, 4),
                new Squad(Map.of(Role.SAPPER, 1, Role.FLANKER, 1), -120, .33, 0, 8)));

        final List<Squad> squads;

        Plan(List<Squad> squads) { this.squads = squads; }

        String key() { return name().toLowerCase(Locale.ROOT); }
    }

    /** Where squads may come from: the land underfoot, the events and the season here, and a land close by. */
    record Sources(List<Variant> land, List<Variant> event, List<Variant> season, List<Variant> near, boolean below) {
        Sources(List<Variant> land, List<Variant> event, List<Variant> season, boolean below) {
            this(land, event, season, List.of(), below);
        }

        List<Variant> all() {
            var found = new ArrayList<>(land);
            found.addAll(event);
            found.addAll(season);
            found.addAll(near);
            return found;
        }

        /** The land's own mobs. Everything else fills in only where the land has none. */
        Sources core() {
            return new Sources(land.isEmpty() ? all() : land, List.of(), List.of(), below);
        }
    }

    /** A mob picked for a squad, and whether it leads the band as its captain. */
    record Member(Variant variant, Role role, boolean captain) {}

    /** A squad as it will spawn: who, from which side and distance, and when. */
    record Muster(List<Member> members, double bearing, double distance, int delay) {}

    private final JavaPlugin plugin;
    private final RegionalVariants variants;
    private final Seasons seasons;
    private final RandomGenerator random;
    /** The kinds each player met in their last bands, newest last, and the plan of their last band. */
    private final Map<java.util.UUID, java.util.ArrayDeque<String>> met = new java.util.HashMap<>();
    private final Map<java.util.UUID, Plan> lastPlan = new java.util.HashMap<>();
    /** Where a squad may stand, and where players may meet one. */
    private Predicate<Location> ground = at -> true;
    /** Kinds to leave out while a band is drawn, and the plan it got. */
    private Set<String> stale = Set.of();
    private Plan drawn;

    Warbands(JavaPlugin plugin, RegionalVariants variants, Seasons seasons, RandomGenerator random) {
        this.plugin = plugin;
        this.variants = variants;
        this.seasons = seasons;
        this.random = random;
    }

    public void ground(Predicate<Location> ground) { this.ground = ground; }

    /** The role a mob takes in a band, or null when it does not join bands (mimics, rooted snappers). */
    static Role role(Variant v) {
        if (v.sea() || v.fauna() || v.plain() || v.mount()) return null;
        var moves = v.moves();
        Kin kin = v.kin();
        if (moves.contains(Move.HIDE) || kin == Kin.MIMIC || kin == Kin.SNAPPER || kin == Kin.BORER) return null;
        if (moves.contains(Move.RALLY)) return Role.LEADER;
        if (moves.contains(Move.MEND)) return Role.MENDER;
        if (kin == Kin.GOLEM || kin == Kin.TORTOISE || v.trait().equals("bulky")
                || moves.contains(Move.CHARGE) || moves.contains(Move.QUAKE)) return Role.BRUTE;
        if (v.species().equals("CREEPER")) return Role.SAPPER;
        if (v.elemental() || kin == Kin.HARPY || kin == Kin.IMP) return Role.ARCHER;
        if (kin == Kin.WASP || kin == Kin.ANTLION || kin == Kin.SALAMANDER || kin == Kin.SPORELING) return Role.FLANKER;
        return switch (v.species()) {
            case "SKELETON", "STRAY", "BOGGED" -> Role.ARCHER;
            case "SPIDER", "CAVE_SPIDER", "ENDERMAN" -> Role.FLANKER;
            default -> moves.contains(Move.POUNCE) || moves.contains(Move.DIVE) || moves.contains(Move.BLINK)
                    || moves.contains(Move.BURROW) ? Role.FLANKER : Role.VANGUARD;
        };
    }

    /** How many points of mobs a band gets: more players, a harder world and stronger players nearby. */
    public static double size(ConfigurationSection c, int players, double difficulty, org.bukkit.Difficulty world) {
        double people = c.getDouble("base-size", 3) + c.getDouble("per-player", 2) * Math.max(0, players - 1);
        double strength = Math.clamp(difficulty / 100.0, 0, 1.3);
        double scale = c.getDouble("least-scale", .7) + (c.getDouble("most-scale", 2) - c.getDouble("least-scale", .7)) * strength;
        double hardness = switch (world) {
            case PEACEFUL -> 0;
            case EASY -> c.getDouble("easy", .7);
            case NORMAL -> 1;
            case HARD -> c.getDouble("hard", 1.3);
        };
        return Math.min(c.getDouble("max-size", 30), people * scale * hardness);
    }

    /** The mobs that can come at this place. */
    Sources sources(Location at) {
        Roster roster = variants.roster();
        String biome = at.getBlock().getBiome().getKey().toString();
        String region = WorldHooks.region(at);
        boolean below = variants.underground(at, biome);
        var land = new ArrayList<Variant>();
        if (below) for (String pool : roster.cavePools(region, biome, at.getBlockY())) land.addAll(roster.members(pool));
        else land.addAll(roster.members(roster.land(region, biome)));
        var active = WorldHooks.events(at);
        if (below) active = active.stream().filter(RegionalVariants.BURIED::contains).toList();
        var event = new ArrayList<Variant>();
        boolean moon = !below && Roster.bloodMoon(at.getWorld().getFullTime(), plugin.getConfig().getInt("blood-moon-every", 3));
        for (String pool : roster.eventPools(active, moon)) event.addAll(roster.members(pool));
        String season = below ? null : seasons.here(at);
        return new Sources(usable(land), usable(event), usable(season == null ? List.of() : roster.members(season)),
                usable(below ? List.of() : roster.members(neighbour(at, roster.land(region, biome)))), below);
    }

    /** How far away another land still counts as a neighbour, in blocks. */
    private static final int[] REACH = {96, 192, 320};

    /** A land that begins within a few hundred blocks, or null. The longer and closer the border, the likelier it is drawn. */
    private String neighbour(Location at, String home) {
        var found = new ArrayList<String>();
        for (int distance : REACH) {
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4;
                String land = variants.roster().habitat(WorldHooks.region(at.clone().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance)));
                if (land != null && !land.equals(home)) found.add(land);
            }
        }
        return found.isEmpty() ? null : found.get(random.nextInt(found.size()));
    }

    /** Sunlight that burns the undead falls here: a clear day above ground, without an eclipse. */
    private static boolean sunny(Location at, boolean below) {
        long time = at.getWorld().getTime();
        return !below && (time < 12542 || time >= 23460) && !WorldHooks.events(at).contains("solar_eclipse");
    }

    /** What stands the sun: nothing that burns, and no endermen, who warp away from daylight. */
    static Sources sunproof(Sources sources) {
        Predicate<Variant> stays = v -> !v.burns() && !v.species().equals("ENDERMAN");
        return new Sources(sources.land().stream().filter(stays).toList(), sources.event().stream().filter(stays).toList(),
                sources.season().stream().filter(stays).toList(), sources.near().stream().filter(stays).toList(), sources.below());
    }

    private List<Variant> usable(List<Variant> found) {
        return found.stream().filter(v -> role(v) != null && variants.installed(v)).distinct().toList();
    }

    /** Draw a band of about this many points from these sources. Ranks: leader, mender and captain. */
    List<Muster> muster(Sources sources, double points, double difficulty, ConfigurationSection c) {
        return muster(sources, points, difficulty, c, Set.of(), Set.of());
    }

    /** As above, preferring kinds not in {@code avoidKinds} and a plan not in {@code avoidPlans}. */
    List<Muster> muster(Sources sources, double points, double difficulty, ConfigurationSection c,
                        Set<String> avoidKinds, Set<Plan> avoidPlans) {
        drawn = null;
        if (sources.all().isEmpty() || points < 1) return List.of();
        stale = avoidKinds;
        Plan plan = plan(sources, c, avoidPlans);
        drawn = plan;
        Sources core = sources.core();
        double heading = random.nextDouble(360);
        double near = sources.below() ? c.getDouble("cave-distance", 16) : c.getDouble("distance", 24);
        var used = new HashSet<Variant>();
        var musters = new ArrayList<Muster>();
        int cap = c.getInt("max-count", 30);
        int count = 0;
        // Ranks are paid for first, so a small band of strong players still gets its leader.
        var ranks = new ArrayList<Member>();
        if (difficulty >= c.getDouble("leader-from", 30)) {
            Variant leader = pick(core, Role.LEADER, used, false);
            if (leader != null) ranks.add(new Member(leader, Role.LEADER, difficulty >= c.getDouble("captain-from", 70)));
        }
        if (difficulty >= c.getDouble("mender-from", 50) && plan != Plan.PACK) {
            Variant mender = pick(core, Role.MENDER, used, false);
            if (mender != null) ranks.add(new Member(mender, Role.MENDER, false));
        }
        for (Member rank : ranks) points -= rank.role().cost;
        for (int i = 0; i < plan.squads.size(); i++) {
            Squad squad = plan.squads.get(i);
            var members = new ArrayList<Member>();
            if (i == 0) members.addAll(ranks);
            double left = Math.max(1, points * squad.share());
            boolean fromEvent = !sources.event().isEmpty() && random.nextDouble() < c.getDouble("event-share", .5);
            boolean fromSeason = !fromEvent && !sources.season().isEmpty() && random.nextDouble() < c.getDouble("season-share", 0);
            boolean fromNear = !fromEvent && !fromSeason && !sources.near().isEmpty()
                    && random.nextDouble() < c.getDouble("neighbour-share", .15);
            var from = fromEvent || fromSeason || fromNear ? new Sources(fromEvent ? sources.event() : fromSeason
                    ? sources.season() : sources.near(), List.of(), List.of(), sources.below()) : core;
            while (left > 0 && count + members.size() < cap) {
                Role role = draw(squad.mix(), from, used);
                Variant v = role == null ? null : pick(from, role, used, true);
                if (v == null) v = pick(core, Role.VANGUARD, used, true);
                // By day a land may have neither the squad's roles nor plain fighters left.
                if (v == null) v = any(core, used);
                if (v == null) break;
                members.add(new Member(v, role(v), false));
                left -= role(v).cost;
            }
            if (members.isEmpty()) continue;
            count += members.size();
            musters.add(new Muster(members, heading + squad.bearing() + random.nextDouble(-12, 12),
                    near + squad.farther() + random.nextDouble(-3, 3), squad.delay()));
            if (count >= cap) break;
        }
        // The strongest bands get reinforcements from behind the players.
        if (difficulty >= c.getDouble("reinforcements-from", 85) && count < cap) {
            var members = new ArrayList<Member>();
            double left = points * c.getDouble("reinforcement-share", .35);
            while (left > 0 && count + members.size() < cap) {
                Role role = draw(Map.of(Role.VANGUARD, 2, Role.ARCHER, 1, Role.FLANKER, 1), core, used);
                Variant v = role == null ? null : pick(core, role, used, true);
                if (v == null) break;
                members.add(new Member(v, role(v), false));
                left -= role(v).cost;
            }
            if (!members.isEmpty()) musters.add(new Muster(members, heading + 180 + random.nextDouble(-30, 30), near + 4,
                    c.getInt("reinforcement-delay", 25)));
        }
        stale = Set.of();
        return musters;
    }

    /** The plan of the band drawn last, for tests and the log. */
    Plan lastPlan() { return drawn; }

    /** A plan whose roles the land can fill, by the configured weights, other than the plans to avoid when possible. */
    private Plan plan(Sources sources, ConfigurationSection c, Set<Plan> avoid) {
        var all = sources.core().all();
        var possible = new EnumMap<Plan, Integer>(Plan.class);
        for (Plan plan : Plan.values()) {
            int weight = c.getInt("plans." + plan.key(), 1);
            if (weight <= 0) continue;
            // The first squad's main role has to exist here, or the plan is just another war band.
            Role main = plan.squads.getFirst().mix().entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
            if (all.stream().anyMatch(v -> role(v) == main)) possible.put(plan, weight);
        }
        if (possible.isEmpty()) return Plan.WARBAND;
        if (!possible.keySet().stream().allMatch(avoid::contains)) possible.keySet().removeAll(avoid);
        int roll = random.nextInt(possible.values().stream().mapToInt(Integer::intValue).sum());
        for (var e : possible.entrySet()) if ((roll -= e.getValue()) < 0) return e.getKey();
        return Plan.WARBAND;
    }

    /** A role from the squad's mix that these sources have, preferring roles that still offer a fresh kind. */
    private Role draw(Map<Role, Integer> mix, Sources from, Set<Variant> used) {
        var all = from.all();
        var present = mix.entrySet().stream().filter(e -> all.stream().anyMatch(v -> role(v) == e.getKey()))
                .sorted(Comparator.comparing(e -> e.getKey().ordinal())).toList();
        var lively = present.stream().filter(e -> all.stream().anyMatch(v -> role(v) == e.getKey()
                && !used.contains(v) && !stale.contains(v.slug()))).toList();
        if (!lively.isEmpty()) present = lively;
        if (present.isEmpty()) return null;
        int roll = random.nextInt(present.stream().mapToInt(Map.Entry::getValue).sum());
        for (var e : present) if ((roll -= e.getValue()) < 0) return e.getKey();
        return present.getFirst().getKey();
    }

    /**
     * A mob of this role, preferring kinds the band does not have yet and the players did not meet
     * in their last bands. Null when there is none.
     */
    private Variant pick(Sources from, Role role, Set<Variant> used, boolean repeat) {
        return pick(from.all().stream().filter(v -> role(v) == role).toList(), used, repeat);
    }

    /** A mob of any role but a leader's, with the same preferences. */
    private Variant any(Sources from, Set<Variant> used) {
        return pick(from.all().stream().filter(v -> role(v) != Role.LEADER).toList(), used, true);
    }

    private Variant pick(List<Variant> options, Set<Variant> used, boolean repeat) {
        if (options.isEmpty()) return null;
        var fresh = options.stream().filter(v -> !used.contains(v) && !stale.contains(v.slug())).toList();
        if (fresh.isEmpty()) fresh = options.stream().filter(v -> !used.contains(v)).toList();
        if (fresh.isEmpty() && !repeat) return null;
        Variant v = Roster.pick(fresh.isEmpty() ? options : fresh, random);
        used.add(v);
        return v;
    }

    /** What {@link #raise} returns where the land has no mobs of its own. */
    public static final int NO_MOBS = -1;

    /**
     * Raise a band on these players. Squads that come later spawn around where the players are by
     * then. Each mob is handed to {@code spawned}. Returns how many mobs are here or on their way: 0
     * when none can come now, because the sun burns this land's mobs or there is nowhere for them to
     * stand, and {@link #NO_MOBS} where the land has none.
     *
     * @param anywhere bring the band even when the players stand on claimed or lit ground (an operator's order)
     */
    public int raise(List<Player> players, double points, double difficulty, ConfigurationSection c, boolean anywhere,
                     BiConsumer<LivingEntity, Boolean> spawned) {
        if (players.isEmpty()) return 0;
        Location centre = centre(players);
        var sources = sources(centre);
        if (sources.all().isEmpty()) return NO_MOBS;
        if (sunny(centre, sources.below())) sources = sunproof(sources);
        var avoidKinds = new HashSet<String>();
        var avoidPlans = java.util.EnumSet.noneOf(Plan.class);
        for (Player p : players) {
            var seen = met.get(p.getUniqueId());
            if (seen != null) avoidKinds.addAll(seen);
            Plan last = lastPlan.get(p.getUniqueId());
            if (last != null) avoidPlans.add(last);
        }
        var musters = muster(sources, points, difficulty, c, avoidKinds, avoidPlans);
        int total = 0;
        for (Muster muster : musters) if (muster.delay() <= 0) total += arrive(players, muster, true, spawned);
        // Nowhere to stand for the first squads: the band stays away, and nobody has met it.
        if (total == 0) return 0;
        for (Muster muster : musters) {
            if (muster.delay() <= 0) continue;
            total += muster.members().size();
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> arrive(players, muster, anywhere, spawned), muster.delay() * 20L);
        }
        int memory = Math.max(0, c.getInt("memory", 6));
        for (Player p : players) {
            var seen = met.computeIfAbsent(p.getUniqueId(), k -> new java.util.ArrayDeque<>());
            for (Muster m : musters) for (Member x : m.members()) {
                seen.remove(x.variant().slug());
                seen.addLast(x.variant().slug());
            }
            while (seen.size() > memory) seen.removeFirst();
            if (drawn != null) lastPlan.put(p.getUniqueId(), drawn);
        }
        plugin.getLogger().info(String.format(Locale.ROOT, "War band (%s) for %d player(s) near %d %d %d, difficulty %.0f, %.1f points: %s",
                drawn == null ? "-" : drawn.key(), players.size(), centre.getBlockX(), centre.getBlockY(), centre.getBlockZ(), difficulty, points,
                String.join(" | ", musters.stream().map(m -> (m.delay() > 0 ? "+" + m.delay() + "s " : "") + String.join(", ",
                        m.members().stream().map(x -> x.variant().slug() + (x.captain() ? " (captain)" : "")).toList())).toList())));
        return total;
    }

    /** Bring a squad to the players it can still meet: later squads leave those alone who reached home or a lit place. */
    private int arrive(List<Player> players, Muster muster, boolean anywhere, BiConsumer<LivingEntity, Boolean> spawned) {
        var here = players.stream().filter(p -> p.isOnline() && !p.isDead() && p.getWorld() == players.getFirst().getWorld()
                && (anywhere || ground.test(p.getLocation()))).toList();
        if (here.isEmpty()) return 0;
        Location centre = centre(here);
        boolean below = variants.underground(centre, centre.getBlock().getBiome().getKey().toString());
        return place(here, muster, centre, below, ground, spawned);
    }

    private int place(List<Player> here, Muster muster, Location centre, boolean below, Predicate<Location> ground,
                      BiConsumer<LivingEntity, Boolean> spawned) {
        Location site = site(centre, muster.bearing(), muster.distance(), below, here, ground);
        if (site == null) {
            plugin.getLogger().fine("A squad found nowhere to stand near " + centre.getBlockX() + " " + centre.getBlockZ() + " and stayed away.");
            return 0;
        }
        int arrived = 0;
        for (Member member : muster.members()) {
            Location at = spread(site, below, ground);
            LivingEntity mob = variants.raise(member.variant(), at);
            if (mob == null) continue;
            arrived++;
            if (member.captain()) captain(mob);
            hunt(mob, here);
            spawned.accept(mob, member.captain());
        }
        return arrived;
    }

    /** The mobs of an invasion's theme that can come here now: whole pools, bodies (wasp, golem) and species. */
    public List<Variant> army(ConfigurationSection theme, Location at) {
        var pools = theme.getStringList("pools");
        var bodies = theme.getStringList("bodies");
        var species = theme.getStringList("species");
        var found = usable(variants.roster().byId.values().stream().filter(v -> pools.contains(v.pool())
                || v.kin() != null && bodies.contains(v.kin().name().toLowerCase(Locale.ROOT))
                || v.kin() == null && species.contains(v.species())).toList());
        var sources = new Sources(found, List.of(), List.of(), false);
        return sunny(at, false) ? sunproof(sources).land() : found;
    }

    /** Light from lamps and torches up to which an army still forms up. */
    private static final int TORCHLIGHT = 7;

    /**
     * One wave of an invasion on these players: every squad at once, on the surface and on claimed ground
     * too. With {@code warlord} above zero its strongest mob has that many times its health.
     */
    public int invade(List<Player> players, List<Variant> army, double points, double difficulty, ConfigurationSection c,
                      double warlord, BiConsumer<LivingEntity, Boolean> spawned) {
        if (players.isEmpty() || army.isEmpty()) return 0;
        Location centre = centre(players);
        Predicate<Location> open = at -> at.getBlock().getLightFromBlocks() <= TORCHLIGHT;
        int total = 0;
        if (warlord > 0) {
            Variant chief = army.stream().filter(v -> role(v) == Role.LEADER).findFirst()
                    .orElseGet(() -> army.stream().filter(v -> role(v) == Role.BRUTE).findFirst().orElse(army.getFirst()));
            var alone = new Muster(List.of(new Member(chief, role(chief), false)), random.nextDouble(360), c.getDouble("distance", 24), 0);
            total += place(players, alone, centre, false, open, (mob, captain) -> {
                var health = mob.getAttribute(Attribute.MAX_HEALTH);
                if (health != null) {
                    health.setBaseValue(Math.min(1024, health.getBaseValue() * warlord));
                    mob.setHealth(health.getValue());
                }
                var knockback = mob.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
                if (knockback != null) knockback.setBaseValue(.8);
                spawned.accept(mob, true);
            });
        }
        for (Muster muster : muster(new Sources(army, List.of(), List.of(), false), points, difficulty, c)) {
            total += place(players, muster, centre, false, open, (mob, captain) -> spawned.accept(mob, false));
        }
        return total;
    }

    private static Location centre(List<Player> players) {
        double x = 0, y = 0, z = 0;
        for (Player p : players) {
            x += p.getX();
            y += p.getY();
            z += p.getZ();
        }
        int n = players.size();
        return new Location(players.getFirst().getWorld(), x / n, y / n, z / n);
    }

    /** A captain is tougher and stands its ground. */
    private void captain(LivingEntity mob) {
        var health = mob.getAttribute(Attribute.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(health.getBaseValue() * plugin.getConfig().getDouble("events.swarm.captain-health", 1.6));
            mob.setHealth(health.getValue());
        }
        var knockback = mob.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
        if (knockback != null) knockback.setBaseValue(Math.max(knockback.getBaseValue(), .6));
    }

    /**
     * Head for the nearest player, from farther away than a mob would notice them. An enderman only
     * comes along: like any other it leaves people alone until somebody looks at it or hits it.
     */
    private static void hunt(LivingEntity entity, List<Player> players) {
        if (entity instanceof Enderman) return;
        var range = entity.getAttribute(Attribute.FOLLOW_RANGE);
        if (range != null) range.setBaseValue(Math.max(range.getBaseValue(), 48));
        if (!(entity instanceof Mob mob)) return;
        players.stream().min(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(entity.getLocation())))
                .ifPresent(mob::setTarget);
    }

    /** Somewhere to stand on that side, off claimed and lit ground and preferably out of every player's sight. */
    private Location site(Location centre, double bearing, double distance, boolean below, List<Player> players, Predicate<Location> ground) {
        World world = centre.getWorld();
        Location fallback = null;
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = Math.toRadians(bearing + random.nextDouble(-20, 20) * attempt / 8.0);
            double d = distance + random.nextDouble(-3, 3);
            int x = (int) Math.floor(centre.getX() + Math.cos(angle) * d);
            int z = (int) Math.floor(centre.getZ() + Math.sin(angle) * d);
            if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
            Location spot = below ? cave(world, x, centre.getBlockY(), z) : surface(world, x, z);
            if (spot == null || !world.getWorldBorder().isInside(spot)) continue;
            double tooClose = plugin.getConfig().getDouble("events.swarm.min-player-distance", 12);
            if (players.stream().anyMatch(p -> p.getLocation().distanceSquared(spot) < tooClose * tooClose)) continue;
            if (!spot.getNearbyPlayers(tooClose).isEmpty() || !ground.test(spot)) continue;
            if (players.stream().noneMatch(p -> sees(p, spot))) return spot;
            if (fallback == null) fallback = spot;
        }
        return fallback;
    }

    private static boolean sees(Player player, Location spot) {
        Location eye = player.getEyeLocation();
        var target = spot.clone().add(0, 1.2, 0);
        var direction = target.toVector().subtract(eye.toVector());
        double length = direction.length();
        if (length < .1) return true;
        return eye.getWorld().rayTraceBlocks(eye, direction.normalize(), length, FluidCollisionMode.NEVER, true) == null;
    }

    private static Location surface(World world, int x, int z) {
        Block ground = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        return standable(ground) ? ground.getLocation().add(.5, 1, .5) : null;
    }

    /** A floor within a few blocks of the players' height, in the dark. */
    private static Location cave(World world, int x, int y, int z) {
        for (int dy = 0; dy <= 8; dy++) {
            for (int sign : new int[]{-1, 1}) {
                Block ground = world.getBlockAt(x, y + sign * dy - 1, z);
                if (standable(ground) && ground.getRelative(0, 1, 0).getLightFromSky() == 0) return ground.getLocation().add(.5, 1, .5);
                if (dy == 0) break;
            }
        }
        return null;
    }

    private static boolean standable(Block ground) {
        Block feet = ground.getRelative(0, 1, 0), head = ground.getRelative(0, 2, 0);
        Material type = ground.getType();
        return type.isSolid() && !type.name().endsWith("LEAVES") && type != Material.MAGMA_BLOCK
                && feet.isPassable() && !feet.isLiquid() && head.isPassable() && !head.isLiquid()
                && feet.getType() != Material.POWDER_SNOW && feet.getType() != Material.FIRE;
    }

    /** A place near the squad's site, so a squad does not stand in one block. */
    private Location spread(Location site, boolean below, Predicate<Location> ground) {
        World world = site.getWorld();
        for (int attempt = 0; attempt < 4; attempt++) {
            int x = site.getBlockX() + random.nextInt(-3, 4), z = site.getBlockZ() + random.nextInt(-3, 4);
            Location spot = below ? cave(world, x, site.getBlockY(), z) : surface(world, x, z);
            if (spot != null && Math.abs(spot.getY() - site.getY()) <= 3 && ground.test(spot)) return spot;
        }
        return site.clone();
    }
}
