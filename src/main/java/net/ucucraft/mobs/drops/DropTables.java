package net.ucucraft.mobs.drops;

import org.bukkit.configuration.ConfigurationSection;

import java.util.*;
import java.util.random.RandomGenerator;

/**
 * drops.yml, parsed: the species and place layers of docs/DROPS.md and the hardship, artifact, gear and
 * relic layers of docs/RELICS.md. {@link #roll} turns one kill into a list of {@link Loot}.
 * Nothing here touches the server, so the whole roll can be tested.
 */
public final class DropTables {

    /** An item and its amount, written "ID" or "ID 2-4". */
    record Spec(String id, int min, int max) {
        static Spec parse(String text) {
            if (text == null || text.isBlank()) return null;
            String[] part = text.trim().split("\\s+");
            int[] range = part.length > 1 ? range(part[1]) : null;
            return range == null ? new Spec(part[0], 0, 0) : new Spec(part[0], range[0], range[1]);
        }
        boolean counted() { return min > 0; }
        int amount(RandomGenerator r) { return counted() ? r.nextInt(min, max + 1) : 1; }
    }

    record Odds(double common, int min, int max, double trophy, int places, double cosmetic) {}
    record Species(Tier tier, Spec common, Spec trophy, boolean rare) {}
    record Step(double chance, Loot.Kind kind, List<Spec> items, String value) {}
    record Weighted(Spec spec, int weight, boolean eliteOnly) {}
    record Factor(double place, double loot, boolean stepUp, double relics) {}
    record Weapon(String base, String piece) {}

    public enum Band { NORMAL, POOR, BARREN }

    static final List<String> TIERS = List.of("stone", "copper", "iron", "diamond");
    static final List<String> PIECES = List.of("helmet", "chestplate", "leggings", "boots");

    final boolean enabled;
    final Map<Tier, Odds> tiers = new EnumMap<>(Tier.class);
    final Map<String, List<String>> cosmeticPieces = new HashMap<>();
    final double everydayCosmetic;
    final double rareTrophy;
    final Map<String, String> traits = new HashMap<>();
    final Map<String, Species> species = new HashMap<>();
    final Map<String, List<Step>> places = new HashMap<>();
    final NavigableMap<Integer, Double> depth = new TreeMap<>();
    final Map<String, Band> bands = new HashMap<>();
    final Map<Band, Factor> factors = new EnumMap<>(Band.class);
    final Set<String> winterRegions = new HashSet<>();
    final double winterChance;
    final List<Weighted> winterDrops;
    final List<String> craftable;
    final Map<Tier, Double> artifactOdds, gearOdds, relicOdds, oldRelicOdds;
    final double artifactMin, artifactMax, storied, gearMin, gearMax, chainmail;
    final Map<String, Weapon> weapons = new HashMap<>();
    /** Archer slug to its pool, whose bow it drops. */
    final Map<String, String> archers = new HashMap<>();
    final Map<String, List<String>> relics = new HashMap<>();
    final Map<String, List<Weighted>> oldRelics = new HashMap<>();
    final Map<String, List<String>> prospect = new HashMap<>();
    final double damageShare;
    final int column, windowMinutes, fatigueFull, fatigueZero;
    final Kill.Caps daily;

