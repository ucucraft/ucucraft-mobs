package net.ucucraft.mobs.swarm;

import org.bukkit.configuration.MemoryConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InvasionsTest {
    @Test void theArmyGrowsWithItsDefenders() {
        var c = new MemoryConfiguration();
        assertEquals(160, Invasions.size(c, 2));
        assertEquals(280, Invasions.size(c, 5));
        assertEquals(480, Invasions.size(c, 30));
        assertEquals(36, Invasions.crowd(c, 2));
        assertEquals(60, Invasions.crowd(c, 30));
    }
}
