package net.ucucraft.mobs.variant;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.random.RandomGenerator;

/** Index the generated content once. Event order is independent of Weather's iteration order. */
final class Roster {
    /** Role is "-" for mobs that keep their native AI, "elemental" for throwers, "sea" for open-water
     * life, "plain" for everyday clothes, "fauna" for animals and the name of a Kin for a body of its own. Light is the block light it gives off, and flare what a burning fuse
     * raises it to, zero for no change. Small and large bound the share of its drawn size. */
    record Variant(String id, String pool, String species, String trait, String slug, String role, int weight, int light, String spawn, List<Move> moves,
                   double small, double large, int flare, List<String> morphs) {
        /** How this one turned out. The same mob keeps its size after a reload, and most are close to the middle. */
        double size(UUID id) {
            var dice = new SplittableRandom(id.getMostSignificantBits() ^ id.getLeastSignificantBits());
            return small + (large - small) * (dice.nextDouble() + dice.nextDouble()) / 2;
        }
        /** Null for a body that follows a vanilla mob. */
        Kin kin() { return Kin.of(role); }
        String model() { return "sea_" + slug; }
        List<String> models() {
            var names = new ArrayList<>(List.of(model()));
            for (String coat : morphs) names.add(model() + "__" + coat);
            return names;
        }

        /** The first two coats favour sunlit and dark water. The last is rare everywhere. */
        String morph(UUID id, Collection<String> habitat) {
            if (morphs.isEmpty()) return model();
            var dice = new SplittableRandom(id.getLeastSignificantBits());
            if (dice.nextInt(64) == 0) return model() + "__" + morphs.getLast();
            if (morphs.size() == 1) return model();
            int pick = dice.nextInt(morphs.size() + 2);
            if (pick < 2 && morphs.size() > 2) {
                if (habitat.contains("storm") || habitat.contains("deep") || habitat.contains("cold")) return model() + "__" + morphs.get(1);
                if (habitat.contains("warm")) return model() + "__" + morphs.getFirst();
            }
            return pick < 3 ? model() : model() + "__" + morphs.get(pick - 3);
        }

        boolean elemental() { return role.equals("elemental"); }
        boolean sea() { return role.equals("sea"); }
        boolean salamander() { return role.equals("salamander"); }
        boolean fauna() { return role.equals("fauna"); }
        boolean mount() { return role.equals("mount"); }
        boolean plain() { return role.equals("plain"); }
        boolean voiced() { return kin() != null; }
        /**
         * Whether the sun sets it alight. The same rule gives PreventSunburn in tools/build_pack.py: undead
         * bodies burn, except husks, creatures of their own (golems, newts, sprites), the crews of black
         * sails and the mobs of a sandstorm, which hides the sun.
         */
        boolean burns() {
            return role.equals("-") && UNDEAD.contains(species) && !pool.equals("sandstorm") && !pool.equals("black_sails");
        }
    }
    private static final Set<String> UNDEAD = Set.of("ZOMBIE", "ZOMBIE_VILLAGER", "DROWNED", "SKELETON", "STRAY", "BOGGED");
    /** Pools that Weather's calendar selects rather than a running event. */
    static final Set<String> SEASONS = Set.of("spring", "summer", "autumn", "winter");
    private record Key(String pool, String species) {}
    private final Map<Key, List<Variant>> pools = new HashMap<>();
    private final Map<String, String> regions = new HashMap<>();
    private final Map<String, String> biomes = new HashMap<>();
    /** Cave biome to its own pool. "any" applies everywhere underground and "deep" below Y 0. */
    private final Map<String, String> caves = new HashMap<>();
    private final Map<Key, List<Variant>> animals = new HashMap<>();
    private final Set<String> fauna = new HashSet<>();
    private final Map<String, List<Variant>> everyday = new HashMap<>();
    private final Map<String, List<Variant>> waters = new HashMap<>();
    final Map<String, Variant> byId = new LinkedHashMap<>();
    /** The place column of each mob, which says how it is found. */
    private final Map<String, String> homes = new HashMap<>();
    private final Set<String> species = new HashSet<>();
    private final Set<String> events = new LinkedHashSet<>();
    /** Every fighting mob of a land, cave, event or season pool, whatever it replaces. */
    private final Map<String, List<Variant>> members = new HashMap<>();

