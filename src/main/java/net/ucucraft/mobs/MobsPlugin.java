package net.ucucraft.mobs;

import java.util.List;
import java.util.random.RandomGenerator;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.ucucraft.mobs.cluster.ClusterFinder;
import net.ucucraft.mobs.command.MobsCommand;
import net.ucucraft.mobs.companion.Stables;
import net.ucucraft.mobs.config.ConfigManager;
import net.ucucraft.mobs.difficulty.DifficultyService;
import net.ucucraft.mobs.hook.CountriesHook;
import net.ucucraft.mobs.drops.DropService;
import net.ucucraft.mobs.drops.Perks;
import eu.northsoft.bettermob.api.BetterMobAPI;
import net.ucucraft.mobs.lang.LangManager;
import net.ucucraft.mobs.metric.MetricService;
import net.ucucraft.mobs.mob.MobTags;
import net.ucucraft.mobs.variant.RegionalVariants;
import net.ucucraft.mobs.variant.MobShowcase;
import net.ucucraft.mobs.pirate.Pirates;
import net.ucucraft.mobs.reward.RewardService;
import net.ucucraft.mobs.scaling.IgnoreTargetListener;
import net.ucucraft.mobs.scaling.ScalingService;
import net.ucucraft.mobs.scaling.SpawnGuard;
import net.ucucraft.mobs.scaling.SpawnScalingListener;
import net.ucucraft.mobs.swarm.Grounds;
import net.ucucraft.mobs.swarm.SwarmDeathListener;
import net.ucucraft.mobs.swarm.SwarmService;
import org.bukkit.plugin.java.JavaPlugin;

@SuppressWarnings("UnstableApiUsage")
public final class MobsPlugin extends JavaPlugin {

    private final RandomGenerator random = RandomGenerator.getDefault();

    private ConfigManager config;
    private LangManager lang;
    private MetricService metrics;
    private DifficultyService difficulty;
    private SpawnScalingListener spawnScaling;
    private RegionalVariants variants;
    private MobShowcase showcase;
    private RewardService rewards;
    private SwarmService swarm;
    private net.ucucraft.mobs.swarm.Invasions invasions;
    private Pirates pirates;
    private Stables stables;
    private DropService drops;

    @Override
    public void onEnable() {
        config = new ConfigManager(this);
        lang = new LangManager(this);

        CountriesHook countries = new CountriesHook();
        BetterMobAPI engine = BetterMobAPI.get();
        MobTags tags = new MobTags(this);
        SpawnGuard guard = new SpawnGuard();

        metrics = new MetricService(countries);
        difficulty = new DifficultyService(metrics);
        ScalingService scaling = new ScalingService(tags);
        spawnScaling = new SpawnScalingListener(difficulty, scaling, engine, tags, guard, random);
        rewards = new RewardService(random, MobsPlugin::customItem);
        Grounds grounds = new Grounds(countries);
        swarm = new SwarmService(this, new ClusterFinder(), engine, tags, guard, difficulty, grounds, random);

        variants = new RegionalVariants(this, random, tags, engine, guard, grounds);
        drops = new DropService(this, random, countries, lang, MobsPlugin::customItem);
        variants.drops(drops);
        swarm.warbands(variants.warbands());
        invasions = new net.ucucraft.mobs.swarm.Invasions(this, countries, variants.warbands(), rewards, difficulty, tags, lang, random);
        getServer().getPluginManager().registerEvents(invasions, this);
        showcase = new MobShowcase(this, engine, guard, tags, variants);
        getServer().getPluginManager().registerEvents(showcase, this);
        var bestiary = new net.ucucraft.mobs.variant.Bestiary(this, variants, drops, tags, lang);
        reloadAll();
        bestiary.start();
        stables = new Stables(this, variants.wardrobe(), lang, random);
        variants.stables(stables);
        showcase.stables(stables);
        if (Pirates.possible()) pirates = new Pirates(this, variants, lang, rewards, difficulty, random);
        else getLogger().info("BlockShips is not installed, so no pirate ships will sail.");
        getServer().getScheduler().runTaskTimer(this, variants::patrols, 600, 600);
        getServer().getScheduler().runTaskTimer(this, variants::voyages, 400, 400);

        getServer().getPluginManager().registerEvents(variants, this);
        getServer().getPluginManager().registerEvents(drops, this);
        getServer().getPluginManager().registerEvents(new Perks(this, drops, lang, random, RegionalVariants::regionAt), this);
        getServer().getPluginManager().registerEvents(spawnScaling, this);
        getServer().getPluginManager().registerEvents(new IgnoreTargetListener(difficulty, tags), this);
        getServer().getPluginManager().registerEvents(new SwarmDeathListener(tags, rewards), this);

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> event.registrar()
                .register("bestiary", "Mobs you have met", List.of("бестіарій"), bestiary));
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> event.registrar()
                .register("mobs", "UCUCraft mobs", List.of(),
                        new MobsCommand(lang, difficulty, swarm, showcase, pirates, stables, invasions, this::reloadAll)));
    }

    @Override
    public void onDisable() {
        if (pirates != null) pirates.stop();
        if (stables != null) stables.stop();
        if (showcase != null) showcase.stop();
        if (variants != null) variants.stop();
        if (invasions != null) invasions.stop();
        if (swarm != null) {
            swarm.stop();
        }
    }

    private static org.bukkit.inventory.ItemStack customItem(String id) {
        if (!org.bukkit.Bukkit.getPluginManager().isPluginEnabled("UcucraftItems")) return null;
        var items = org.bukkit.Bukkit.getServicesManager().load(net.ucucraft.items.api.ItemsApi.class);
        return items == null ? null : items.create(id, 1);
    }

    /** Reloads config, language and every service's settings. */
    public void reloadAll() {
        config.reload();
        lang.reload(config.language(), config.prefixEnabled());
        metrics.reload(config.section("difficulty"));
        difficulty.reload(config.section("difficulty"));
        spawnScaling.reload(config.section("scaling"));
        variants.reload();
        drops.reload();
        rewards.reload(config.section("rewards"));
        swarm.reload(config.section("events.swarm"));
        invasions.reload(config.section("events.invasion"), config.section("events.swarm"));
    }
}
