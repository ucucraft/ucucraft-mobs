package net.ucucraft.mobs.variant;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShowcaseTest {
    private final ShowcaseIndex index = new ShowcaseIndex(getClass().getResourceAsStream("/roster.tsv"),
            getClass().getResourceAsStream("/head-profiles.tsv"));

    @Test void navigation() {
        assertEquals(420, index.models.size());
        assertEquals(89, index.heads.size());
        assertEquals(420, index.models.stream().map(ShowcaseIndex.Entry::model).distinct().count());
        assertTrue(index.models.stream().allMatch(e -> e.model().startsWith("sea_")));
        assertTrue(index.heads.stream().allMatch(e -> e.model() == null));
        for (var pool : List.of(index.models, index.heads)) {
            assertEquals(0, ShowcaseIndex.select(pool, "next", -1));
            assertEquals(0, ShowcaseIndex.select(pool, "next", pool.size()-1));
            assertEquals(pool.size()-1, ShowcaseIndex.select(pool, "prev", 0));
            assertEquals(-1, ShowcaseIndex.select(pool, "0", 0));
            assertEquals(-1, ShowcaseIndex.select(pool, "invalid", 0));
            for (int i = 0; i < pool.size(); i++) {
                assertEquals(i, ShowcaseIndex.select(pool, String.valueOf(i+1), 0));
                assertEquals(i, ShowcaseIndex.select(pool, pool.get(i).id(), 0));
            }
        }
    }

    @Test void directSelections() {
        assertEquals(89, index.heads.stream().map(ShowcaseIndex.Entry::hash).distinct().count());
        assertTrue(index.heads.stream().allMatch(ShowcaseIndex.Entry::head));
        assertEquals("sea_totality_creeper", index.models.get(ShowcaseIndex.select(index.models, "totality_creeper", -1)).id());
        assertEquals("SwarmWraith", index.models.get(ShowcaseIndex.select(index.models, "swarmwraith", -1)).id());
    }
}
