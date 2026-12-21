package net.ucucraft.mobs.drops;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.*;

class DropTablesTest {
    private static final DropTables TABLES = new DropTables(YamlConfiguration.loadConfiguration(new InputStreamReader(
            Objects.requireNonNull(DropTablesTest.class.getResourceAsStream("/drops.yml")), StandardCharsets.UTF_8)));

    private static Kill kill(String slug, String pool, Tier tier, String place, String region, int era, double fatigue) {
        return new Kill(slug, pool, tier, "bulky", false, place, 1, List.of(), region, 1, era, fatigue, true, TABLES.daily());
    }

    private static Map<Loot.Kind, Integer> tally(Kill kill, int n) {
        var r = RandomGenerator.of("L64X128MixRandom");
        var out = new EnumMap<Loot.Kind, Integer>(Loot.Kind.class);
        for (int i = 0; i < n; i++) for (Loot loot : TABLES.roll(kill, r)) out.merge(loot.kind(), 1, Integer::sum);
        return out;
    }

    /** Every vanilla name in drops.yml must be a real item, or the drop silently vanishes in game. */
    @Test
    void everyVanillaNameIsAnItem() throws Exception {
        var text = Files.readString(Path.of("src/main/resources/drops.yml"));
        var bad = new TreeSet<String>();
        var m = java.util.regex.Pattern.compile("\\b([A-Z][A-Z0-9_]{2,})\\b").matcher(text);
        while (m.find()) {
            // isItem() needs a running server's registries; the name alone catches typos.
            if (Material.matchMaterial(m.group(1)) == null) bad.add(m.group(1));
        }
        bad.removeAll(Set.of("ID", "RELICS", "DROPS", "ITEMS", "TABLE"));
        assertEquals(Set.of(), bad);
    }

    @Test
    void everyRosteredFighterHasATier() {
        assertEquals(299, TABLES.species.size());
        assertEquals(Tier.ELITE, TABLES.tier("captain_blacktide"));
        assertEquals(Tier.CHAMPION, TABLES.tier("chainhook_boatswain"));
    }

    @Test
    void richLandNeverDropsRelicsAndPoorLandDoes() {
        var rich = tally(kill("gale_herald", "stormcrown", Tier.CHAMPION, "stormcrown", "kharadun", 4, 1), 20_000);
        assertNull(rich.get(Loot.Kind.RELIC));
        assertNull(rich.get(Loot.Kind.OLD_RELIC));
        var poor = tally(kill("gale_herald", "stormcrown", Tier.ELITE, "stormcrown", "glacier", 4, 1), 20_000);
        assertTrue(poor.getOrDefault(Loot.Kind.RELIC, 0) > 1000, poor.toString());   // 10% x 1.5
        assertTrue(poor.getOrDefault(Loot.Kind.OLD_RELIC, 0) > 500, poor.toString());
    }

    @Test
    void artifactsFollowTheCountryEraAndNeverPassDiamond() {
        var r = RandomGenerator.of("L64X128MixRandom");
        var seen = new HashMap<Integer, Set<String>>();
        for (int era : new int[]{0, 4, 11})
            for (int i = 0; i < 4000; i++)
                for (Loot loot : TABLES.roll(kill("pine_marauder", "snowpine", Tier.SKILLED, "snowpine", "heartland", era, 1), r))
                    if (loot.kind() == Loot.Kind.ARTIFACT) seen.computeIfAbsent(era, k -> new HashSet<>()).add(loot.tier());
        assertEquals(Set.of("stone"), seen.get(0));
        assertEquals(Set.of("iron"), seen.get(4));
        assertEquals(Set.of("diamond"), seen.get(11));
    }

    @Test
    void onlyElitesStepUpToDiamondAndOnlyInPoorLand() {
        var r = RandomGenerator.of("L64X128MixRandom");
        var champion = new HashSet<String>();
        var elite = new HashSet<String>();
        var richElite = new HashSet<String>();
        for (int i = 0; i < 6000; i++) {
            for (Loot l : TABLES.roll(kill("chainhook_boatswain", "black_sails", Tier.CHAMPION, null, "glacier", 4, 1), r))
                if (l.kind() == Loot.Kind.GEAR) champion.add(l.tier());
            for (Loot l : TABLES.roll(kill("captain_blacktide", "black_sails", Tier.ELITE, null, "glacier", 4, 1), r))
                if (l.kind() == Loot.Kind.GEAR) elite.add(l.tier());
            for (Loot l : TABLES.roll(kill("captain_blacktide", "black_sails", Tier.ELITE, null, "kharadun", 4, 1), r))
                if (l.kind() == Loot.Kind.GEAR) richElite.add(l.tier());
        }
        assertEquals(Set.of("iron"), champion);
        assertEquals(Set.of("diamond"), elite);
        assertEquals(Set.of("iron"), richElite);
    }

