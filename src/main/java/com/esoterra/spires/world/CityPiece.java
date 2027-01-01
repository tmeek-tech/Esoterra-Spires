package com.esoterra.spires.world;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraftforge.common.world.PieceBeardifierModifier;

/**
 * A square of a city, as the game knows it: what tells it that a place lies in one. It keeps nothing but its place. In a world that is being made it
 * builds nothing either; that is {@link CityFeature}'s work.
 */
public final class CityPiece extends StructurePiece implements PieceBeardifierModifier {
    public CityPiece(BoundingBox box) { super(SpiresStructures.PIECE.get(), 0, box); }

    public CityPiece(CompoundTag tag) { super(SpiresStructures.PIECE.get(), tag); }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {}

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunkBox, ChunkPos chunk, BlockPos pivot) {
        if (level instanceof WorldGenRegion || level instanceof ServerLevel) return;
        // a stand-in world that somebody wants to see the structure in: Distant Horizons (since 3.5.0), for the first rough look of far land
        Cities.World w = Cities.world(level.getLevel());
        Cities.Cell c = w == null ? null : w.cell(chunk.x, chunk.z);
        if (c != null && c.found != null) Builder.outline(level, c, getBoundingBox());
    }

    // the land follows the city's own ground (CityBeardifier), never the flat floor of a piece's box, whatever a data pack says of the structure

    @Override
    public BoundingBox getBeardifierBox() { return getBoundingBox(); }

    @Override
    public TerrainAdjustment getTerrainAdjustment() { return TerrainAdjustment.NONE; }

    @Override
    public int getGroundLevelDelta() { return 0; }
}
