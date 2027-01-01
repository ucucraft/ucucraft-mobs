package net.ucucraft.mobs.variant;

import java.util.Set;

import org.bukkit.HeightMap;
import org.bukkit.World;
import org.bukkit.block.Block;

/** Tells the ground from roofs, walls, towers and bridges, so bands and invasions don't appear on people's houses. */
final class Terrain {
    /** Solid blocks the ground needs below its surface. A roof or a bridge is thinner. */
    private static final int THICK = 4;
    /** Layers of paving or floor that may lie on the ground. */
    private static final int PAVING = 2;
    /** A spot this much higher than what is around it is a wall, a tower, a pillar or the edge of a cliff. */
    private static final int DROP = 3;
    private static final int[][] CLOSE = {{3, 0}, {2, 2}, {0, 3}, {-2, 2}, {-3, 0}, {-2, -2}, {0, -3}, {2, -2}};
    private static final int[][] AROUND = {{5, 0}, {4, 4}, {0, 5}, {-4, 4}, {-5, 0}, {-4, -4}, {0, -5}, {4, -4}};

    private static final Set<String> EARTH = Set.of("GRASS_BLOCK", "DIRT", "COARSE_DIRT", "ROOTED_DIRT", "PODZOL", "MYCELIUM", "DIRT_PATH",
            "FARMLAND", "MUD", "MUDDY_MANGROVE_ROOTS", "CLAY", "GRAVEL", "SUSPICIOUS_GRAVEL", "SAND", "RED_SAND", "SUSPICIOUS_SAND",
            "SANDSTONE", "RED_SANDSTONE", "SMOOTH_SANDSTONE", "STONE", "GRANITE", "DIORITE", "ANDESITE", "DEEPSLATE", "COBBLESTONE",
            "MOSSY_COBBLESTONE", "COBBLED_DEEPSLATE", "TUFF", "CALCITE", "DRIPSTONE_BLOCK", "BASALT", "SMOOTH_BASALT", "BLACKSTONE",
            "GILDED_BLACKSTONE", "SNOW_BLOCK", "ICE", "PACKED_ICE", "BLUE_ICE", "MOSS_BLOCK", "PALE_MOSS_BLOCK", "PRISMARINE",
            "AMETHYST_BLOCK", "MAGMA_BLOCK", "OBSIDIAN", "NETHERRACK", "SOUL_SAND", "SOUL_SOIL", "END_STONE", "BEDROCK");

    private Terrain() {}

    static boolean earth(String material) {
        return EARTH.contains(material) || material.endsWith("_ORE") || material.endsWith("CONCRETE_POWDER")
                || material.endsWith("TERRACOTTA") && !material.contains("GLAZED");
    }

    /** Whether the top block of a column is the ground itself or paving on it. */
    static boolean ground(Block top) {
        String surface = top.getType().name();
        // Lanterns, chests and fences are no floor.
        if (!earth(surface) && !top.getType().isOccluding() && !surface.endsWith("_SLAB") && !surface.endsWith("_STAIRS")) return false;
        int paving = 0;
        while (!earth(top.getRelative(0, -paving, 0).getType().name())) if (++paving > PAVING) return false;
        if (hollow(top, paving + THICK)) return false;
        World world = top.getWorld();
        // A roof's edge rests on a solid wall. The hollow shows one or two blocks further in.
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = top.getX() + dx, z = top.getZ() + dz;
                if ((dx != 0 || dz != 0) && world.isChunkLoaded(x >> 4, z >> 4)
                        && hollow(world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES), THICK)) return false;
            }
        }
        return lower(top, CLOSE) < 2 && lower(top, AROUND) <= AROUND.length / 2;
    }

    private static int lower(Block top, int[][] ring) {
        World world = top.getWorld();
        int lower = 0;
        for (int[] d : ring) {
            int x = top.getX() + d[0], z = top.getZ() + d[1];
            if (world.isChunkLoaded(x >> 4, z >> 4)
                    && world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES) <= top.getY() - DROP) lower++;
        }
        return lower;
    }

    private static boolean hollow(Block top, int depth) {
        if (!top.getType().isSolid()) return false;
        for (int i = 1; i < depth; i++) if (top.getRelative(0, -i, 0).isPassable()) return true;
        return false;
    }
}
