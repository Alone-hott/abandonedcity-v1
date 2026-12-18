package com.abandonedcities.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * One column of a highway (13 blocks wide, deck at a constant height).
 * Valleys and water are crossed by embankments and bridges with pillars,
 * hills are crossed by trenches or tunnels.
 */
final class HighwayGen {
    private HighwayGen() {}

    private static final int Y = WorldPlan.ROAD_Y;

    static void column(WorldGenLevel level, int x, int z, int d, int u, int roadKey, long seed) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int ad = Math.abs(d);
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);

        // clear the space above the deck; a solid block 6 above the deck means a tunnel
        int clearTo = top;
        boolean tunnel = false;
        if (top > Y + 6) {
            p.set(x, Y + 6, z);
            BlockState above = level.getBlockState(p);
            tunnel = !above.isAir() && !above.is(BlockTags.LEAVES) && !above.is(BlockTags.LOGS);
            if (tunnel) clearTo = Y + 6;
        }
        for (int y = Y + 1; y < clearTo; y++) Util.set(level, p, x, y, z, Util.AIR);

        // support below the deck
        int gap = Y - floor;
        if (gap > 0 && gap <= 4) {
            for (int y = floor; y < Y; y++) Util.set(level, p, x, y, z, Blocks.DIRT.defaultBlockState());
        } else if (gap > 4) {
            Util.set(level, p, x, Y - 1, z, Blocks.STONE_BRICKS.defaultBlockState());
            if ((ad == 4 || d == 0) && Math.floorMod(u, 10) == 0) {
                for (int y = floor; y < Y - 1; y++) Util.set(level, p, x, y, z, Blocks.STONE_BRICKS.defaultBlockState());
            }
        }

        // deck
        double r = Rng.d(seed, x, z, 41);
        double decay = ad >= 5 ? 0.22 : 0.07;
        BlockState s;
        if (d == 0) s = Blocks.YELLOW_CONCRETE.defaultBlockState();
        else if (ad == 3 && Math.floorMod(u, 6) < 3) s = Blocks.WHITE_CONCRETE.defaultBlockState();
        else if (ad == 6) s = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        else s = Blocks.GRAY_CONCRETE.defaultBlockState();
        if (r < decay) s = Util.asphalt(r, decay);
        Util.set(level, p, x, Y, z, s);
        if (s.is(Blocks.GRASS_BLOCK)) {
            BlockState pl = Util.plant(Rng.d(seed, x, z, 45));
            if (pl != null) Util.set(level, p, x, Y + 1, z, pl);
        }

        // guard rail
        if (ad == 6 && Rng.d(seed, x, z, 42) < 0.75) {
            Util.set(level, p, x, Y + 1, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
        }

        // wrecked cars in the lanes
        int lane = -1, vv = 0;
        if (d >= 1 && d <= 2) { lane = 0; vv = d - 1; }
        else if (d >= 4 && d <= 5) { lane = 1; vv = d - 4; }
        else if (d <= -1 && d >= -2) { lane = 2; vv = d + 2; }
        else if (d <= -4 && d >= -5) { lane = 3; vv = d + 5; }
        if (lane >= 0) {
            int seg = Math.floorDiv(u, 16);
            int off = Math.floorMod(u, 16);
            if (off >= 10 && off <= 13 && Rng.d(seed, roadKey, seg * 4L + lane, 43) < 0.09) {
                long key = Rng.h(seed, roadKey, seg * 4L + lane, 44);
                for (int dy = 1; dy <= 2; dy++) {
                    BlockState cs = Util.car(key, off - 10, vv, dy);
                    if (cs != null) Util.set(level, p, x, Y + dy, z, cs);
                }
            }
        }

        // a few working lamps inside tunnels
        if (tunnel && ad == 3 && Math.floorMod(u, 8) == 0 && Rng.d(seed, x, z, 46) < 0.5) {
            Util.set(level, p, x, Y + 5, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
    }
}
