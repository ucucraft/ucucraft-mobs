package net.ucucraft.mobs.drops;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.ucucraft.mobs.lang.LangManager;
import net.ucucraft.mobs.lang.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.data.Ageable;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;
import java.util.function.Function;
import java.util.random.RandomGenerator;

/**
 * What artifacts do beyond their vanilla base (docs/RELICS.md, storied artifacts): bows and shields of a
 * higher tier, and the one small perk of each storied base. None of them adds damage, armour or speed,
 * apart from the bow tiers that stand in for the material other weapons have.
 */
public final class Perks implements Listener {
    private static final Set<Material> LOOSE = EnumSet.of(Material.SAND, Material.RED_SAND, Material.GRAVEL, Material.CLAY,
            Material.MUD, Material.SNOW, Material.SNOW_BLOCK, Material.SUSPICIOUS_SAND, Material.SUSPICIOUS_GRAVEL);
    private static final Map<String, Double> BOW_DAMAGE = Map.of("stone", 1.0, "copper", 1.0, "iron", 1.05, "diamond", 1.1);
    private final Plugin plugin;
    private final DropService drops;
    private final LangManager lang;
    private final RandomGenerator random;
    private final Function<Location, String> region;
    private final Map<UUID, Long> prospected = new HashMap<>();

    public Perks(Plugin plugin, DropService drops, LangManager lang, RandomGenerator random, Function<Location, String> region) {
        this.plugin = plugin;
        this.drops = drops;
        this.lang = lang;
        this.random = random;
        this.region = region;
    }

    static Msg message(String base) {
        return switch (base) {
            case "sword" -> Msg.DROP_PERK_SWORD;
            case "axe" -> Msg.DROP_PERK_AXE;
            case "pickaxe" -> Msg.DROP_PERK_PICKAXE;
            case "shovel" -> Msg.DROP_PERK_SHOVEL;
            case "hoe" -> Msg.DROP_PERK_HOE;
            case "spear" -> Msg.DROP_PERK_SPEAR;
            case "bow" -> Msg.DROP_PERK_BOW;
            default -> Msg.DROP_PERK_SHIELD;
        };
    }

    private String perk(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(drops.perk, PersistentDataType.STRING);
    }

    private boolean holds(Player player, String base) {
        return base.equals(perk(player.getInventory().getItemInMainHand()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        var killer = event.getEntity().getKiller();
        if (killer != null && holds(killer, "sword")) event.setDroppedExp((int) Math.round(event.getDroppedExp() * 1.25));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent event) {
        var player = event.getPlayer();
        String base = perk(player.getInventory().getItemInMainHand());
        if (base == null || event.getItems().isEmpty() || random.nextDouble() >= .1) return;
        var state = event.getBlockState();
        Material type = state.getType();
        boolean fits = switch (base) {
            case "axe" -> Tag.LOGS.isTagged(type);
            case "shovel" -> LOOSE.contains(type);
            case "hoe" -> state.getBlockData() instanceof Ageable crop && crop.getAge() >= crop.getMaximumAge() && Tag.CROPS.isTagged(type);
            default -> false;
        };
        if (!fits) return;
        Item first = event.getItems().getFirst();
        var extra = first.getItemStack().asOne();
        event.getBlock().getWorld().dropItemNaturally(first.getLocation(), extra);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onProspect(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND || event.getClickedBlock() == null) return;
        var player = event.getPlayer();
        if (!holds(player, "pickaxe") || !Tag.BASE_STONE_OVERWORLD.isTagged(event.getClickedBlock().getType())) return;
        long now = System.currentTimeMillis();
        Long last = prospected.get(player.getUniqueId());
        if (last != null && now - last < 60_000) return;
        prospected.put(player.getUniqueId(), now);
        var tables = drops.tables();
        var ores = tables == null ? List.<String>of() : tables.prospect(region.apply(event.getClickedBlock().getLocation()));
        if (ores.size() < 2) lang.send(player, Msg.DROP_PROSPECT_NONE);
        else lang.send(player, Msg.DROP_PROSPECT, Placeholder.unparsed("first", DropService.title(ores.get(0))),
                Placeholder.unparsed("second", DropService.title(ores.get(1))));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player && event.getEntity() instanceof LivingEntity victim && holds(player, "spear"))
            victim.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0, false, false));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        var bow = event.getBow();
        if (bow == null || !bow.hasItemMeta() || !(event.getProjectile() instanceof AbstractArrow arrow)) return;
        var data = bow.getItemMeta().getPersistentDataContainer();
        String tier = data.get(drops.tier, PersistentDataType.STRING);
        if (tier != null) arrow.setDamage(arrow.getDamage() * BOW_DAMAGE.getOrDefault(tier, 1.0));
        if ("bow".equals(data.get(drops.perk, PersistentDataType.STRING)) && event.getEntity() instanceof Player archer
                && bow.getEnchantmentLevel(Enchantment.INFINITY) == 0 && event.shouldConsumeItem() && random.nextDouble() < .15) {
            // Since 26.4 the server takes the arrow whatever the event says, so a saved one goes back into the pack.
            var spent = event.getConsumable();
            if (spent == null || spent.isEmpty()) return;
            var saved = spent.asQuantity(1);
            arrow.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
            Bukkit.getScheduler().runTask(plugin, () -> {
                for (var rest : archer.getInventory().addItem(saved).values()) archer.getWorld().dropItem(archer.getLocation(), rest);
            });
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onKnockback(EntityKnockbackEvent event) {
        if (!(event.getEntity() instanceof Player player) || !player.isBlocking()) return;
        var inv = player.getInventory();
        if ("shield".equals(perk(inv.getItemInMainHand())) || "shield".equals(perk(inv.getItemInOffHand())))
            event.setKnockback(event.getKnockback().multiply(.8));
    }
}