    public DropTables(ConfigurationSection yaml) {
        enabled = yaml.getBoolean("enabled", true);
        var t = yaml.getConfigurationSection("tiers");
        for (Tier tier : Tier.values()) {
            var s = t == null ? null : t.getConfigurationSection(tier.key());
            if (s == null) continue;
            int[] count = range(s.getString("count", "1-1"));
            tiers.put(tier, new Odds(s.getDouble("common"), count[0], count[1], s.getDouble("trophy"), s.getInt("places", 1),
                    s.getDouble("cosmetic")));
        }
        rareTrophy = yaml.getDouble("rare-trophy", .25);
        everydayCosmetic = yaml.getDouble("everyday-cosmetic", .01);
        var pieces = yaml.getConfigurationSection("cosmetic-pieces");
        if (pieces != null) for (String slug : pieces.getKeys(false)) cosmeticPieces.put(slug, List.copyOf(pieces.getStringList(slug)));
        strings(yaml.getConfigurationSection("traits"), traits);
        var sp = yaml.getConfigurationSection("species");
        if (sp != null) for (String slug : sp.getKeys(false)) {
            var s = sp.getConfigurationSection(slug);
            if (s == null) continue;
            species.put(slug, new Species(Tier.of(s.getString("tier")), Spec.parse(s.getString("common")),
                    Spec.parse(s.getString("trophy")), s.getBoolean("rare")));
        }
        var pl = yaml.getConfigurationSection("places");
        if (pl != null) for (String key : pl.getKeys(false)) places.put(key, steps(pl.getMapList(key)));
        for (var row : yaml.getMapList("depth"))
            depth.put(((Number) row.get("below")).intValue(), ((Number) row.get("scale")).doubleValue());

        var h = yaml.getConfigurationSection("hardship");
        if (h != null) {
            for (Band band : Band.values())
                for (String region : h.getStringList("bands." + band.name().toLowerCase(Locale.ROOT))) bands.put(region, band);
            for (Band band : Band.values()) {
                var f = h.getConfigurationSection("factors." + band.name().toLowerCase(Locale.ROOT));
                if (f != null) factors.put(band, new Factor(f.getDouble("place", 1), f.getDouble("loot", 1),
                        f.getBoolean("step-up"), f.getDouble("relics")));
            }
        }
        for (Band band : Band.values()) factors.putIfAbsent(band, new Factor(1, 1, false, 0));
        winterRegions.addAll(yaml.getStringList("winter-supply.regions"));
        winterChance = yaml.getDouble("winter-supply.chance");
        winterDrops = weighted(yaml.getMapList("winter-supply.drops"));
        craftable = yaml.getStringList("craftable");

        artifactOdds = odds(yaml.getConfigurationSection("artifacts.odds"));
        double[] ad = between(yaml.getString("artifacts.durability", "0.6-1.0"));
        artifactMin = ad[0];
        artifactMax = ad[1];
        storied = yaml.getDouble("artifacts.storied", .1);
        var mobs = yaml.getConfigurationSection("artifacts.mobs");
        if (mobs != null) for (String slug : mobs.getKeys(false))
            weapons.put(slug, new Weapon(mobs.getString(slug + ".base", "sword"), mobs.getString(slug + ".piece", "Blade")));
        var bows = yaml.getConfigurationSection("artifacts.bows");
        if (bows != null) for (String pool : bows.getKeys(false))
            for (String slug : bows.getStringList(pool)) archers.putIfAbsent(slug, pool);

        gearOdds = odds(yaml.getConfigurationSection("gear.odds"));
        double[] gd = between(yaml.getString("gear.durability", "0.15-0.45"));
        gearMin = gd[0];
        gearMax = gd[1];
        chainmail = yaml.getDouble("gear.chainmail", .33);

        relicOdds = odds(yaml.getConfigurationSection("relics.odds"));
        var rr = yaml.getConfigurationSection("relics.regions");
        if (rr != null) for (String region : rr.getKeys(false)) relics.put(region, rr.getStringList(region));
        oldRelicOdds = odds(yaml.getConfigurationSection("old-relics.odds"));
        var tables = yaml.getConfigurationSection("old-relics.tables");
        if (tables != null) for (String name : tables.getKeys(false)) {
            var drops = weighted(tables.getMapList(name + ".drops"));
            for (String region : tables.getStringList(name + ".regions")) oldRelics.put(region, drops);
        }
        var pr = yaml.getConfigurationSection("prospect");
        if (pr != null) for (String region : pr.getKeys(false)) prospect.put(region, pr.getStringList(region));

        damageShare = yaml.getDouble("limits.player-damage-share", .5);
        column = Math.max(1, yaml.getInt("limits.fatigue.column", 32));
        windowMinutes = Math.max(1, yaml.getInt("limits.fatigue.window-minutes", 60));
        fatigueFull = yaml.getInt("limits.fatigue.full", 40);
        fatigueZero = Math.max(fatigueFull + 1, yaml.getInt("limits.fatigue.zero", 80));
        daily = new Kill.Caps(yaml.getInt("limits.daily.gear", 3), yaml.getInt("limits.daily.artifacts", 2),
                yaml.getInt("limits.daily.old-relics", 1));
    }

    public boolean enabled() { return enabled; }
    public boolean hasSpecies(String slug) { return species.containsKey(slug); }
    public Tier tier(String slug) { var s = species.get(slug); return s == null ? null : s.tier(); }
    public boolean hasPlace(String key) { return places.containsKey(key); }
    public double damageShare() { return damageShare; }
    public int column() { return column; }
    public int windowMinutes() { return windowMinutes; }
    public Kill.Caps daily() { return daily; }
    public List<String> prospect(String region) { return prospect.getOrDefault(region, List.of()); }

