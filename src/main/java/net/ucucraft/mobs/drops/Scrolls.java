package net.ucucraft.mobs.drops;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;

/** Profession scrolls, read by UCUCraft Skills, armour trims and the enchanted books no table offers. */
public final class Scrolls {
    private Scrolls() {}

    public static ItemStack scroll(String profession) {
        var item = new ItemStack(Material.PAPER);
        item.editMeta(meta -> {
            meta.displayName(Component.text(Character.toUpperCase(profession.charAt(0)) + profession.substring(1) + " Scroll"));
            meta.setEnchantmentGlintOverride(true);
            meta.setItemModel(new NamespacedKey("ucucraft", "class_scroll_" + profession));
            meta.getPersistentDataContainer().set(new NamespacedKey("ucucraftskills", "scroll_class"),
                    PersistentDataType.STRING, profession);
        });
        return item;
    }

    /** An enchanted book of this vanilla enchantment at a random level. */
    public static ItemStack book(String enchantment) {
        var enchant = org.bukkit.Registry.ENCHANTMENT.get(NamespacedKey.minecraft(enchantment));
        if (enchant == null) return null;
        var item = new ItemStack(Material.ENCHANTED_BOOK);
        int level = 1 + java.util.concurrent.ThreadLocalRandom.current().nextInt(enchant.getMaxLevel());
        item.editMeta(org.bukkit.inventory.meta.EnchantmentStorageMeta.class, meta -> meta.addStoredEnchant(enchant, level, true));
        return item;
    }

    /**
     * An armour trim by its vanilla pattern, "book:<enchantment>" for an enchanted book, or, for the paper
     * patterns older configs still list, tagged paper that Skills turns into its book.
     */
    public static ItemStack template(String id) {
        if (id.startsWith("book:")) return book(id.substring(5));
        Material vanilla = Material.matchMaterial(id.toUpperCase(Locale.ROOT) + "_ARMOR_TRIM_SMITHING_TEMPLATE");
        if (vanilla != null) return new ItemStack(vanilla);
        var item = new ItemStack(Material.PAPER);
        item.editMeta(meta -> {
            meta.displayName(Component.text(Character.toUpperCase(id.charAt(0)) + id.substring(1) + " Template"));
            meta.setEnchantmentGlintOverride(true);
            meta.getPersistentDataContainer().set(new NamespacedKey("ucucraftskills", "trim_pattern"),
                    PersistentDataType.STRING, id);
        });
        return item;
    }
}
