package net.ucucraft.mobs.drops;

import java.util.Locale;

/** How tough a mob is, which sets its drop odds (docs/DROPS.md, role tiers). */
public enum Tier {
    COMMON, SKILLED, CHAMPION, ELITE;

    public String key() { return name().toLowerCase(Locale.ROOT); }

    public boolean tough() { return this == CHAMPION || this == ELITE; }

    public static Tier of(String key) {
        return key == null ? null : valueOf(key.trim().toUpperCase(Locale.ROOT));
    }
}
