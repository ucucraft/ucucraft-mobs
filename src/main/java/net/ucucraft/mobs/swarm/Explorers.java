package net.ucucraft.mobs.swarm;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Who is exploring. The world is cut into cubes of {@link #CELL} blocks. A cube a player has not been in
 * for an hour counts as new ground, and the more new ground in the last three minutes, the higher the
 * score. Somebody who works around a base walks the same cubes over and over and scores nothing.
 */
final class Explorers {

    static final int CELL = 32;
    private static final long FORGET = 60 * 60_000L, WINDOW = 3 * 60_000L;
    private static final int MEMORY = 2048;

    private record Cell(String world, int x, int y, int z) {}

    private static final class Trail {
        /** When each cube was last visited, longest ago first. */
        final LinkedHashMap<Cell, Long> seen = new LinkedHashMap<>(64, .75f, true);
        final ArrayDeque<Long> fresh = new ArrayDeque<>();
    }

    private final Map<UUID, Trail> trails = new HashMap<>();

    /** Note where a player is now. */
    void visit(UUID player, String world, int x, int y, int z, long now) {
        Trail trail = trails.computeIfAbsent(player, k -> new Trail());
        Long before = trail.seen.put(new Cell(world, Math.floorDiv(x, CELL), Math.floorDiv(y, CELL), Math.floorDiv(z, CELL)), now);
        if (before == null || now - before > FORGET) trail.fresh.addLast(now);
        if (trail.seen.size() > MEMORY) trail.seen.pollFirstEntry();
        while (!trail.fresh.isEmpty() && now - trail.fresh.peekFirst() > WINDOW) trail.fresh.removeFirst();
    }

    /** From 0 for a player on known ground to 1 for one who entered {@code full} new cubes in three minutes. */
    double score(UUID player, int full, long now) {
        Trail trail = trails.get(player);
        if (trail == null) return 0;
        long count = trail.fresh.stream().filter(at -> now - at <= WINDOW).count();
        return Math.min(1, count / (double) Math.max(1, full));
    }

    /** Forget players who left. */
    void keep(Collection<UUID> online) {
        trails.keySet().retainAll(online);
    }
}
