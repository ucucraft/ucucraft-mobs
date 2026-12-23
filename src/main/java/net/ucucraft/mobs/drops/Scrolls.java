package net.ucucraft.mobs.drops;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;

/** Profession scrolls and Runesmith templates, read by UCUCraft Skills. */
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

    /**
     * A Runesmith template: the vanilla smithing template when the id names a vanilla trim
     * pattern, otherwise glinting paper tagged ucucraftskills:trim_pattern for the Skills trim table.
     */
    public static ItemStack template(String id) {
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
