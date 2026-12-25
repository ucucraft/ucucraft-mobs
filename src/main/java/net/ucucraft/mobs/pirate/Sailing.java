package net.ucucraft.mobs.pirate;

import org.bukkit.util.Vector;

/** Check the next step every tick, but compare longer routes only twice a second. */
final class Sailing {
    record Hull(double x, double z, double beam, double length, double yaw) {
        boolean overlaps(Hull other) {
            return !separated(other) && !other.separated(this);
        }

        private boolean separated(Hull other) {
            double[] d = Platform.turn(other.x - x, other.z - z, -yaw);
            double a = Math.toRadians(other.yaw - yaw), c = Math.abs(Math.cos(a)), s = Math.abs(Math.sin(a));
            return Math.abs(d[0]) > beam + other.beam * c + other.length * s + .25
                    || Math.abs(d[1]) > length + other.length * c + other.beam * s + .25;
        }
    }

    static boolean crosses(Vector from, Vector to, Vessel ally) {
        Vector a = ally.toLocal(from), b = ally.toLocal(to);
        double dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ();
        double t = Math.clamp(-(a.getX() * dx + a.getZ() * dz) / Math.max(.001, dx * dx + dz * dz), 0, 1);
        return Math.hypot(a.getX() + t * dx, a.getZ() + t * dz) < Math.hypot(ally.plan.beam, ally.plan.length) + 1;
    }

    static double score(int clear, double deviation, double rangeError, double bearingError) {
        return clear * 100 - Math.abs(deviation) * .4 - Math.abs(rangeError) * 1.5 - Math.abs(bearingError) * .45;
    }

    private final Raid raid;
    private final Vessel ship;
    private int blocked, next;
    private double course;

    Sailing(Raid raid) {
        this.raid = raid;
        ship = raid.ship;
    }

    boolean free(double x, double z, double yaw) {
        var hull = new Hull(x, z, ship.plan.beam, ship.plan.length, yaw);
        Quarry q = raid.quarry;
        if (q != null) {
            Vector c = q.middle();
            if (hull.overlaps(new Hull(c.getX(), c.getZ(), q.beam, q.length, q.yaw))) return false;
        }
        for (Raid r : raid.fleet.sea) {
            Vessel other = r.ship;
            if (other == ship || other.world != ship.world || r.over()) continue;
            if (hull.overlaps(new Hull(other.x, other.z, other.plan.beam, other.plan.length, other.yaw))) return false;
        }
        return ship.clear(x, z, yaw);
    }

    private double choose(double desired) {
        double best = -Double.MAX_VALUE, found = desired;
        for (int offset : new int[]{0, 25, -25, 55, -55, 90, -90, 145, -145}) {
            double yaw = desired + offset;
            Vector bow = Platform.heading(yaw);
            int clear = 0;
            for (int step = 4; step <= 16; step += 6) {
                if (!free(ship.x + step * bow.getX(), ship.z + step * bow.getZ(), yaw)) break;
                clear++;
            }
            double range = 0, angle = 0;
            if (raid.phase() == Raid.Phase.BROADSIDE && raid.quarry != null) {
                Vector way = raid.quarry.middle().subtract(new Vector(ship.x, ship.y, ship.z)).setY(0).subtract(bow.multiply(8));
                range = way.length() - raid.kind.range;
                angle = Math.abs(Platform.wrap(Math.toDegrees(Math.atan2(-way.getX(), way.getZ())) - yaw)) - 90;
            }
            double score = score(clear, offset, range, angle) - .08 * Math.abs(Platform.wrap(yaw - ship.yaw));
            if (score > best) {
                best = score;
                found = yaw;
            }
        }
        return found;
    }

    void steer(double heading, double pace) {
        Kind kind = raid.kind;
        if (pace == 0) {
            ship.speed = 0;
            ship.still();
            return;
        }
        if (--next <= 0) {
            course = choose(heading);
            next = 9 + raid.station;
        }
        ship.speed += Math.clamp(pace - ship.speed, -.025, kind.acceleration);
        double rate = kind.turn * (.55 + .45 * Math.min(1, ship.speed / .22));
        float yaw = Platform.wrap(ship.yaw + Math.clamp(Platform.wrap(course - ship.yaw), -rate, rate));
        Vector bow = Platform.heading(yaw);
        double nx = ship.x + bow.getX() * ship.speed, nz = ship.z + bow.getZ() * ship.speed;
        if (free(nx, nz, yaw)) {
            blocked = 0;
            ship.sail(nx, ship.y, nz, yaw);
            return;
        }
        ship.speed = 0;
        double bx = ship.x - bow.getX() * .14, bz = ship.z - bow.getZ() * .14;
        if (free(bx, bz, yaw)) ship.sail(bx, ship.y, bz, yaw);
        else if (free(bx, bz, ship.yaw)) ship.sail(bx, ship.y, bz, ship.yaw);
        else ship.still();
        if (++blocked > 400) {
            blocked = 0;
            raid.later(0, raid::lost); // On the next tick: whoever steers still counts on the quarry.
        }
    }
}
