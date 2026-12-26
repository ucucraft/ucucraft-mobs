package net.ucucraft.mobs.variant;

import eu.northsoft.bettermob.api.BetterMobAPI;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.tracker.EntityTrackerRegistry;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.ucucraft.mobs.lang.LangManager;
import net.ucucraft.mobs.lang.Msg;
import net.ucucraft.mobs.mob.MobTags;
import net.ucucraft.mobs.scaling.SpawnGuard;
import net.ucucraft.mobs.variant.ShowcaseIndex.Entry;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.net.URI;
import java.net.MalformedURLException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Stream;

import static net.kyori.adventure.text.format.NamedTextColor.*;

/** One temporary exhibit per operator. The live mode intentionally enables ordinary combat AI. */
public final class MobShowcase implements Listener {
    private static final UUID PACK = UUID.fromString("29fe842e-22dc-46ee-8902-6d81f64f6553");
    private final JavaPlugin plugin;
    private final BetterMobAPI engine;
    private final SpawnGuard guard;
    private final MobTags tags;
    private final ShowcaseIndex index;
    private final Bodies bodies;
    private final RegionalVariants variants;
    private BukkitTask verification;
    private net.ucucraft.mobs.companion.Stables stables;
    private final Map<UUID, Session> sessions = new HashMap<>();

    private static final class Session {
        int position = -1;
        int clip;
        boolean heads;
        LivingEntity exhibit;
        BukkitTask timer;

        void clear() {
            if (timer != null) timer.cancel();
            if (exhibit != null && exhibit.isValid()) exhibit.remove();
            exhibit = null;
            timer = null;
        }
    }

    public MobShowcase(JavaPlugin plugin, BetterMobAPI engine, SpawnGuard guard, MobTags tags, RegionalVariants variants) {
        bodies = variants.bodies();
        this.variants = variants;
        this.plugin = plugin;
        this.engine = engine;
        this.guard = guard;
        this.tags = tags;
        index = new ShowcaseIndex(plugin.getResource("roster.tsv"), plugin.getResource("head-profiles.tsv"));
    }

    public void stables(net.ucucraft.mobs.companion.Stables stables) { this.stables = stables; }

    public List<String> suggest(String[] args) {
        Stream<String> choices;
        if (args.length == 2) choices = Stream.concat(
                Stream.of("next", "prev", "auto", "live", "act", "clear", "skin", "check", "pack"),
                index.models.stream().map(Entry::id));
        else if (args.length == 3 && args[1].equalsIgnoreCase("skin")) choices = index.heads.stream().map(Entry::id);
        else if (args.length == 3 && args[1].equalsIgnoreCase("live")) choices = index.models.stream().map(Entry::id);
        else if (args.length == 3 && args[1].equalsIgnoreCase("act")) choices = CLIPS.stream();
        else return List.of();
        String prefix = args[args.length-1].toLowerCase(Locale.ROOT);
        return choices.filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }

