package net.ucucraft.mobs.variant;

import java.util.Locale;

/**
 * Bodies that are not a vanilla mob in disguise. The hidden mob only lends its targeting and hitbox,
 * so size, movement, voice and leavings are set here. Health, speed and damage are in tools/build_pack.py.
 */
enum Kin {
    ELEMENTAL(1, Way.WALK, 0, "entity.breeze.idle_ground", "entity.breeze.hurt", "entity.breeze.death", 1, null),
    SALAMANDER(2.4, Way.WALK, 0, "entity.axolotl.idle_air", "entity.axolotl.hurt", "entity.axolotl.death", 1, "SLIME_BALL"),
    NEWT(.86, Way.WALK, 0, "entity.frog.ambient", "entity.axolotl.hurt", "entity.frog.death", .7f, "SLIME_BALL"),
    TORTOISE(2.7, Way.WALK, 0, "entity.turtle.ambient_land", "entity.turtle.hurt", "entity.turtle.death", .6f, "TURTLE_SCUTE"),
    GOLEM(1.2, Way.WALK, 0, "block.deepslate.step", "entity.iron_golem.hurt", "entity.iron_golem.death", .7f, "RAW_IRON"),
    SPORELING(2.4, Way.WALK, 0, "block.fungus.step", "block.fungus.hit", "block.fungus.break", 1.3f, "RED_MUSHROOM"),
    MIMIC(2.4, Way.WALK, 0, "block.chest.close", "entity.item_frame.break", "block.chest.locked", .8f, "GOLD_INGOT"),
    SNAPPER(1, Way.ROOTED, 0, "block.big_dripleaf.tilt_down", "entity.fox.hurt", "block.cave_vines.break", .6f, "STICK"),
    ANTLION(2.6, Way.WALK, 0, "entity.silverfish.ambient", "entity.spider.hurt", "entity.spider.death", .6f, "STRING"),
    BORER(1, Way.WALK, 0, "entity.sniffer.searching", "entity.ravager.hurt", "entity.ravager.death", .7f, "BONE"),
    WASP(3.2, Way.FLY, 0, "entity.bee.loop_aggressive", "entity.bee.hurt", "entity.bee.death", .8f, "HONEYCOMB"),
    IMP(.8, Way.FLY, 6, "entity.vex.ambient", "entity.vex.hurt", "entity.vex.death", .7f, "BLAZE_POWDER"),
    HARPY(1, Way.FLY, 6, "entity.parrot.imitate.phantom", "entity.phantom.hurt", "entity.phantom.death", 1.2f, "FEATHER");

    enum Way { WALK, /** Hovers on wings of its own. */ FLY, /** Never leaves its spot. */ ROOTED }

    /** Scale of the hidden mob, and how far a flier stays from its target. Zero means it closes in to bite. */
    final double hitbox, keep;
    final Way way;
    /** Vanilla sound keys and a Bukkit material name, kept as text so the table loads without a server. */
    final String idle, hurt, death, loot;
    final float pitch;

    Kin(double hitbox, Way way, double keep, String idle, String hurt, String death, float pitch, String loot) {
        this.hitbox = hitbox;
        this.way = way;
        this.keep = keep;
        this.idle = idle;
        this.hurt = hurt;
        this.death = death;
        this.pitch = pitch;
        this.loot = loot;
    }

    static Kin of(String role) {
        return switch (role) {
            case "-", "plain", "fauna", "sea", "mount" -> null;
            default -> valueOf(role.toUpperCase(Locale.ROOT));
        };
    }
}
