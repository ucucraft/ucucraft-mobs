package net.ucucraft.mobs.swarm;

import java.util.function.Predicate;

import net.ucucraft.mobs.hook.CountriesHook;
import org.bukkit.Location;

/** Where encounters may happen: off country land, with a margin around it, and out of reach of lamps and torches. */
public final class Grounds implements Predicate<Location> {

    private final CountriesHook countries;
    private int margin = 1;
    private int light;

    public Grounds(CountriesHook countries) {
        this.countries = countries;
    }

    /** @param margin chunks around claims that count as claimed. @param light the most block light allowed, 0 to 15 */
    void reload(int margin, int light) {
        this.margin = Math.clamp(margin, 0, 8);
        this.light = Math.clamp(light, 0, 15);
    }

    /** No country owns this chunk or one within the margin. */
    public boolean wild(Location at) {
        int x = at.getBlockX() >> 4, z = at.getBlockZ() >> 4;
        for (int dx = -margin; dx <= margin; dx++)
            for (int dz = -margin; dz <= margin; dz++)
                if (countries.claimed(at.getWorld(), x + dx, z + dz)) return false;
        return true;
    }

    /** Light from blocks only: daylight and moonlight do not count. */
    public boolean unlit(Location at) {
        return at.getBlock().getLightFromBlocks() <= light;
    }

    @Override
    public boolean test(Location at) {
        return unlit(at) && wild(at);
    }
}
