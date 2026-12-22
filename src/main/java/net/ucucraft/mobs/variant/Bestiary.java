package net.ucucraft.mobs.variant;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.event.PluginStartReloadEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.ucucraft.mobs.companion.Steed;
import net.ucucraft.mobs.drops.DropService;
import net.ucucraft.mobs.lang.LangManager;
import net.ucucraft.mobs.mob.MobTags;
import net.ucucraft.mobs.variant.Roster.Variant;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/**
 * /bestiary: every mob of ours. One the player has met shows its picture, name, drops and home, and the rest are black
 * shapes. Seeing a mob up close or trading blows with it counts as meeting it. The pictures come with the server
 * content (UcucraftMobs/bestiary) and travel in BetterModel's pack.
 */
public final class Bestiary implements Listener, Runnable, BasicCommand {
    /** The tabs along the top, in order. */
    enum Section {
        LANDS(Material.GRASS_BLOCK), ANIMALS(Material.WHEAT), MOUNTS(Material.SADDLE), EVERYDAY(Material.LEATHER_CHESTPLATE),
        CAVES(Material.POINTED_DRIPSTONE), SEAS(Material.HEART_OF_THE_SEA), EVENTS(Material.LIGHTNING_ROD),
        PIRATES(Material.SPYGLASS), ENCOUNTERS(Material.IRON_SWORD);
        final Material icon;
        Section(Material icon) { this.icon = icon; }
        String key() { return name().toLowerCase(Locale.ROOT); }

        static Section of(Variant v, String home) {
            if (Steed.of(v.slug()) != null) return MOUNTS;
            return switch (home.charAt(0)) {
                case '@' -> ANIMALS;
                case '+' -> EVERYDAY;
                case '^' -> CAVES;
                case '~' -> SEAS;
                case '*' -> EVENTS;
                case '-' -> v.pool().equals("black_sails") ? PIRATES : ENCOUNTERS;
                default -> LANDS;
            };
        }
    }

    private static final int PAGE = 36, FIRST = 9, BACK = 45, BOOK = 49, NEXT = 53;
    /** On a mob's own page: its picture spreads over the nine slots around this one. */
    private static final int PORTRAIT = 10, HOME = 28;
    private static final int[] DROPS = {4, 5, 6, 7, 8, 13, 14, 15, 16, 17, 22, 23, 24, 25, 26, 31, 32, 33, 34, 35, 40, 41, 42, 43, 44};
    private static final int LISTED = 8;
    private static final double SIGHT = 28;

    private final JavaPlugin plugin;
    private final RegionalVariants variants;
    private final DropService drops;
    private final MobTags tags;
    private final LangManager lang;
    private final NamespacedKey met;
    private final Map<UUID, Set<String>> known = new HashMap<>();
    private final Set<String> drawn = new HashSet<>();

    public Bestiary(JavaPlugin plugin, RegionalVariants variants, DropService drops, MobTags tags, LangManager lang) {
        this.plugin = plugin;
        this.variants = variants;
        this.drops = drops;
        this.tags = tags;
        this.lang = lang;
        met = new NamespacedKey(plugin, "bestiary");
        var files = new File(plugin.getDataFolder(), "bestiary/small").list((dir, name) -> name.endsWith(".png"));
        if (files != null) for (String name : files) drawn.add(name.substring(0, name.length() - 4));
        if (drawn.isEmpty()) plugin.getLogger().warning("No pictures in UcucraftMobs/bestiary, so /bestiary shows plain items. Extract sea-content.zip.");
        BetterModel.eventBus().subscribe(kr.toxicity.model.api.bukkit.event.BukkitEventApplication.of(plugin), PluginStartReloadEvent.class, event -> pack(event.zipper().assets()));
    }

