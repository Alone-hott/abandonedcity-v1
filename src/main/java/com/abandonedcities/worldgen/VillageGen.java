package com.abandonedcities.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Small ruined village: flat platform, unpaved cross paths, a few wooden houses, dirt road to the highway. */
final class VillageGen {
    private VillageGen() {}

    private static final int Y = WorldPlan.ROAD_Y;
    private static final int R = WorldPlan.VILLAGE_R;
    private static final ResourceLocation HOUSE_LOOT = Util.loot("chests/village/village_plains_house");

    /** Returns true if this column belongs to the village (platform or access road). */
    static boolean column(WorldGenLevel level, WorldPlan.Village v, int x, int z) {
        int dx = x - v.cx(), dz = z - v.cz();
        if (Math.abs(dx) <= R && Math.abs(dz) <= R) {
            platform(level, v, x, z, dx, dz);
            return true;
        }
        if (v.path().covers(x, z, 1)) {
            path(level, v, x, z);
            return true;
        }
        return false;
    }

    private static BlockState pathBlock(double r) {
        if (r < 0.5) return Blocks.DIRT_PATH.defaultBlockState();
        if (r < 0.8) return Blocks.COARSE_DIRT.defaultBlockState();
        return Blocks.GRAVEL.defaultBlockState();
    }

    private static void platform(WorldGenLevel level, WorldPlan.Village v, int x, int z, int dx, int dz) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        long vs = v.seed();
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        for (int y = floor; y < Y; y++) Util.set(level, p, x, y, z, Blocks.DIRT.defaultBlockState());
        for (int y = Y + 1; y < top; y++) Util.set(level, p, x, y, z, Util.AIR);

        double r = Rng.d(vs, x, z, 51);
        boolean pathCell = Math.abs(dx) <= 1 || Math.abs(dz) <= 1;

        int sxs = dx < 0 ? -1 : 1, szs = dz < 0 ? -1 : 1;
        int slot = (sxs > 0 ? 1 : 0) + (szs > 0 ? 2 : 0);
        int fx = dx - sxs * 12, fz = dz - szs * 12;
        boolean inHouse = !pathCell && Math.abs(fx) <= 3 && Math.abs(fz) <= 3 && Rng.d(vs, slot, 7, 52) < 0.8;

        if (inHouse) {
            Util.set(level, p, x, Y, z, Blocks.COBBLESTONE.defaultBlockState());
            int doorSide = -szs; // door faces the east-west village street
            for (int dy = 1; dy <= 7; dy++) {
                BlockState s = house(vs, fx, fz, dy, x, z, doorSide);
                if (s != null) Util.put(level, p, x, Y + dy, z, s, HOUSE_LOOT);
            }
            return;
        }

        BlockState surf = pathCell ? pathBlock(r)
                : (r < 0.05 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
        Util.set(level, p, x, Y, z, surf);
        if (surf.is(Blocks.GRASS_BLOCK)) {
            BlockState pl = Util.plant(Rng.d(vs, x, z, 53));
            if (pl != null) Util.set(level, p, x, Y + 1, z, pl);
        }
    }

    private static BlockState house(long vs, int fx, int fz, int dy, int x, int z, int doorSide) {
        int ax = Math.abs(fx), az = Math.abs(fz);
        double r = Rng.d(vs, x, dy * 977L + 13, z);
        if (dy >= 1 && dy <= 3) {
            boolean wallX = ax == 3, wallZ = az == 3;
            if (!wallX && !wallZ) {
                if (dy == 1 && fx == -2 && fz == -2 && r < 0.5) return Blocks.CHEST.defaultBlockState();
                return null;
            }
            boolean corner = wallX && wallZ;
            if (wallZ && fz == 3 * doorSide && fx == 0 && dy <= 2) return null; // doorway
            if (!corner && dy == 2 && ((wallZ && ax == 1) || (wallX && az == 1))) {
                return r < 0.6 ? null : Blocks.GLASS.defaultBlockState();
            }
            if (r < 0.12) return null;
            if (corner) return Blocks.OAK_LOG.defaultBlockState();
            if (r < 0.30) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            return Blocks.OAK_PLANKS.defaultBlockState();
        }
        if (dy >= 4 && dy <= 6) {
            int k = dy - 4;
            if (az == 3 - k) {
                if (r < 0.15) return null;
                return Blocks.OAK_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, fz < 0 ? Direction.SOUTH : Direction.NORTH);
            }
            if (ax == 3 && az <= 6 - dy) return r < 0.15 ? null : Blocks.OAK_PLANKS.defaultBlockState();
            return null;
        }
        if (dy == 7 && fz == 0) return r < 0.2 ? null : Blocks.OAK_SLAB.defaultBlockState();
        return null;
    }

    /** Unpaved road to the highway: follows the terrain, strips trees, no asphalt. */
    private static void path(WorldGenLevel level, WorldPlan.Village v, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
        while (y > 40) {
            p.set(x, y, z);
            BlockState s = level.getBlockState(p);
            if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)) {
                level.setBlock(p, Util.AIR, 2);
                y--;
            } else {
                break;
            }
        }
        p.set(x, y, z);
        BlockState ground = level.getBlockState(p);
        if (!ground.getFluidState().isEmpty()) return; // leave water alone
        if (ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND)) {
            Util.set(level, p, x, y, z, pathBlock(Rng.d(v.seed(), x, z, 54)));
            p.set(x, y + 1, z);
            BlockState up = level.getBlockState(p);
if (up.is(Blocks.GRASS) || up.is(Blocks.FERN) || up.is(Blocks.TALL_GRASS) || up.is(BlockTags.FLOWERS)) level.setBlock(p, Util.AIR, 2);
        }
    }
}
