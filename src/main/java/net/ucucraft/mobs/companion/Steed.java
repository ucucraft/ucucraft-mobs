package net.ucucraft.mobs.companion;

import org.bukkit.entity.*;

import java.util.*;

/**
 * The animals that can be ridden. Each one is a vanilla animal in a body of ours, so taming, food, saddles, chests,
 * breeding and steering are the game's own. Art in art/mobs_k.py is drawn around the place where that animal holds a rider.
 */
public enum Steed {
    //               body          scale  health speed jump step  walk  run   from  seat
    VERDANT_ELEPHANT(Donkey.class, 2.809, 60, .15, .45, 1.5, .085, .2, .2, 50, "verdhollow", 2, "entity.ravager.ambient", 1.35f, "entity.ravager.hurt"),
    WOOLLY_MAMMOTH(Donkey.class, 3.034, 70, .145, .45, 1.5, .085, .2, .2, 54, "glacier", 2, "entity.ravager.ambient", .75f, "entity.ravager.hurt"),
    BRISTLEBACK_WARBOAR(Horse.class, .97, 36, .22, .55, 1, .08, .36, .17, 24, "westwood", 3, "entity.hoglin.ambient", .9f, "entity.hoglin.hurt"),
    SANDRUNNER(Horse.class, 1.01, 22, .31, .75, 1, .13, .5, .22, 25, "dunesea", 3, "entity.parrot.imitate.ravager", .8f, "entity.parrot.hurt"),
    CRAGLEAP_RAM(Horse.class, 1.05, 28, .22, 1, 1, .08, .34, .18, 25, "stormcrown", 3, "entity.goat.ambient", .7f, "entity.goat.hurt"),
    GREAT_SALAMANDER(Horse.class, .72, 30, .2, .6, 1, .065, .2, .15, 17, "", 2, "entity.frog.ambient", .5f, "entity.axolotl.hurt"),
    ISLEBACK_TURTLE(Nautilus.class, 2.044, 50, .8, 0, 1, .12, .3, 9, 18.6, "", 1, "entity.turtle.swim", .6f, "entity.turtle.hurt"),
    SAILWING_MANTA(Nautilus.class, 1.033, 30, 1.2, 0, 1, .22, .42, .46, 9.4, "", 1, "entity.dolphin.ambient_water", .6f, "entity.dolphin.hurt");

    final Class<? extends Animals> body;
    public final double hidden, health, speed, jump, step, walkAt, runAt, runFrom, seat;
    final int family;
    final String home, voice, pain;
    final float pitch;

    Steed(Class<? extends Animals> body, double hidden, double health, double speed, double jump, double step, double walkAt, double runAt, double runFrom,
          double seat, String home, int family, String voice, float pitch, String pain) {
        this.body = body;
        this.hidden = hidden;
        this.health = health;
        this.speed = speed;
        this.jump = jump;
        this.step = step;
        this.walkAt = walkAt;
        this.runAt = runAt;
        this.runFrom = runFrom;
        this.seat = seat;
        this.home = home;
        this.family = family;
        this.voice = voice;
        this.pitch = pitch;
        this.pain = pain;
    }

    public String slug() { return name().toLowerCase(Locale.ROOT); }
    /** The land pool it lives in, empty for the cave and sea ones. */
    public String home() { return home; }
    public boolean raft() { return this == ISLEBACK_TURTLE; }
    public boolean swims() { return body == Nautilus.class; }
    /** Sea creatures are drawn at half size. */
    public double drawn() { return swims() ? 2 : 1; }
    boolean giant() { return body == Donkey.class; }

    public static Steed of(String slug) {
        for (Steed steed : values()) if (steed.slug().equals(slug)) return steed;
        return null;
    }
}