    public void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this, 40, 40);
    }

    // ------------------------------------------------------------------ pictures

    /** Two sizes of each picture. A flat face takes its tint from the item, so black paint makes the silhouette. */
    private void pack(kr.toxicity.model.api.pack.PackAssets assets) {
        String root = "assets/" + met.getNamespace() + "/";
        for (String slug : drawn) for (String size : List.of("small", "big")) {
            String id = "bestiary/" + size + "/" + slug, full = met.getNamespace() + ":item/" + id;
            assets.add(root + "textures/item/" + id + ".png", () -> read(new File(plugin.getDataFolder(), id + ".png")));
            assets.add(root + "models/item/" + id + ".json", () -> Portraits.model(full, size.equals("big")).getBytes(StandardCharsets.UTF_8));
            assets.add(root + "items/" + id + ".json", () -> Portraits.item(full, size.equals("big")).getBytes(StandardCharsets.UTF_8));
        }
    }

    private static byte[] read(File file) {
        try {
            return Files.readAllBytes(file.toPath());
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    // ------------------------------------------------------------------ meeting

    /** The mobs a player has met. The first look counts the kills BetterMob has on record. */
    private Set<String> known(Player player) {
        return known.computeIfAbsent(player.getUniqueId(), id -> {
            String saved = player.getPersistentDataContainer().get(met, PersistentDataType.STRING);
            if (saved != null) return new HashSet<>(Arrays.asList(saved.split(",")));
            var found = new HashSet<String>();
            var file = new File(plugin.getDataFolder().getParentFile(), "BetterMob/kills.yml");
            var kills = file.isFile() ? YamlConfiguration.loadConfiguration(file).getConfigurationSection("players." + id + ".kills") : null;
            if (kills != null) for (String mob : kills.getKeys(false)) {
                Variant v = variants.roster().byId.get(mob);
                if (v != null) found.add(v.slug());
            }
            save(player, found);
            return found;
        });
    }

    private void save(Player player, Set<String> found) {
        player.getPersistentDataContainer().set(met, PersistentDataType.STRING, String.join(",", new TreeSet<>(found)));
    }

    private void meet(Player player, Variant v) {
        var found = known(player);
        if (!found.add(v.slug())) return;
        save(player, found);
        // The shared rule for the action bar: Weather's season line waits until this moment.
        player.setMetadata("ucucraft-actionbar", new org.bukkit.metadata.FixedMetadataValue(plugin, System.currentTimeMillis() + 3000));
        player.sendActionBar(text("met", Placeholder.unparsed("mob", RegionalVariants.displayName(v))));
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, .8f, 1);
    }

    @Override
    public void run() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getGameMode() == GameMode.SPECTATOR || player.isDead()) continue;
            var eye = player.getEyeLocation();
            for (Entity entity : player.getNearbyEntities(SIGHT, SIGHT, SIGHT)) {
                Variant v = metBy(entity);
                // Seeing a chest or a patch of sand does not give away what hides in it.
                if (v == null || v.kin() == Kin.MIMIC || v.kin() == Kin.ANTLION || known(player).contains(v.slug())) continue;
                var way = entity.getLocation().add(0, entity.getHeight() / 2, 0).toVector().subtract(eye.toVector());
                if (way.lengthSquared() > SIGHT * SIGHT || way.lengthSquared() > 4 && way.normalize().dot(eye.getDirection()) < .6) continue;
                if (player.hasLineOfSight(entity)) meet(player, v);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlow(EntityDamageByEntityEvent event) {
        Entity from = event.getDamager() instanceof Projectile shot && shot.getShooter() instanceof Entity shooter ? shooter : event.getDamager();
        if (from instanceof Player player) blow(player, event.getEntity());
        if (event.getEntity() instanceof Player player) blow(player, from);
    }

    private void blow(Player player, Entity other) {
        Variant v = metBy(other);
        if (v != null) meet(player, v);
    }

    /** The mob behind an entity, or null for ordinary mobs and for the copies of the model showcase. */
    private Variant metBy(Entity entity) {
        return entity instanceof Mob && tags.origin(entity) != MobTags.Origin.TEST ? variants.variant(entity) : null;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) { known.remove(event.getPlayer().getUniqueId()); }

    // ------------------------------------------------------------------ pages

    private static final class Page implements InventoryHolder {
        final Section section;
        final int page;
        /** Null on a list of mobs. */
        final Variant mob;
        /** An admin's view with nothing hidden. */
        final boolean all;
        final Map<Integer, Runnable> clicks = new HashMap<>();
        Inventory inventory;
        Page(Section section, int page, Variant mob, boolean all) {
            this.section = section;
            this.page = page;
            this.mob = mob;
            this.all = all;
        }
        @Override
        public @NotNull Inventory getInventory() { return inventory; }
    }

    @Override
    public void execute(@NotNull CommandSourceStack source, @NotNull String[] args) {
        if (!(source.getSender() instanceof Player player)) {
            source.getSender().sendMessage(text("players-only"));
            return;
        }
        boolean all = args.length > 0 && args[0].equalsIgnoreCase("all") && player.hasPermission("ucucraft.mobs.admin.test");
        list(player, Section.LANDS, 0, all);
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack source, @NotNull String[] args) {
        return args.length < 2 && source.getSender().hasPermission("ucucraft.mobs.admin.test") ? List.of("all") : List.of();
    }

    private List<Variant> members(Section section) {
        var roster = variants.roster();
        return roster.byId.values().stream().filter(v -> Section.of(v, roster.home(v)) == section).toList();
    }

    private void list(Player player, Section section, int page, boolean all) {
        var found = known(player);
        var mobs = members(section);
        int pages = Math.max(1, Math.ceilDiv(mobs.size(), PAGE));
        var view = new Page(section, page, null, all);
        view.inventory = Bukkit.createInventory(view, 54, text("title", Placeholder.component("section", text("section." + section.key())),
                number("page", page + 1), number("pages", pages)));
        for (Section other : Section.values()) {
            var theirs = members(other);
            var tab = button(other.icon, text("section." + other.key()), List.of(text("count", number("met", count(theirs, found)), number("total", theirs.size()))));
            tab.editMeta(meta -> {
                meta.setEnchantmentGlintOverride(other == section);
                meta.addItemFlags(org.bukkit.inventory.ItemFlag.values());
            });
            put(view, other.ordinal(), tab, other == section ? null : () -> list(player, other, 0, all));
        }
        for (int i = 0; i < PAGE && page * PAGE + i < mobs.size(); i++) {
            Variant v = mobs.get(page * PAGE + i);
            boolean open = all || found.contains(v.slug());
            put(view, FIRST + i, entry(v, open, false), open ? () -> detail(player, v, page, all) : null);
        }
        if (page > 0) put(view, BACK, button(Material.ARROW, text("previous"), List.of()), () -> list(player, section, page - 1, all));
        if (page + 1 < pages) put(view, NEXT, button(Material.ARROW, text("next"), List.of()), () -> list(player, section, page + 1, all));
        var everyone = variants.roster().byId.values();
        put(view, BOOK, button(Material.BOOK, text("total", number("met", count(everyone, found)), number("total", everyone.size())),
                List.of(text("help"))), null);
        player.openInventory(view.inventory);
    }

    private void detail(Player player, Variant v, int page, boolean all) {
        var section = Section.of(v, variants.roster().home(v));
        var view = new Page(section, page, v, all);
        String name = RegionalVariants.displayName(v);
        view.inventory = Bukkit.createInventory(view, 54, Component.text(name));
        put(view, PORTRAIT, entry(v, true, true), null);
        put(view, HOME, button(Material.FILLED_MAP, text("where"), List.of(home(v))), null);
        int at = 0;
        for (var row : variants.listing(v)) {
            if (at == DROPS.length) break;
            var item = drops.sample(row.loot(), name, place(v));
            if (item == null) continue;
            item.editMeta(meta -> {
                var lore = new ArrayList<Component>(List.of(text("chance", Placeholder.unparsed("chance", Portraits.percent(row.chance())))));
                if (meta.lore() != null) lore.addAll(meta.lore());
                meta.lore(lore);
            });
            put(view, DROPS[at++], item, null);
        }
        if (at == 0 && !ordinary(v)) put(view, DROPS[0], button(Material.BARRIER, text("no-drops"), List.of()), null);
        else if (ordinary(v) && at < DROPS.length) put(view, DROPS[at], button(Material.BUNDLE, usual(v), List.of()), null);
        put(view, BACK, button(Material.ARROW, text("back"), List.of()), () -> list(player, section, page, all));
        player.openInventory(view.inventory);
    }

    private void put(Page view, int slot, ItemStack item, Runnable click) {
        view.inventory.setItem(slot, item);
        if (click != null) view.clicks.put(slot, click);
    }

    /** A mob's picture. Until it is met only the black shape shows, without a name. */
    private ItemStack entry(Variant v, boolean open, boolean big) {
        var lore = new ArrayList<Component>();
        if (!open) lore.add(text("unmet"));
        else {
            lore.add(text("home", Placeholder.component("place", home(v))));
            var lines = new ArrayList<Component>();
            for (var row : variants.listing(v)) {
                var item = drops.sample(row.loot(), RegionalVariants.displayName(v), place(v));
                if (item != null) lines.add(text("drop", Placeholder.component("item", item.effectiveName().decoration(TextDecoration.ITALIC, false)), Placeholder.unparsed("chance", Portraits.percent(row.chance()))));
            }
            int more = lines.size() - LISTED;
            if (!lines.isEmpty()) lore.add(text("drops"));
            lore.addAll(more > 1 ? lines.subList(0, LISTED) : lines);
            if (more > 1) lore.add(text("more", number("count", more)));
            if (ordinary(v)) lore.add(usual(v));
            else if (lines.isEmpty()) lore.add(text("no-drops"));
            if (!big) lore.add(text("open"));
        }
        var item = button(Material.PAPER, open ? text("name", Placeholder.unparsed("mob", RegionalVariants.displayName(v))) : text("unknown"), lore);
        if (!drawn.contains(v.slug())) return item;
        item.editMeta(meta -> {
            meta.setItemModel(new NamespacedKey(met.getNamespace(), "bestiary/" + (big ? "big/" : "small/") + v.slug()));
            var data = meta.getCustomModelDataComponent();
            data.setColors(List.of(open ? Color.WHITE : Color.BLACK));
            meta.setCustomModelDataComponent(data);
        });
        return item;
    }

    /** Whether it keeps the drops of the vanilla mob it is dressed over. */
    private static boolean ordinary(Variant v) { return !v.sea() && v.kin() == null; }

    private Component usual(Variant v) {
        return text("usual", Placeholder.component("mob", Component.translatable(EntityType.valueOf(v.species()).translationKey())));
    }

    /** The name an artifact gives as its origin. */
    private static String place(Variant v) { return DropService.title(v.pool()); }

    private Component home(Variant v) {
        var roster = variants.roster();
        Steed steed = Steed.of(v.slug());
        String kind = roster.home(v), pool = v.pool();
        String land = steed != null ? steed.home() : kind.startsWith("@") ? kind.substring(1) : pool;
        var regions = roster.regionsOf(land);
        if (!regions.isEmpty()) return Component.join(JoinConfiguration.commas(true),
                regions.stream().map(region -> Component.text(DropService.title(region))).toList());
        return text("place." + (steed == null ? pool : steed.swims() ? "warm_sea" : "caves"));
    }

    private static int count(Collection<Variant> mobs, Set<String> found) {
        return (int) mobs.stream().filter(v -> found.contains(v.slug())).count();
    }

    private Component text(String key, TagResolver... values) {
        return lang.text("bestiary." + key, values).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    private static TagResolver number(String key, int value) { return Placeholder.unparsed(key, String.valueOf(value)); }

    private static ItemStack button(Material material, Component name, List<Component> lore) {
        var item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(name);
            meta.lore(lore);
        });
        return item;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof Page view)) return;
        event.setCancelled(true);
        var click = event.getClickedInventory() == view.inventory ? view.clicks.get(event.getSlot()) : null;
        if (click == null || !(event.getWhoClicked() instanceof Player player)) return;
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, .6f, 1.1f);
        // A menu must not be swapped inside its own click event.
        Bukkit.getScheduler().runTask(plugin, click);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Page) event.setCancelled(true);
    }
}