    @Test
    void championsAlwaysDropStoriedArtifacts() {
        var r = RandomGenerator.of("L64X128MixRandom");
        int storied = 0, plain = 0;
        for (int i = 0; i < 4000; i++)
            for (Loot l : TABLES.roll(kill("floe_admiral", "floes", Tier.CHAMPION, null, null, 4, 1), r))
                if (l.kind() == Loot.Kind.ARTIFACT) { if (l.storied()) storied++; else plain++; }
        assertTrue(storied > 0);
        assertEquals(0, plain);
    }

    @Test
    void archersDropTheirPoolsBow() {
        var r = RandomGenerator.of("L64X128MixRandom");
        for (int i = 0; i < 4000; i++)
            for (Loot l : TABLES.roll(kill("frostglass_archer", "glacier", Tier.SKILLED, "glacier", "glacier", 0, 1), r))
                if (l.kind() == Loot.Kind.ARTIFACT) {
                    assertEquals("artifact_bow_glacier", l.id());
                    return;
                }
        fail("no bow in 4000 kills");
    }

    @Test
    void fatigueAndDamageShareStopTheBonusButNotTheBase() {
        var tired = tally(kill("captain_blacktide", "black_sails", Tier.ELITE, null, "glacier", 4, 0), 2000);
        assertEquals(Set.of(Loot.Kind.ITEM), tired.keySet());
        assertEquals(1, TABLES.fatigue(40));
        assertEquals(.5, TABLES.fatigue(60), 1e-9);
        assertEquals(0, TABLES.fatigue(80));
    }

    @Test
    void capsSkipTheirRewards() {
        var none = new Kill("captain_blacktide", "black_sails", Tier.ELITE, "bulky", false, null, 1, List.of(), "glacier", 1, 4, 1, true, Kill.Caps.NONE);
        var r = RandomGenerator.of("L64X128MixRandom");
        for (int i = 0; i < 3000; i++)
            for (Loot l : TABLES.roll(none, r))
                assertFalse(l.kind() == Loot.Kind.GEAR || l.kind() == Loot.Kind.ARTIFACT || l.kind() == Loot.Kind.OLD_RELIC, l.toString());
    }

    @Test
    void placesAndWinterSupply() {
        var habitat = tally(kill("peat_cutter", "blackmere", Tier.SKILLED, "blackmere", "kharadun", 0, 1), 20_000);
        assertTrue(habitat.getOrDefault(Loot.Kind.SCROLL, 0) > 50);
        assertTrue(habitat.getOrDefault(Loot.Kind.TEMPLATE, 0) > 400);
        var r = RandomGenerator.of("L64X128MixRandom");
        int kelp = 0;
        for (int i = 0; i < 5000; i++)
            for (Loot l : TABLES.roll(kill("frostglass_archer", "glacier", Tier.SKILLED, "glacier", "floes", 0, 1), r))
                if (l.id().equals("DRIED_KELP")) kelp++;
        assertTrue(kelp > 150, "winter supply: " + kelp);   // 10% x 1.5 x 40%
        assertEquals(1.5, TABLES.depthScale(-40));
        assertEquals(1.25, TABLES.depthScale(-1));
        assertEquals(1, TABLES.depthScale(10));
    }

    @Test
    void cosmeticsRollPerPieceAtTheTierChance() {
        var r = RandomGenerator.of("L64X128MixRandom");
        int elite = 0, everyday = 0, n = 100_000;
        for (int i = 0; i < n; i++) {
            elite += TABLES.cosmetics("captain_blacktide", Tier.ELITE, 1, id -> true, r).size();
            everyday += TABLES.cosmetics("plaid_zombie", null, 1, id -> true, r).size();
        }
        assertEquals(2 * n * .10, elite, n * .006);       // a hat and a coat, 10% each
        assertEquals(2 * n * .01, everyday, n * .002);    // everyday outfits: 1% a piece
        assertEquals(List.of(), TABLES.cosmetics("plaid_zombie", null, 1, id -> false, r));
        assertEquals(List.of("straw_hat", "coat_straw_hat_skeleton"), TABLES.cosmeticPieces("straw_hat_skeleton"));
        assertEquals(List.of("hat_deckhand", "coat_deckhand"), TABLES.cosmeticPieces("deckhand"));
    }
}