    Roster(InputStream source) {
        try (var reader = new BufferedReader(new InputStreamReader(source, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                String[] row = line.split("\t");
                Variant v = new Variant(row[0], row[1], row[3], row[4], row[5], row[6], Integer.parseInt(row[8]),
                        Integer.parseInt(row[9]), row[10], row[11].equals("-") ? List.of()
                        : Arrays.stream(row[11].split(",")).map(m -> Move.valueOf(m.toUpperCase(Locale.ROOT))).toList(),
                        Double.parseDouble(row[12].split(",")[0]), Double.parseDouble(row[12].split(",")[1]), Integer.parseInt(row[13]),
                        row[14].equals("-") ? List.of() : List.of(row[14].split(",")));
                if (byId.put(v.id(), v) != null) throw new IllegalArgumentException(v.id());
                homes.put(v.id(), row[2]);
                if (row[2].equals("-")) continue;
                if (row[2].startsWith("~")) {
                    waters.computeIfAbsent(row[2].substring(1), k -> new ArrayList<>()).add(v);
                    continue;
                }
                if (v.fauna()) {
                    fauna.add(v.species());
                    animals.computeIfAbsent(new Key(row[2].substring(1), v.species()), k -> new ArrayList<>()).add(v);
                    continue;
                }
                if (v.plain()) {
                    species.add(v.species());
                    everyday.computeIfAbsent(v.species(), k -> new ArrayList<>()).add(v);
                    continue;
                }
                // An elemental has no native counterpart, so it takes the place of the listed spawns.
                for (String replaced : row[7].split(",")) {
                    species.add(replaced);
                    pools.computeIfAbsent(new Key(v.pool(), replaced), k -> new ArrayList<>()).add(v);
                }
                members.computeIfAbsent(v.pool(), k -> new ArrayList<>()).add(v);
                if (row[2].equals("*")) { if (!SEASONS.contains(v.pool())) events.add(v.pool()); }
                else if (row[2].startsWith("^")) caves.put(row[2].substring(1), v.pool());
                else for (String region : row[2].split(",")) regions.put(region, v.pool());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void biome(String biome, String pool) {
        biomes.put("minecraft:" + biome, pool);
    }

    boolean eligible(String type) {
        return species.contains(type);
    }

    List<Variant> regional(String region, String biome, String type) {
        var pool = options(regions.get(region), type);
        return pool.isEmpty() ? options(biomes.get(biome), type) : pool;
    }

    /** The land a place belongs to, or null. */
    String land(String region, String biome) {
        String own = regions.get(region);
        return own != null ? own : biomes.get(biome);
    }

    /** The place column: a list of regions, or a pool behind one of the signs in roster.txt. */
    String home(Variant v) { return homes.get(v.id()); }
    /** The map regions that share a land pool, in alphabetical order. */
    List<String> regionsOf(String pool) {
        return regions.entrySet().stream().filter(e -> e.getValue().equals(pool)).map(Map.Entry::getKey).sorted().toList();
    }

    /** The land pool of a map region, or null. */
    String habitat(String region) { return region == null ? null : regions.get(region); }
    boolean landPool(String pool) { return regions.containsValue(pool) || biomes.containsValue(pool); }
    boolean cavePool(String pool) { return caves.containsValue(pool); }
    boolean eventPool(String pool) { return events.contains(pool); }

    boolean animal(String type) { return fauna.contains(type); }

    List<Variant> fauna(String region, String biome, String type) {
        var pool = animals.get(new Key(regions.get(region), type));
        return pool != null ? pool : animals.getOrDefault(new Key(biomes.get(biome), type), List.of());
    }

    boolean cave(String biome) {
        return caves.containsKey(biome.substring(biome.indexOf(':') + 1)) || biome.equals("minecraft:deep_dark");
    }

    /** General cave mobs, plus the kinds that belong to this cave biome, to the deep and to a region of geodes. */
    List<Variant> underground(String region, String biome, int y, String type) {
        var found = new ArrayList<>(options(caves.get("any"), type));
        String own = caves.get(biome.substring(biome.indexOf(':') + 1));
        if (own != null) found.addAll(options(own, type));
        if (y < 0 || biome.equals("minecraft:deep_dark")) found.addAll(options(caves.get("deep"), type));
        if ("geodehaven".equals(regions.get(region))) found.addAll(options("geodehaven", type));
        return found;
    }

    /** All the mobs of a pool, of every species. */
    List<Variant> members(String pool) {
        return pool == null ? List.of() : members.getOrDefault(pool, List.of());
    }

    /** The pools that hold mobs at this place underground, as in {@link #underground}. */
    List<String> cavePools(String region, String biome, int y) {
        var found = new ArrayList<String>();
        if (caves.get("any") != null) found.add(caves.get("any"));
        String own = caves.get(biome.substring(biome.indexOf(':') + 1));
        if (own != null) found.add(own);
        if ((y < 0 || biome.equals("minecraft:deep_dark")) && caves.get("deep") != null) found.add(caves.get("deep"));
        if ("geodehaven".equals(regions.get(region))) found.add("geodehaven");
        return found;
    }

    /** The pools of the events running here, in roster order. */
    List<String> eventPools(Collection<String> active, boolean moon) {
        var found = new ArrayList<String>();
        for (String key : events) {
            if (active.contains(key) || (key.equals("blood_moon") && moon)
                    || (key.equals("volcanic_eruption") && active.contains("global_volcanic_eruption"))) found.add(key);
        }
        return found;
    }

    /** Other clothes for an ordinary mob of this kind. */
    List<Variant> everyday(String type) {
        return everyday.getOrDefault(type, List.of());
    }

    List<Variant> options(String pool, String type) {
        return pools.getOrDefault(new Key(pool, type), List.of());
    }

    /** Sea life for any of the given waters, such as open, cold and deep. */
    List<Variant> waters(Collection<String> kinds) {
        var found = new ArrayList<Variant>();
        for (String kind : kinds) found.addAll(waters.getOrDefault(kind, List.of()));
        return found;
    }

    static Variant pick(List<Variant> options, RandomGenerator random) {
        int roll = random.nextInt(options.stream().mapToInt(Variant::weight).sum());
        for (Variant v : options) if ((roll -= v.weight()) < 0) return v;
        throw new IllegalStateException("empty weights");
    }

    /** The season's own kinds for this species, empty when the season has no pool. */
    List<Variant> season(String season, String type) {
        return season == null ? List.of() : options(season, type);
    }

    List<Variant> event(Collection<String> active, boolean moon, String type) {
        for (String key : events) {
            if (active.contains(key) || (key.equals("blood_moon") && moon)
                    || (key.equals("volcanic_eruption") && active.contains("global_volcanic_eruption"))) {
                var matches = options(key, type);
                if (!matches.isEmpty()) return matches;
            }
        }
        return List.of();
    }

    static boolean bloodMoon(long fullTime, int every) {
        long time = Math.floorMod(fullTime, 24000L);
        long day = Math.floorDiv(fullTime, 24000L);
        return every > 0 && time >= 13000 && time < 23000 && Math.floorMod(day, 8L * every) == 0;
    }
}
