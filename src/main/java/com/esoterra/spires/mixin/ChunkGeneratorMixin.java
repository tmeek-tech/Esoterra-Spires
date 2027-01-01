package com.esoterra.spires.mixin;

import com.esoterra.spires.world.Cities;
import com.esoterra.spires.world.CityStructure;
import com.esoterra.spires.world.DeepCities;
import com.esoterra.spires.world.KeepOut;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tells {@link Cities} which generator a world's structures are worked out for: a placement is asked for chunks without it. */
@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
    @Inject(method = "createState", at = @At("RETURN"))
    private void spires$bind(HolderLookup<StructureSet> sets, RandomState noise, long seed, CallbackInfoReturnable<ChunkGeneratorStructureState> cir) {
        Cities.bind((ChunkGenerator) (Object) this, noise, seed, cir.getReturnValue());
    }

    /** No village or lesser ruin where a city stands. */
    @Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
    private void spires$keepOut(StructureSet.StructureSelectionEntry entry, StructureManager structures, RegistryAccess registries, RandomState noise, StructureTemplateManager templates, long seed,
                                ChunkAccess chunk, ChunkPos at, SectionPos section, CallbackInfoReturnable<Boolean> cir) {
        if (KeepOut.structure(entry.structure(), (ChunkGenerator) (Object) this, seed, at)) cir.setReturnValue(false);
    }

    /** The cities below are built when all else in a chunk is done. */
    @Inject(method = "applyBiomeDecoration", at = @At("TAIL"))
    private void spires$below(WorldGenLevel level, ChunkAccess chunk, StructureManager structures, CallbackInfo ci) {
        DeepCities.build(level, chunk, structures, (ChunkGenerator) (Object) this);
    }

    /** The game stops at the first cell of a ring that holds something, which with cells as wide as these may be the farthest: tell the nearest city. */
    @Inject(method = "findNearestMapStructure", at = @At("HEAD"), cancellable = true)
    private void spires$nearest(ServerLevel level, HolderSet<Structure> wanted, BlockPos from, int rings, boolean unknownOnly, CallbackInfoReturnable<Pair<BlockPos, Holder<Structure>>> cir) {
        if (unknownOnly || wanted.size() != 1 || !(wanted.get(0).value() instanceof CityStructure)) return;
        BlockPos at = Cities.nearest((ChunkGenerator) (Object) this, level.getSeed(), from, Math.min(rings, 24));
        cir.setReturnValue(at == null ? null : Pair.of(at, wanted.get(0)));
    }
}
