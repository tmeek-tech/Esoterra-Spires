package com.esoterra.spires.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

import java.util.Optional;

/**
 * Where the cities' structure starts lie: up to nine of them for each city, sixteen chunks apart, as one start may answer for no more than the
 * eight chunks round it. To the game it is a random spread, so {@code /locate} finds the nearest city by its middle.
 */
public final class CityPlacement extends RandomSpreadStructurePlacement {
    public static final Codec<CityPlacement> CODEC = RecordCodecBuilder.<CityPlacement>mapCodec(i -> placementCodec(i).and(i.group(
                    Codec.intRange(56, 4096).fieldOf("spacing").forGetter(CityPlacement::spacing),
                    Codec.intRange(0, 4096).optionalFieldOf("separation", 0).forGetter(CityPlacement::separation),
                    RandomSpreadType.CODEC.optionalFieldOf("spread_type", RandomSpreadType.LINEAR).forGetter(CityPlacement::spreadType)))
            .apply(i, CityPlacement::new)).codec();

    public CityPlacement(Vec3i locateOffset, FrequencyReductionMethod method, float frequency, int salt, Optional<ExclusionZone> exclusion, int spacing,
                         int separation, RandomSpreadType spread) {
        super(locateOffset, method, frequency, salt, exclusion, spacing, separation, spread);
    }

    int saltValue() { return salt(); }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
        Cities.World w = Cities.world(this, seed);
        Cities.Cell c = w == null ? null : w.cell(x, z);
        // a cell without a city: its corner, where nothing starts
        if (c == null || c.found == null) return new ChunkPos(Math.floorDiv(x, spacing()) * spacing(), Math.floorDiv(z, spacing()) * spacing());
        return c.start(0, 0);
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
        Cities.World w = Cities.world(state.randomState());
        if (w == null) return false;
        Cities.Cell c = w.cell(x, z);
        if (c.found == null) return false;
        int dx = x - (c.found.x() >> 4), dz = z - (c.found.z() >> 4);
        return Math.abs(dx) <= Cities.TILE && Math.abs(dz) <= Cities.TILE && Math.floorMod(dx, Cities.TILE) == 0 && Math.floorMod(dz, Cities.TILE) == 0;
    }

    @Override
    public StructurePlacementType<?> type() { return SpiresStructures.PLACEMENT.get(); }
}
