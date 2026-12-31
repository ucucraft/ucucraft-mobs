package net.ucucraft.mobs.drops;

/**
 * One rolled drop, before it becomes an item. {@code id} is a vanilla material name (upper case) or an
 * Items id (lower case) for ITEM and RELIC, a profession for SCROLL, a trim pattern or "book:<enchantment>" for TEMPLATE, the artifact id
 * for ARTIFACT and the armour piece for GEAR. {@code tier} is stone, copper, iron or diamond.
 */
public record Loot(Kind kind, String id, int amount, String tier, String base, String piece, boolean storied, double durability) {
    public enum Kind { ITEM, SCROLL, TEMPLATE, ARTIFACT, GEAR, RELIC, OLD_RELIC }

    public static Loot item(String id, int amount) { return new Loot(Kind.ITEM, id, amount, null, null, null, false, 1); }
    public static Loot of(Kind kind, String id, int amount) { return new Loot(kind, id, amount, null, null, null, false, 1); }
}
