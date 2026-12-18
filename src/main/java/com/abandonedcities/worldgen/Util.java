package com.abandonedcities.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class Util {
    private Util() {}

    static final BlockState AIR = Blocks.AIR.defaultBlockState();

    static void set(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, BlockState s) {
        p.set(x, y, z);
        level.setBlock(p, s, 2);
    }

    /** Places a block; chests get a loot table. */
    static void put(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int y, int z, BlockState s, ResourceLocation loot) {
        p.set(x, y, z);
        level.setBlock(p, s, 2);
        if (loot != null && s.is(Blocks.CHEST)) {
            RandomizableContainerBlockEntity.setLootTable(level, level.getRandom(), p, loot);
        }
    }

    static ResourceLocation loot(String path) {
        return new ResourceLocation("minecraft", path);
    }

    /** Asphalt that is sometimes cracked, overgrown or washed out. */
    static BlockState asphalt(double r, double decay) {
        if (r >= decay) return Blocks.GRAY_CONCRETE.defaultBlockState();
        double q = r / decay;
        if (q < 0.4) return Blocks.GRASS_BLOCK.defaultBlockState();
        if (q < 0.65) return Blocks.COARSE_DIRT.defaultBlockState();
        if (q < 0.85) return Blocks.COBBLESTONE.defaultBlockState();
        return Blocks.GRAVEL.defaultBlockState();
    }

    /** Weeds on top of grass; may return null (nothing). */
    static BlockState plant(double r) {
        if (r < 0.30) return Blocks.GRASS.defaultBlockState();
        if (r < 0.38) return Blocks.FERN.defaultBlockState();
        if (r < 0.40) return Blocks.DANDELION.defaultBlockState();
        if (r < 0.42) return Blocks.POPPY.defaultBlockState();
        return null;
    }

    private static final Block[] CAR_COLORS = {
            Blocks.RED_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.BROWN_TERRACOTTA,
            Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.BLUE_TERRACOTTA, Blocks.WHITE_TERRACOTTA
    };

    /**
     * A rusty wreck: 4 blocks long (uu 0..3), 2 wide (vv 0..1), 2 high.
     * Returns null where the car has no block.
     */
    static BlockState car(long key, int uu, int vv, int dy) {
        BlockState body = CAR_COLORS[(int) (Rng.d(key, 1, 2, 3) * CAR_COLORS.length)].defaultBlockState();
        if (dy == 1) return body;
        if (dy == 2) {
            if (uu == 1) return Blocks.GRAY_STAINED_GLASS.defaultBlockState();
            if (uu == 2) return body;
        }
        return null;
    }
}
