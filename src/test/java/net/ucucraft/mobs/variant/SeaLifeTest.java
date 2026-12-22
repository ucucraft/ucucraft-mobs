package net.ucucraft.mobs.variant;

import org.junit.jupiter.api.Test;

import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SeaLifeTest {
    private final Roster roster = new Roster(getClass().getResourceAsStream("/roster.tsv"));

    @Test void onlyPlannedBreachesCanLeaveWater() {
        for (var life : SeaLife.values()) {
            if (life.mood.flies()) {
                assertTrue(life.safe(-9, 0, 1, false, false));
                continue;
            }
            for (double scale : new double[]{.52, 1, 1.48}) {
                double draft = life.draft(scale);
                assertTrue(life.safe(draft, 8, scale, false, false), life.name());
                assertFalse(life.safe(draft - .1, 8, scale, false, false));
                assertFalse(life.safe(-2, 8, scale, false, false));
                assertFalse(life.safe(3, 3, scale, false, false));
                assertFalse(life.safe(draft, 1, scale, false, false));
                assertFalse(life.safe(-1, 0, scale, true, false));
                assertFalse(life.safe(-1, 10, scale, true, true));
                assertFalse(life.safe(-8, 10, scale, true, false));
                assertEquals(life.leaps(), life.safe(-1, 10, scale, true, false));
            }
        }
        assertFalse(SeaLife.TIDECOIL_SERPENT.leaps());
        assertEquals(9.5, SeaLife.TIDECOIL_SERPENT.draft(1) * 16 / 1.35, .001);
    }

    @Test void shotsCannotFinishShips() {
        assertEquals(5, ShipAttacks.damage(100, 100, .05, 3, .35, 1));
        assertEquals(3, ShipAttacks.damage(20, 20, .05, 3, .35, 1));
        assertEquals(6, ShipAttacks.damage(100, 100, .05, 3, .35, 1.2));
        assertEquals(0, ShipAttacks.damage(34, 100, .05, 3, .35, 1));
        assertEquals(1, ShipAttacks.damage(36, 100, .05, 3, .35, 1));
        assertEquals(0, ShipAttacks.damage(1, 100, 1, 100, 0, 1));
        assertEquals(0, ShipAttacks.damage(100, 100, Double.NaN, 3, .35, 1));
        double hp = 100;
        for (int i = 0; i < 200; i++) hp -= ShipAttacks.damage(hp, 100, .07, 5, .35, 1.36);
        assertEquals(35, hp, .001);
    }

    /** Three plain groups, and each creature keeps to its own. */
    @Test void targetsAreClear() throws Exception {
        int ships = 0, people = 0, both = 0;
        String table = java.nio.file.Files.readString(java.nio.file.Path.of("tools/build_pack.py"));
        for (var life : SeaLife.values()) {
            var line = java.util.regex.Pattern.compile("\n    " + life.name().toLowerCase(Locale.ROOT) + "=\\('([A-Z][a-z ]+)'").matcher(table);
            boolean listed = line.find();
            assertEquals(life.mood.hostile(), listed, life.name());
            if (!listed) continue;
            assertEquals(life.ships() ? life.people() ? "Ships and people" : "Ships" : "People", line.group(1), life.name());
            if (life.ships() && life.people()) both++; else if (life.ships()) ships++; else people++;
            assertTrue(life.suits(true, false) == (life.ships() || !life.trick.wet && life.trick != SeaLife.Trick.NONE || life.mood == SeaLife.Mood.SWOOP), life.name());
            assertEquals(life.people(), life.suits(false, true), life.name());
        }
        assertTrue(ships >= 8 && people >= 10 && both >= 12);
    }

    @Test void everyBlowGivesAWarning() {
        for (var siege : SeaLife.Siege.values()) if (siege != SeaLife.Siege.NONE) assertTrue(siege.warning >= 20 && siege.power <= 1.8, siege.name());
        for (var trick : SeaLife.Trick.values()) if (trick != SeaLife.Trick.NONE) {
            assertTrue(trick.lands >= 12 && trick.rest > trick.lands && trick.close <= trick.range, trick.name());
        }
        assertFalse(SeaTricks.reachable(SeaLife.Trick.GRAB, 3, false, 0));
        assertFalse(SeaTricks.reachable(SeaLife.Trick.SONG, 5, false, 9));
        assertTrue(SeaTricks.reachable(SeaLife.Trick.SONG, 5, false, 3));
    }

    /** The same arithmetic the server does: move, then slow by one percent, then fall by .03. */
    @Test void shotsAndLeapsArrive() {
        var from = new org.bukkit.util.Vector(3, 62, -4);
        var to = new org.bukkit.util.Vector(20, 63.9, 9);
        var v = ShipAttacks.arc(from, to, 34);
        var at = from.clone();
        for (int i = 0; i < 34; i++) {
            at.add(v);
            v.multiply(.99);
            v.setY(v.getY() - .03);
        }
        assertEquals(0, at.distance(to), .5);
        var deck = new org.bukkit.util.Vector(9, 66, -4);
        var hop = SeaTricks.leap(from, deck);
        at = from.clone();
        double best = 99;
        for (int i = 0; i < 30; i++) {
            if (i > 0) hop.setY(hop.getY() - .085);
            best = Math.min(best, at.add(hop.clone().multiply(SeaTricks.GLIDE)).distance(deck));
        }
        assertTrue(best < 1, "missed by " + best);
    }

    @Test void anotherAttackerMustWaitToo() {
        for (int i = 0; i < 26; i++) assertFalse(ShipAttacks.ready(i, 120, 0, 1));
        assertFalse(ShipAttacks.ready(26, 0, 0, 1));
        assertFalse(ShipAttacks.ready(26, 79, 0, 1));
        assertTrue(ShipAttacks.ready(26, 80, 1, 1));
        assertFalse(ShipAttacks.ready(26, 80, 1.1, 1));
    }

    @Test void coatsKeepOneIdAndFavourLocalWater() {
        var index = new ShowcaseIndex(getClass().getResourceAsStream("/roster.tsv"), getClass().getResourceAsStream("/head-profiles.tsv"));
        var random = new Random(6);
        for (var v : roster.byId.values()) {
            assertEquals(v.models(), index.assets.get(v.id()));
            if (!v.sea()) continue;
            var names = v.models();
            assertEquals(4, names.size());
            int rare = 0, warm = 0, cold = 0;
            for (int i = 0; i < 4096; i++) {
                var id = new UUID(random.nextLong(), random.nextLong());
                String a = v.morph(id, List.of("warm")), b = v.morph(id, List.of("cold"));
                assertTrue(names.contains(a) && names.contains(b));
                assertEquals(a, v.morph(id, List.of("warm")));
                assertEquals(b, v.morph(id, List.of("warm", "storm")));
                assertEquals(b, v.morph(id, List.of("deep")));
                if (a.equals(names.getLast())) rare++;
                if (a.equals(names.get(1))) warm++;
                if (b.equals(names.get(2))) cold++;
            }
            assertEquals(64, rare, 32);
            assertTrue(warm > 2048 && cold > 2048);
        }
    }

    @Test void rareCoatAddsOneAndJuvenilesLeaveLess() {
        for (var life : SeaLife.values()) {
            assertTrue(life.speed(.6) < life.speed(1.4));
            int small = 0, giant = 0;
            for (int i = 0; i < 100; i++) {
                double roll = i / 100.;
                small += life.drops(.6, false, roll, 1);
                giant += life.drops(1.4, false, roll, 1);
                assertEquals(life.drops(1, false, roll, 1) + 1, life.drops(1, true, roll, 1));
            }
            assertTrue(giant > small);
        }
    }
}
