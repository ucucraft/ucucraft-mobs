package net.ucucraft.mobs.hook;

import java.util.UUID;

import com.ucucraft.countries.api.ChunkPos;
import com.ucucraft.countries.api.CountriesAPI;
import com.ucucraft.countries.api.CountriesProvider;
import com.ucucraft.countries.api.CountryView;
import org.bukkit.Bukkit;
import org.bukkit.World;

/**
 * The only class allowed to name {@code com.ucucraft.countries.api.*}. Every entry point is guarded
 * by a plugin-presence check and wrapped in {@code catch (Throwable)}: when the Countries jar is
 * absent, merely touching one of its types throws {@link NoClassDefFoundError} (an {@link Error}).
 */
public final class CountriesHook {

    /** Nobody's id, so a member of no country. */
    private static final UUID STRANGER = new UUID(0, 0);

    public boolean available() {
        try {
            return Bukkit.getPluginManager().getPlugin("Countries") != null && CountriesProvider.get() != null;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Era index of the player's country, or {@code -1} when unknown (no country / plugin absent). */
    public int eraIndex(UUID playerId) {
        try {
            CountriesAPI api = CountriesProvider.get();
            if (api == null) {
                return -1;
            }
            return api.getCountryOf(playerId).map(CountryView::eraIndex).orElse(-1);
        } catch (Throwable t) {
            return -1;
        }
    }

    /** The country whose land this is, as an invasion needs it. */
    public record Land(UUID id, String name, java.util.Set<UUID> members, int era) {}

    /** The country that owns this spot, or null in the wild and when Countries is absent. */
    public Land land(org.bukkit.Location at) {
        try {
            CountriesAPI api = CountriesProvider.get();
            return api == null ? null : api.getCountryAt(at)
                    .map(c -> new Land(c.id(), c.name(), java.util.Set.copyOf(c.members()), c.eraIndex())).orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    public boolean sameCountry(UUID a, UUID b) {
        try {
            CountriesAPI api = CountriesProvider.get();
            if (api == null) return false;
            var own = api.getCountryOf(a).map(CountryView::id);
            return own.isPresent() && own.equals(api.getCountryOf(b).map(CountryView::id));
        } catch (Throwable t) {
            return false;
        }
    }

    /** Whether a country or an alliance owns this chunk. False when Countries is absent. */
    public boolean claimed(World world, int chunkX, int chunkZ) {
        try {
            CountriesAPI api = CountriesProvider.get();
            // Alliance land has no country of its own, but a stranger can't build on either.
            return api != null && !api.canBuild(STRANGER, new ChunkPos(world.getName(), chunkX, chunkZ));
        } catch (Throwable t) {
            return false;
        }
    }
}
