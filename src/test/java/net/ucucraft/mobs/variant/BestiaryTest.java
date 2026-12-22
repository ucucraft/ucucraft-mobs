package net.ucucraft.mobs.variant;

import net.ucucraft.mobs.companion.Steed;
import net.ucucraft.mobs.drops.DropTables;
import net.ucucraft.mobs.drops.Loot;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class BestiaryTest {
    private static final Roster ROSTER = new Roster(Objects.requireNonNull(BestiaryTest.class.getResourceAsStream("/roster.tsv")));

    private static YamlConfiguration yaml(String path) {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(
                Objects.requireNonNull(BestiaryTest.class.getResourceAsStream(path)), StandardCharsets.UTF_8));
    }

    /** Each mob has a tab, and a home that is either a region of the map or a place both languages name. */
    @Test
    void everyMobHasATabAndAHome() {
        var used = EnumSet.noneOf(Bestiary.Section.class);
        for (String code : List.of("en", "uk")) {
            var lang = yaml("/lang/" + code + ".yml");
            for (var v : ROSTER.byId.values()) {
                String kind = ROSTER.home(v);
                used.add(Bestiary.Section.of(v, kind));
                if (Steed.of(v.slug()) != null) continue;
                String land = kind.startsWith("@") ? kind.substring(1) : v.pool();
                assertTrue(!ROSTER.regionsOf(land).isEmpty() || lang.isString("bestiary.place." + v.pool()), code + " " + v.id());
            }
            for (var section : Bestiary.Section.values()) assertTrue(lang.isString("bestiary.section." + section.key()), section.key());
        }
        assertEquals(EnumSet.allOf(Bestiary.Section.class), used);
    }

    @Test
    void listingShowsAMobsOwnDropsAndItsPlace() {
        var tables = new DropTables(yaml("/drops.yml"));
        var warden = tables.listing("harvest_warden", "bulky", false, tables.tier("harvest_warden"), "heartland", id -> id.equals("hat_harvest_warden"));
        assertEquals("WHEAT", warden.getFirst().loot().id());
        assertEquals(.4, warden.getFirst().chance(), 1e-9);
        assertTrue(warden.stream().anyMatch(row -> row.loot().id().equals("hat_harvest_warden") && Math.abs(row.chance() - .02) < 1e-9));
        assertTrue(warden.stream().noneMatch(row -> row.loot().id().equals("coat_harvest_warden")));
        assertTrue(warden.size() > 2, "nothing from the place");
        // Everyday outfits drop only what they wear.
        assertEquals(List.of(.01), tables.listing("x", "calm", false, null, null, id -> id.startsWith("hat_")).stream().map(DropTables.Listed::chance).toList());
        assertEquals(.75, new DropTables.Listed(Loot.item("STICK", 1), .5).and(.5).chance(), 1e-9);
    }

    @Test
    void packFilesAreValid() {
        for (boolean big : new boolean[]{false, true}) {
            // JSON of this shape is YAML too, and there is a reader for that at hand.
            var model = YamlConfiguration.loadConfiguration(new java.io.StringReader(Portraits.model("a:item/b", big)));
            assertEquals("a:item/b", model.getString("textures.face"));
            assertEquals(1, model.getMapList("elements").size());
            var item = YamlConfiguration.loadConfiguration(new java.io.StringReader(Portraits.item("a:item/b", big)));
            assertEquals(big, item.getBoolean("oversized_in_gui"));
            assertEquals("a:item/b", item.getString("model.model"));
        }
        assertEquals(List.of("0.8%", "3%", "1.5%", "40%"), java.util.stream.DoubleStream.of(.008, .03, .015, .4).mapToObj(Portraits::percent).toList());
    }

    @Test
    void encounterNamesAreSpaced() {
        assertEquals("Void Stalker", RegionalVariants.displayName(ROSTER.byId.get("VoidStalker")));
        assertEquals("Harvest Warden", RegionalVariants.displayName(ROSTER.byId.get("sea_harvest_warden")));
    }
}
