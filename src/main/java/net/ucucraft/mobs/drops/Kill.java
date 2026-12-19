package net.ucucraft.mobs.drops;

import java.util.List;

/**
 * Everything the roll needs to know about one kill.
 *
 * @param place      the place table key (a habitat, "cave:...", "event:...") or null for none
 * @param placeScale cave depth scaling of the place chances
 * @param extraPlaces tables that get one extra roll (the Geodehaven table under its regions)
 * @param region     the map region where the mob died, or null on open sea and off the map
 * @param difficulty the difficulty factor, 1 + score/100
 * @param era        the killer's country era index, 0 without a country
 * @param fatigue    1 while the area is fresh, falling to 0 as the killer farms it
 * @param bonus      false when players dealt too little of the damage: only the species and place layers pay
 */
public record Kill(String slug, String pool, Tier tier, String trait, boolean sea, String place, double placeScale,
                   List<String> extraPlaces, String region, double difficulty, int era, double fatigue, boolean bonus,
                   Caps caps) {

    /** What the killer may still receive today. */
    public record Caps(int gear, int artifacts, int oldRelics) {
        public static final Caps NONE = new Caps(0, 0, 0);
    }
}