    /** The scale of every cave chance at this height. */
    public double depthScale(int y) {
        var row = depth.higherEntry(y);
        return row == null ? 1 : row.getValue();
    }

    public Band band(String region) {
        return region == null ? Band.NORMAL : bands.getOrDefault(region, Band.NORMAL);
    }

    /** How much of the bonus layers a killer still earns after this many recent kills in one area. */
    public double fatigue(int recentKills) {
        if (recentKills <= fatigueFull) return 1;
        if (recentKills >= fatigueZero) return 0;
        return 1 - (recentKills - fatigueFull) / (double) (fatigueZero - fatigueFull);
    }

    /** stone, copper, iron or diamond, for an era index. */
    public String craftable(int era) {
        if (craftable.isEmpty()) return "stone";
        return craftable.get(Math.clamp(era, 0, craftable.size() - 1));
    }

    /** The cosmetic ids a mob may drop: hat_ and coat_ of its slug unless cosmetic-pieces lists its own. */
    public List<String> cosmeticPieces(String slug) {
        return cosmeticPieces.getOrDefault(slug, List.of("hat_" + slug, "coat_" + slug));
    }

    /**
     * Layer 4: each piece the mob wears rolls on its own. tier is null for everyday outfits. known filters out
     * pieces Items does not have (a mob with only a hat has no coat_ id).
     */
    public List<Loot> cosmetics(String slug, Tier tier, double difficulty, java.util.function.Predicate<String> known, RandomGenerator r) {
        var out = new ArrayList<Loot>();
        if (!enabled) return out;
        Odds odds = tier == null ? null : tiers.get(tier);
        double p = (odds == null ? everydayCosmetic : odds.cosmetic()) * Math.max(1, difficulty);
        for (String id : cosmeticPieces(slug)) {
            if (known.test(id) && chance(r, p)) out.add(Loot.item(id, 1));
        }
        return out;
    }

    /** A drop and its chance before difficulty, hardship and fatigue. */
    public record Listed(Loot loot, double chance) {
        /** Two separate rolls for the same thing. */
        public Listed and(double other) { return new Listed(loot, 1 - (1 - chance) * (1 - Math.min(1, other))); }
    }

    /**
     * What a mob can drop, for the bestiary: its own things first, then those of its place. The rolls every fighter
     * shares (salvaged armour and relics) are left out. A null tier is an everyday outfit, which drops only clothes.
     */
    public List<Listed> listing(String slug, String trait, boolean sea, Tier tier, String place, java.util.function.Predicate<String> known) {
        var out = new ArrayList<Listed>();
        if (!enabled) return out;
        Odds odds = tier == null ? null : tiers.get(tier);
        if (odds != null) {
            Species sp = species.get(slug);
            Spec common = sp != null && sp.common() != null ? sp.common() : Spec.parse(traits.get(trait));
            if (!sea && common != null) out.add(new Listed(Loot.item(common.id(), 1), odds.common()));
            if (sp != null && sp.trophy() != null)
                out.add(new Listed(Loot.item(sp.trophy().id(), 1), odds.trophy() * (sp.rare() ? rareTrophy : 1)));
            Weapon weapon = weapons.get(slug);
            String bow = weapon == null ? archers.get(slug) : null;
            if (weapon != null || bow != null) out.add(new Listed(new Loot(Loot.Kind.ARTIFACT,
                    weapon != null ? "artifact_" + slug : "artifact_bow_" + bow, 1, TIERS.getFirst(), weapon != null ? weapon.base() : "bow",
                    weapon != null ? weapon.piece() : bow, tier.tough(), 1), artifactOdds.getOrDefault(tier, 0.)));
        }
        if (tier == null || odds != null) for (String id : cosmeticPieces(slug))
            if (known.test(id)) out.add(new Listed(Loot.item(id, 1), odds == null ? everydayCosmetic : odds.cosmetic()));
        if (odds != null && place != null) for (Step step : places.getOrDefault(place, List.of())) {
            if (step.kind() != Loot.Kind.ITEM) {
                out.add(new Listed(Loot.of(step.kind(), step.value(), 1), 1 - Math.pow(1 - step.chance(), odds.places())));
                continue;
            }
            double each = step.chance() / step.items().size();
            for (Spec spec : step.items()) out.add(new Listed(Loot.item(spec.id(), 1), 1 - Math.pow(1 - each, odds.places())));
        }
        out.removeIf(listed -> listed.chance() <= 0);
        return out;
    }