    public void execute(CommandSender sender, String[] args, LangManager lang) {
        String action = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "next";
        if (action.equals("check")) {
            var missing = new ArrayList<String>();
            int total = 0;
            for (var entry : index.assets.entrySet()) {
                boolean defined = engine.getMob(entry.getKey()).filter(info -> info.modelId().isEmpty()).isPresent();
                for (String model : entry.getValue()) {
                    total++;
                    if (!defined || BetterModel.modelOrNull(model) == null) missing.add(model);
                }
            }
            lang.sendRaw(sender, Msg.TEST_CHECK, Placeholder.unparsed("ready", (total - missing.size()) + "/" + total),
                    Placeholder.unparsed("heads", Integer.toString(index.heads.size())),
                    Placeholder.unparsed("missing", missing.stream().limit(5).toList().toString()));
            return;
        }
        if (action.equals("verify") && (sender instanceof org.bukkit.command.ConsoleCommandSender
                || sender instanceof org.bukkit.command.RemoteConsoleCommandSender)) {
            verify(sender);
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Use /mobs test in game, or /mobs test check here.");
            return;
        }
        if (action.equals("clear") || action.equals("stop")) {
            clear(player);
            player.sendMessage(Component.text("Test cleared.", GREEN));
            return;
        }
        if (action.equals("pack")) {
            if (!pack(player)) player.sendMessage(Component.text("No model pack configured.", RED));
            return;
        }
        Session session = sessions.computeIfAbsent(player.getUniqueId(), key -> new Session());
        if (action.equals("act")) {
            act(player, session, args.length > 2 ? args[2].toLowerCase(Locale.ROOT) : null);
            return;
        }
        boolean live = action.equals("live");
        boolean auto = action.equals("auto") || action.equals("all");
        boolean navigating = action.equals("next") || action.equals("prev");
        boolean heads = action.equals("skin") || (navigating && session.heads);
        String token = live || action.equals("skin") || auto ? args.length > 2 ? args[2] : "1" : action;
        List<Entry> pool = heads ? index.heads : index.models;
        int position = live && args.length == 2 && !session.heads && session.position >= 0
                ? session.position : ShowcaseIndex.select(pool, token, session.position);
        if (position < 0) {
            player.sendMessage(Component.text("Use /mobs test <1–" + index.models.size() + " | id | next | prev | auto | live | act | skin | clear>", YELLOW));
            return;
        }
        show(player, session, pool, position, live, auto);
    }

    private boolean ready(Entry e) {
        return e.head() || engine.getMob(e.id()).filter(info -> info.modelId().isEmpty()
                && BetterModel.modelOrNull(e.model()) != null).isPresent();
    }

