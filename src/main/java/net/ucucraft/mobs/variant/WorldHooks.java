package net.ucucraft.mobs.variant;

import net.ucucraft.naturalresources.api.ClimateMap;
import net.ucucraft.weather.api.WeatherApi;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Resolve optional plugins lazily and respect their world and radius checks. */
final class WorldHooks {
    static List<String> events(Location at) {
        if (!Bukkit.getPluginManager().isPluginEnabled("UcucraftWeather")) return List.of();
        var weather = Bukkit.getServicesManager().load(WeatherApi.class);
        return weather == null ? List.of() : weather.eventsAt(at);
    }

    /** Weather's season key in this world (spring, summer, autumn, winter), or null without Weather. */
    static String season(World world) {
        var weather = weather();
        return weather == null ? null : weather.season(world);
    }

    /** Air temperature in °C, or NaN without Weather. */
    static double temperature(Location at) {
        var weather = weather();
        return weather == null ? Double.NaN : weather.temperature(at);
    }

    /** A storm right here. Weather keeps the world's own rain switched off, so asking the world is not enough. */
    static boolean storm(Location at) {
        var weather = weather();
        var here = weather == null ? null : weather.weather(at);
        return here != null && (here.conditions().contains("storm") || here.conditions().contains("blizzard"));
    }

    private static WeatherApi weather() {
        if (!Bukkit.getPluginManager().isPluginEnabled("UcucraftWeather")) return null;
        return Bukkit.getServicesManager().load(WeatherApi.class);
    }

    /** A UCUCraft Items item, or null when Items is absent or has no such id. */
    static ItemStack item(String id) {
        if (!Bukkit.getPluginManager().isPluginEnabled("UcucraftItems")) return null;
        var items = Bukkit.getServicesManager().load(net.ucucraft.items.api.ItemsApi.class);
        return items == null ? null : items.create(id, 1);
    }

    static String region(Location at) {
        if (!Bukkit.getPluginManager().isPluginEnabled("UcucraftNaturalResources")) return null;
        var map = Bukkit.getServicesManager().load(ClimateMap.class);
        var column = map == null ? null : map.column(at.getWorld(), at.getBlockX(), at.getBlockZ());
        return column == null ? null : column.region();
    }
}