    public List<Loot> roll(Kill kill, RandomGenerator r) {
        var out = new ArrayList<Loot>();
        if (!enabled || kill.tier() == null) return out;
        Odds odds = tiers.get(kill.tier());
        if (odds == null) return out;
        double diff = Math.max(1, kill.difficulty());
        Factor factor = factors.get(band(kill.region()));
        double fatigue = kill.bonus() ? Math.clamp(kill.fatigue(), 0, 1) : 0;

        // Species layer.
        Species sp = species.get(kill.slug());
        Spec common = sp != null && sp.common() != null ? sp.common() : Spec.parse(traits.get(kill.trait()));
        if (!kill.sea() && common != null && chance(r, odds.common() * diff))
            out.add(Loot.item(common.id(), common.counted() ? common.amount(r) : r.nextInt(odds.min(), odds.max() + 1)));
        if (sp != null && sp.trophy() != null && chance(r, odds.trophy() * diff * (sp.rare() ? rareTrophy : 1)))
            out.add(Loot.item(sp.trophy().id(), sp.trophy().amount(r)));

        // Place layer, with the hardship boost fading under fatigue like every other bonus.
        double placeBoost = 1 + (factor.place() - 1) * fatigue;
        var ladder = kill.place() == null ? null : places.get(kill.place());
        if (ladder != null) for (int i = 0; i < odds.places(); i++) ladder(ladder, diff * kill.placeScale() * placeBoost, r, out);
        for (String extra : kill.extraPlaces()) {
            var table = places.get(extra);
            if (table != null) ladder(table, diff * placeBoost, r, out);
        }
        if (kill.region() != null && winterRegions.contains(kill.region()) && chance(r, winterChance * diff * placeBoost)) {
            var pick = pick(winterDrops, true, r);
            if (pick != null) out.add(Loot.item(pick.id(), pick.amount(r)));
        }

        // RELICS.md layers: only for kills that players earned, fading as an area is farmed.
        if (fatigue <= 0) return out;
        double loot = diff * factor.loot() * fatigue;
        int craft = Math.max(0, TIERS.indexOf(craftable(kill.era())));
        int stepped = craft;
        if (factor.stepUp() && kill.tier().tough() && craft < 3 && (craft + 1 < 3 || kill.tier() == Tier.ELITE)) stepped = craft + 1;

        Weapon weapon = weapons.get(kill.slug());
        String bowPool = weapon == null ? archers.get(kill.slug()) : null;
        if (kill.caps().artifacts() > 0 && (weapon != null || bowPool != null)
                && chance(r, artifactOdds.getOrDefault(kill.tier(), 0.) * loot)) {
            boolean story = kill.tier().tough() || r.nextDouble() < storied;
            double durability = artifactMin + r.nextDouble() * (artifactMax - artifactMin);
            String id = weapon != null ? "artifact_" + kill.slug() : "artifact_bow_" + bowPool;
            out.add(new Loot(Loot.Kind.ARTIFACT, id, 1, TIERS.get(stepped), weapon != null ? weapon.base() : "bow",
                    weapon != null ? weapon.piece() : bowPool, story, durability));
        }
        if (kill.caps().gear() > 0 && chance(r, gearOdds.getOrDefault(kill.tier(), 0.) * loot)) {
            String piece = PIECES.get(r.nextInt(PIECES.size()));
            String tier = TIERS.get(stepped);
            String material = switch (tier) {
                case "stone" -> "leather";
                case "iron" -> r.nextDouble() < chainmail ? "chainmail" : "iron";
                default -> tier;
            };
            out.add(new Loot(Loot.Kind.GEAR, piece, 1, tier, material, piece, false,
                    gearMin + r.nextDouble() * (gearMax - gearMin)));
        }
        if (factor.relics() > 0 && kill.tier().tough()) {
            var kinds = kill.region() == null ? null : relics.get(kill.region());
            if (kinds != null && !kinds.isEmpty() && chance(r, relicOdds.getOrDefault(kill.tier(), 0.) * diff * factor.relics() * fatigue))
                out.add(Loot.of(Loot.Kind.RELIC, kinds.get(r.nextInt(kinds.size())), 1));
            var table = kill.region() == null ? null : oldRelics.get(kill.region());
            if (table != null && kill.caps().oldRelics() > 0
                    && chance(r, oldRelicOdds.getOrDefault(kill.tier(), 0.) * diff * factor.relics() * fatigue)) {
                var pick = pick(table, kill.tier() == Tier.ELITE, r);
                if (pick != null) out.add(Loot.of(Loot.Kind.OLD_RELIC, pick.id(), pick.amount(r)));
            }
        }
        return out;
    }

