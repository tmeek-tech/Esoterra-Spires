package com.esoterra.spires.world;

import com.esoterra.spires.city.Gardens;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** A city in Esoterra: Depths' Deep Gardens: one start with one piece, which is planned when the first chunk of it is built. */
public final class GardensStructure extends Structure {
    public static final Codec<GardensStructure> CODEC = simpleCodec(GardensStructure::new);

    public GardensStructure(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        DeepCities.Place p = DeepCities.gardens(ctx.seed(), ctx.chunkPos(), ctx.chunkGenerator());
        if (p == null) return Optional.empty();
        return Optional.of(new GenerationStub(new BlockPos(p.x(), p.y() + Gardens.MIDDLE, p.z()), b -> b.addPiece(new DeepPiece(p, Gardens.box(p.x(), p.y(), p.z(), BoundingBox::new)))));
    }

    /** Where it may stand is asked of the layer itself: Depths gives its layers their biomes only when it fills a chunk, so the game's own question would get the land's over it. */
    @Override
    public Optional<GenerationStub> findValidGenerationPoint(GenerationContext ctx) { return findGenerationPoint(ctx); }

    @Override
    public StructureType<?> type() { return SpiresStructures.GARDENS.get(); }
}
