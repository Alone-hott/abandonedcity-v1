package com.abandonedcities.worldgen;

import com.abandonedcities.AbandonedCities;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Runs once per chunk (last decoration step) and builds the part of the abandoned world that lies
 * in that chunk: city > highway > village. Only the chunk's own columns are touched.
 * Does nothing outside the "Abandoned City" world type (recognised by its dimension type).
 */
public class AbandonedWorldFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceLocation DIM_TYPE = new ResourceLocation(AbandonedCities.MODID, "abandoned_overworld");

    public AbandonedWorldFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        var serverLevel = level.getLevel();
        ResourceLocation dim = serverLevel.registryAccess().registryOrThrow(Registries.DIMENSION_TYPE)
                .getKey(serverLevel.dimensionType());
        if (!DIM_TYPE.equals(dim)) return false;

        BlockPos origin = ctx.origin();
        long seed = level.getSeed();
        int minX = origin.getX(), minZ = origin.getZ();
        WorldPlan.ChunkPlan plan = WorldPlan.ChunkPlan.of(seed, minX >> 4, minZ >> 4);

        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = minX + dx, z = minZ + dz;
                if (plan.city().contains(x, z, 0)) {
                    CityGen.column(level, plan.city(), x, z);
                } else if (!highway(level, plan, x, z, seed)) {
                    for (WorldPlan.Edge e : plan.edges()) {
                        if (e.village() != null && VillageGen.column(level, e.village(), x, z)) break;
                    }
                }
            }
        }
        return true;
    }

    private static boolean highway(WorldGenLevel level, WorldPlan.ChunkPlan plan, int x, int z, long seed) {
        for (WorldPlan.Edge e : plan.edges()) {
            for (WorldPlan.Seg s : e.segs()) {
                if (s.covers(x, z, WorldPlan.HALF_W)) {
                    int roadKey = s.fixed() * 2 + (s.horiz() ? 1 : 0);
                    HighwayGen.column(level, x, z, s.offset(x, z), s.along(x, z), roadKey, seed);
                    return true;
                }
            }
        }
        return false;
    }
}