    private void ladder(List<Step> steps, double scale, RandomGenerator r, List<Loot> out) {
        double roll = r.nextDouble(), edge = 0;
        for (Step step : steps) {
            edge += step.chance() * scale;
            if (roll >= edge) continue;
            switch (step.kind()) {
                case SCROLL -> out.add(Loot.of(Loot.Kind.SCROLL, step.value(), 1));
                case TEMPLATE -> out.add(Loot.of(Loot.Kind.TEMPLATE, step.value(), 1));
                default -> {
                    Spec spec = step.items().get(r.nextInt(step.items().size()));
                    out.add(Loot.item(spec.id(), spec.amount(r)));
                }
            }
            return;
        }
    }

    private static boolean chance(RandomGenerator r, double p) {
        return p > 0 && r.nextDouble() < Math.min(1, p);
    }

    private static Spec pick(List<Weighted> drops, boolean elite, RandomGenerator r) {
        int total = 0;
        for (Weighted w : drops) if (elite || !w.eliteOnly()) total += w.weight();
        if (total <= 0) return null;
        int at = r.nextInt(total);
        for (Weighted w : drops) {
            if (!elite && w.eliteOnly()) continue;
            if ((at -= w.weight()) < 0) return w.spec();
        }
        return null;
    }

    private static List<Step> steps(List<Map<?, ?>> rows) {
        var out = new ArrayList<Step>();
        for (var row : rows) {
            double chance = ((Number) row.get("chance")).doubleValue();
            if (row.get("scroll") != null) out.add(new Step(chance, Loot.Kind.SCROLL, List.of(), row.get("scroll").toString()));
            else if (row.get("template") != null) out.add(new Step(chance, Loot.Kind.TEMPLATE, List.of(), row.get("template").toString()));
            else if (row.get("book") != null) out.add(new Step(chance, Loot.Kind.TEMPLATE, List.of(), "book:" + row.get("book")));
            else {
                Object item = row.get("item");
                String amount = row.get("amount") == null ? "" : " " + row.get("amount");
                var items = new ArrayList<Spec>();
                for (Object id : item instanceof List<?> list ? list : List.of(item)) items.add(Spec.parse(id + amount));
                out.add(new Step(chance, Loot.Kind.ITEM, items, null));
            }
        }
        return out;
    }

    private static List<Weighted> weighted(List<Map<?, ?>> rows) {
        var out = new ArrayList<Weighted>();
        for (var row : rows) {
            String amount = row.get("amount") == null ? "" : " " + row.get("amount");
            out.add(new Weighted(Spec.parse(row.get("item") + amount),
                    row.get("weight") == null ? 1 : ((Number) row.get("weight")).intValue(),
                    Boolean.TRUE.equals(row.get("elite-only"))));
        }
        return out;
    }

    private static Map<Tier, Double> odds(ConfigurationSection s) {
        var out = new EnumMap<Tier, Double>(Tier.class);
        if (s != null) for (Tier tier : Tier.values()) if (s.contains(tier.key())) out.put(tier, s.getDouble(tier.key()));
        return out;
    }

    private static void strings(ConfigurationSection s, Map<String, String> into) {
        if (s != null) for (String key : s.getKeys(false)) into.put(key, s.getString(key));
    }

    static int[] range(String text) {
        String[] part = text.trim().split("[-–]");
        int a = Integer.parseInt(part[0].trim());
        return new int[]{a, part.length > 1 ? Integer.parseInt(part[1].trim()) : a};
    }

    private static double[] between(String text) {
        String[] part = text.trim().split("-");
        double a = Double.parseDouble(part[0]);
        return new double[]{a, part.length > 1 ? Double.parseDouble(part[1]) : a};
    }
}