    private void show(Player player, Session session, List<Entry> pool, int pos, boolean live, boolean auto) {
        Entry entry = pool.get(pos);
        if (!ready(entry)) {
            player.sendMessage(Component.text("Model unavailable: " + entry.id(), RED));
            return;
        }
        Location spot = spot(player, live ? 7 : 4);
        if (spot == null) {
            player.sendMessage(Component.text("Face a flat, open area with three blocks of headroom.", YELLOW));
            return;
        }
        LivingEntity entity = entry.head() ? head(spot, entry.hash())
                : spawn(entry, spot);
        if (entity == null || !entity.isValid()) {
            player.sendMessage(Component.text("Spawn failed for " + entry.id(), RED));
            return;
        }
        session.clear();
        session.exhibit = entity;
        session.position = pos;
        session.heads = entry.head();
        entity.setPersistent(false);
        entity.setCanPickupItems(false);
        entity.setCustomNameVisible(true);
        if (!live) {
            entity.setAI(false);
            entity.setInvulnerable(true);
            entity.setSilent(true);
            entity.setCollidable(false);
            if (entity instanceof Zombie zombie) zombie.setShouldBurnInDay(false);
            if (entity instanceof AbstractSkeleton skeleton) skeleton.setShouldBurnInDay(false);
        }
        player.sendMessage(Component.text((live ? "LIVE " : "") + (pos+1) + "/" + pool.size() + "  " + entry.id(), GOLD)
                .append(Component.text("  " + entry.label(), GRAY)));
        Component controls = button("‹ Prev", "prev").append(button("Next ›", "next"));
        if (!entry.head() && !live) controls = controls.append(button("Act", "act")).append(button("Live", "live"));
        player.sendMessage(controls.append(button("Clear", "clear")));
        if (!entry.head() && !visible(entity, entry))
            player.sendMessage(Component.text("The model did not attach. Check the server log.", RED));
        if (auto && pos + 1 < pool.size()) {
            session.timer = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!player.hasPermission("ucucraft.mobs.admin.test")) clear(player);
                else {
                    session.clear();
                    show(player, session, pool, pos + 1, false, true);
                }
            }, 120);
        } else {
            session.timer = Bukkit.getScheduler().runTaskLater(plugin, session::clear, 20 * (auto ? 6 : 120));
        }
    }

    /** Mounts get their body and model from the stables, everything else from the mob engine. */
    private LivingEntity spawn(Entry entry, Location at) {
        var steed = net.ucucraft.mobs.companion.Steed.of(entry.id().replaceFirst("^sea_", ""));
        return steed != null && stables != null ? stables.hatch(steed, at, true)
                : guard.spawn(engine, entry.id(), at, MobTags.Origin.TEST);
    }

    private boolean visible(LivingEntity entity, Entry entry) {
        var registry = EntityTrackerRegistry.registry(entity.getUniqueId());
        return registry != null && !entity.isInvisible() && index.assets.get(entry.id()).stream()
                .map(registry::tracker).anyMatch(t -> t != null && t.hideOption().visibility());
    }

    /** Blocks from spawn within which a player could see the model test. */
    private static final int WATCHED = 160;

    /** Server console smoke test. Remove each exhibit before its first AI tick. */
    private void verify(CommandSender sender) {
        if (verification != null) {
            sender.sendMessage("A model test is already running.");
            return;
        }
        var world = Bukkit.getWorlds().getFirst();
        var at = world.getSpawnLocation().toBlockLocation().add(.5, 0, .5);
        at.setY(world.getMaxHeight()-5);
        // An empty server keeps no chunks loaded, and a mob in an unloaded chunk is never valid.
        world.addPluginChunkTicket(at.getBlockX() >> 4, at.getBlockZ() >> 4, plugin);
        var entries = index.models.iterator();
        var failed = new ArrayList<String>();
        sender.sendMessage("Testing each model on its mob. Results will appear in the server log.");
        int[] waited = {0};
        verification = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            // The mobs appear one by one high above spawn. A player who could see them pauses the test.
            boolean watched = entries.hasNext() && world.getPlayers().stream().anyMatch(p ->
                    Math.hypot(p.getX() - at.getX(), p.getZ() - at.getZ()) < WATCHED);
            if (watched) {
                if (waited[0]++ % 1200 == 0)
                    plugin.getLogger().info("Model test waits: a player is within " + WATCHED + " blocks of spawn.");
                if (waited[0] < 6000) return;
            }
            if (!entries.hasNext() || watched) {
                verification.cancel();
                world.removePluginChunkTicket(at.getBlockX() >> 4, at.getBlockZ() >> 4, plugin);
                verification = null;
                plugin.getLogger().info(entries.hasNext() ? "Model test stopped before the end: players stayed within " + WATCHED + " blocks of spawn for 5 minutes. Run it again later."
                        : "Verified models " + (index.models.size()-failed.size()) + "/"
                        + index.models.size() + ". Failed " + failed);
                return;
            }
            Entry entry = entries.next();
            LivingEntity mob = null;
            try {
                if (ready(entry)) mob = spawn(entry, at.clone());
                if (mob == null) failed.add(entry.id() + " (not spawned)");
                else if (!visible(mob, entry)) failed.add(entry.id() + " (no model)");
            } catch (RuntimeException ex) {
                failed.add(entry.id());
                plugin.getLogger().warning(entry.id() + " test failed " + ex);
            } finally {
                if (mob != null) mob.remove();
            }
        }, 40, 1);
    }

    private static Component button(String title, String command) {
        return Component.text("[" + title + "] ", command.equals("live") ? RED : AQUA)
                .clickEvent(ClickEvent.runCommand("/mobs test " + command));
    }

    private static Location spot(Player player, int distance) {
        Location from = player.getLocation().clone();
        from.setPitch(0);
        var direction = from.getDirection();
        for (int delta : new int[]{0, 1, -1}) {
            Location center = from.clone().add(direction.clone().multiply(distance + delta)).toBlockLocation().add(.5, 0, .5);
            if (!center.isChunkLoaded() || !center.getWorld().getWorldBorder().isInside(center)) continue;
            for (int dy : new int[]{0, -1, 1, -2, 2}) {
                var at = center.clone().add(0, dy, 0);
                var feet = at.getBlock();
                if (!feet.getRelative(0,-1,0).getType().isSolid() || !at.getNearbyPlayers(1.5).isEmpty()) continue;
                boolean clear = true;
                for (int y = 0; y < 3; y++)
                    if (!feet.getRelative(0,y,0).isPassable() || feet.getRelative(0,y,0).isLiquid()) clear = false;
                if (clear) return at.setDirection(from.toVector().subtract(at.toVector()).setY(0));
            }
        }
        return null;
    }

    private static LivingEntity head(Location spot, String hash) {
        var item = new ItemStack(Material.PLAYER_HEAD);
        var profile = Bukkit.createPlayerProfile(UUID.nameUUIDFromBytes(hash.getBytes(StandardCharsets.US_ASCII)));
        var textures = profile.getTextures();
        try {
            textures.setSkin(URI.create("https://textures.minecraft.net/texture/" + hash).toURL());
        } catch (MalformedURLException impossible) {
            throw new IllegalArgumentException(impossible);
        }
        profile.setTextures(textures);
        item.editMeta(SkullMeta.class, meta -> meta.setOwnerProfile(profile));
        return spot.getWorld().spawn(spot, ArmorStand.class, stand -> {
            stand.setVisible(false);
            stand.setMarker(true);
            stand.setGravity(false);
            stand.setPersistent(false);
            stand.getEquipment().setHelmet(item);
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() == null || tags.origin(event.getEntity()) != MobTags.Origin.TEST) return;
        Session owner = sessions.get(event.getTarget().getUniqueId());
        if (owner == null || !event.getEntity().equals(owner.exhibit)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (tags.origin(event.getEntity()) == MobTags.Origin.TEST) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    @EventHandler public void quit(PlayerQuitEvent event) {
        clear(event.getPlayer());
        bodies.equipped(event.getPlayer().getUniqueId(), false);
    }
    @EventHandler public void packed(PlayerResourcePackStatusEvent event) {
        var status = event.getStatus();
        if (!PACK.equals(event.getID()) || status == PlayerResourcePackStatusEvent.Status.ACCEPTED
                || status == PlayerResourcePackStatusEvent.Status.DOWNLOADED) return;
        boolean loaded = status == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED;
        bodies.equipped(event.getPlayer().getUniqueId(), loaded);
        if (loaded) variants.refresh(event.getPlayer());
    }
    @EventHandler public void change(PlayerChangedWorldEvent event) { clear(event.getPlayer()); }
    @EventHandler public void join(PlayerJoinEvent event) { pack(event.getPlayer()); }

    private static final List<String> CLIPS = List.of("spawn", "walk", "chase", "aggro", "carry", "attack", "rear", "shoot", "swell", "swim", "graze", "hurt", "death",
            "slam", "lunge", "charge", "roll", "pounce", "dive", "spin", "spikes", "quake", "hurl", "bomb", "spit", "web", "volley",
            "breath", "hook", "roar", "guard", "burrow", "blink", "rally", "mend",
            "look", "root", "peck", "run", "sleep", "paw", "sit", "baby", "saddle");

    /** Play the named clip on the current exhibit, or the next one this model has. */
    private void act(Player player, Session session, String wanted) {
        if (session.exhibit == null || !session.exhibit.isValid()) {
            player.sendMessage(Component.text("Show a mob first with /mobs test <id>.", YELLOW));
            return;
        }
        for (int i = 0; i < CLIPS.size(); i++) {
            String clip = wanted != null ? wanted : CLIPS.get((session.clip + i) % CLIPS.size());
            if (bodies.preview(session.exhibit, clip)) {
                session.clip = (CLIPS.indexOf(clip) + 1) % CLIPS.size();
                player.sendMessage(Component.text("Playing " + clip + " ", GOLD).append(button("Next clip ›", "act")));
                return;
            }
            if (wanted != null) break;
        }
        player.sendMessage(Component.text("This model has no such clip.", YELLOW));
    }

    private boolean pack(Player player) {
        var config = plugin.getConfig();
        String url = config.getString("model-pack.url", "");
        String hash = config.getString("model-pack.sha1", "");
        if (!RegionalVariants.packConfigured(url, hash)) return false;
        player.sendResourcePacks(ResourcePackRequest.resourcePackRequest()
                .packs(ResourcePackInfo.resourcePackInfo(PACK, URI.create(url), hash))
                .required(false).replace(false).build());
        return true;
    }

    private void clear(Player player) {
        Session session = sessions.remove(player.getUniqueId());
        if (session != null) session.clear();
    }

    public void stop() {
        sessions.values().forEach(Session::clear);
        sessions.clear();
    }
}
