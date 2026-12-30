package net.ucucraft.mobs.swarm;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExplorersTest {
    private static final long SECOND = 1000, MINUTE = 60 * SECOND;
    private final UUID player = new UUID(1, 2);

    @Test void walkingIntoNewGroundScores() {
        var explorers = new Explorers();
        assertEquals(0, explorers.score(player, 6, 0));
        // A walker covers about 4.3 blocks a second: three minutes are some 24 cubes.
        for (int s = 0; s < 180; s += 2) explorers.visit(player, "world", (int) (s * 4.3), 70, 0, s * SECOND);
        assertEquals(1, explorers.score(player, 6, 180 * SECOND));
        assertEquals(0, explorers.score(player, 6, 180 * SECOND + 4 * MINUTE), "the score fades once they stop");
    }

    @Test void workingAroundABaseDoesNot() {
        var explorers = new Explorers();
        for (int s = 0; s < 3600; s += 2) explorers.visit(player, "world", (int) (40 * Math.sin(s / 20.0)), 70, (int) (40 * Math.cos(s / 20.0)), s * SECOND);
        assertEquals(0, explorers.score(player, 6, 3600 * SECOND));
    }

    @Test void diggingDownIsExploringAndOldGroundIsNewAgainAfterAnHour() {
        var explorers = new Explorers();
        for (int i = 0; i < 6; i++) explorers.visit(player, "world", 0, 60 - 32 * i, 0, i * SECOND);
        assertEquals(1, explorers.score(player, 6, 6 * SECOND));
        explorers.visit(player, "world", 0, 60, 0, 30 * MINUTE);
        assertEquals(0, explorers.score(player, 6, 30 * MINUTE), "been here half an hour ago");
        explorers.visit(player, "world", 0, 60, 0, 95 * MINUTE);
        assertEquals(1 / 6.0, explorers.score(player, 6, 95 * MINUTE), 1e-9);
        explorers.visit(player, "world_nether", 0, 60, 0, 95 * MINUTE);
        assertEquals(2 / 6.0, explorers.score(player, 6, 95 * MINUTE), 1e-9, "another world is other ground");
        explorers.keep(List.of());
        assertEquals(0, explorers.score(player, 6, 95 * MINUTE), "forgotten when they leave");
    }

    @Test void explorersMeetFarMoreBands() {
        assertEquals(.01, SwarmService.chance(.01, .15, 0), 1e-9);
        assertEquals(.15, SwarmService.chance(.01, .15, 1), 1e-9);
        assertEquals(.08, SwarmService.chance(.01, .15, .5), 1e-9);
    }
}
