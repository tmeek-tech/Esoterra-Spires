package com.esoterra.spires.world;

import com.esoterra.spires.city.Deep;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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

/** A city below, as the game knows it: where it lies and what it was planned from. {@link DeepCities} keeps the plan and says when it is built. */
public final class DeepPiece extends StructurePiece implements PieceBeardifierModifier {
    final DeepCities.Place place;

    DeepPiece(DeepCities.Place place, BoundingBox box) {
        super(SpiresStructures.DEEP_PIECE.get(), 0, box);
        this.place = place;
    }

    public DeepPiece(CompoundTag tag) {
        super(SpiresStructures.DEEP_PIECE.get(), tag);
        this.place = new DeepCities.Place(DeepCities.Kind.values()[Math.floorMod(tag.getInt("Kind"), DeepCities.Kind.values().length)], tag.getLong("Seed"), tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"), tag.getInt("Turn"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putInt("Kind", place.kind().ordinal());
        tag.putLong("Seed", place.seed());
        tag.putInt("X", place.x());
        tag.putInt("Y", place.y());
        tag.putInt("Z", place.z());
        tag.putInt("Turn", place.turn());
    }

    /** Builds nothing in its turn among the other structures: what still comes after them would grow through it. It is built when a chunk is all done. */
    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        if (DeepCities.BUILDING.get()) {
            Deep c = DeepCities.plan(place, generator);
            if (c != null) DeepBuilder.lay(level, level.getChunk(chunk.x, chunk.z), c, DeepCities.palette(place));
        }
    }

    // the caves are left as they are made; the city's own drawing says what is rock in it

    @Override
    public BoundingBox getBeardifierBox() { return getBoundingBox(); }

    @Override
    public TerrainAdjustment getTerrainAdjustment() { return TerrainAdjustment.NONE; }

    @Override
    public int getGroundLevelDelta() { return 0; }
}
