package com.esoterra.spires.world;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Builds the part of a city that lies in a chunk. It is one of every biome's features rather than the work of {@link CityStructure}'s pieces, for the
 * sake of the skyline: Distant Horizons makes its far land a few chunks at a time, by the world's own generator but without looking for structures
 * that start beyond them, and this way its chunks come out with the city in them like the world's.
 */
public final class CityFeature extends Feature<NoneFeatureConfiguration> {
    public CityFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        ChunkPos chunk = new ChunkPos(ctx.origin());
        Cities.Cell c = Cities.at(ctx.level().getLevel(), ctx.chunkGenerator(), chunk);
        if (c == null) return false;
        Builder.build(ctx.level(), ctx.chunkGenerator(), c, chunk);
        return true;
    }
}
