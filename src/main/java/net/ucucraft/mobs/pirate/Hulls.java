package net.ucucraft.mobs.pirate;

import anon.def9a2a4.blockships.ShipRegistry;
import anon.def9a2a4.blockships.ship.ShipDamageSettings;
import org.bukkit.Bukkit;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Lets sea creatures know which ship a player is aboard and how much room it takes. Answers null without BlockShips. */
public final class Hulls {
    /** One ship this tick. Sideways and lengthways are measured from the middle of the hull. */
    public static final class Hull {
        private final Quarry ship;
        private Hull(Quarry ship) { this.ship = ship; }

        /** A point on an oval lane that stays the given distance outside the hull. */
        public Vector lane(double angle, double off) {
            return ship.toWorld(ship.midX + Math.cos(angle) * (ship.beam + off), 0, ship.midZ + Math.sin(angle) * (ship.length + off));
        }
        public double length() { return ship.length; }
        public double keel() { return ship.y - 2; }

        public UUID id() { return ship.id(); }
        public Vector middle() { return ship.middle(); }
        public double health() { return ship.health(); }
        public double maximum() { return ship.maxHealth(); }

        /** A cached sighting is good enough for steering, never for a hit or a tow. */
        public boolean sailing(Player sailor) {
            var vessel = ShipRegistry.byId(id());
            if (vessel == null || !ship.afloat() || vessel.isAirship || vessel.physics.isGrounded()
                    || vessel.physics.isLandActive() || vessel.physics.isFlying() || Math.abs(ship.y - ship.world.getSeaLevel()) > 2.5
                    || Math.abs(vessel.physics.currentSpeed) < .01) return false;
            if (sailor.getVehicle() != null) return id().equals(Quarry.mechanism(sailor.getVehicle()));
            var feet = sailor.getLocation();
            double deck = ship.top(feet.getX(), feet.getZ(), feet.getY() + .1);
            return feet.getY() - deck <= .6;
        }

        public void drag(double keep) { ship.drag(keep); }

        /** Hit a real collider so BlockShips handles protection and its own damage events. */
        public boolean strike(LivingEntity attacker, double damage) {
            var vessel = ShipRegistry.byId(id());
            if (vessel == null || !ship.afloat() || !(damage > 0) || !(ShipDamageSettings.multiplier > 0)) return false;
            var mechanism = vessel.mechanism;
            for (int i = 0; i < mechanism.blockCount(); i++) {
                if (!mechanism.hasCollision(i)) continue;
                var hull = mechanism.colliderEntity(i);
                if (hull == null || !hull.isValid() || !id().equals(Quarry.mechanism(hull))) continue;
                var source = DamageSource.builder(DamageType.MOB_ATTACK).withDirectEntity(attacker)
                        .withCausingEntity(attacker).withDamageLocation(attacker.getLocation()).build();
                double before = health();
                Quarry.strike(hull, damage / Math.max(1, ShipDamageSettings.multiplier), source);
                return health() < before;
            }
            return false;
        }

        /** Horizontal way out for a body this wide, or null when it is already clear of the hull. */
        public Vector clear(Vector at, double room) {
            Vector local = ship.toLocal(at);
            double x = local.getX() - ship.midX, z = local.getZ() - ship.midZ;
            double side = ship.beam + room - Math.abs(x), end = ship.length + room - Math.abs(z);
            if (side <= 0 || end <= 0) return null;
            double[] out = side < end ? Platform.turn(x < 0 ? -1 : 1, 0, ship.yaw) : Platform.turn(0, z < 0 ? -1 : 1, ship.yaw);
            return new Vector(out[0], 0, out[1]);
        }

        /** A point along the nearer rail. -1 is the stern and 1 the bow. */
        public Vector rail(Vector from, double along, double room) {
            double side = Math.signum(ship.toLocal(from).getX() - ship.midX + 1e-6);
            return ship.toWorld(ship.midX + side * (ship.beam + room), 0, ship.midZ + along * ship.length);
        }

        /** The water beside the rail closest to someone on deck. */
        public Vector beside(Vector from, Vector sailor, double room) {
            double side = Math.signum(ship.toLocal(from).getX() - ship.midX + 1e-6);
            Vector spot = ship.toWorld(ship.midX + side * (ship.beam + room), 0, ship.toLocal(sailor).getZ());
            return spot.setY(sailor.getY());
        }
    }

    private record Seen(int tick, Quarry ship) {}
    private static final Map<UUID, Seen> KNOWN = new HashMap<>();
    private static int moved;

    private Hulls() {}

    public static Hull of(Player player) {
        if (!Pirates.possible()) return null;
        int now = Bukkit.getCurrentTick();
        if (moved != now) {
            moved = now;
            KNOWN.values().removeIf(seen -> now - seen.tick > 20);
            KNOWN.values().forEach(seen -> { if (seen.ship != null && seen.ship.afloat()) seen.ship.update(); });
        }
        Seen seen = KNOWN.computeIfAbsent(player.getUniqueId(), id -> new Seen(now, Quarry.under(player)));
        return seen.ship == null || !seen.ship.afloat() || seen.ship.world != player.getWorld() ? null : new Hull(seen.ship);
    }
}
