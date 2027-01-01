package com.esoterra.spires.mixin;

import com.esoterra.spires.world.DeepCities;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/** An ancient city in Depths' deep layers is one of ours round the game's portal ({@link DeepCities#ancient}). */
@Mixin(Structure.class)
public abstract class StructureMixin {
    @Inject(method = "generate", at = @At("RETURN"), cancellable = true)
    private void spires$ancient(RegistryAccess registries, ChunkGenerator generator, BiomeSource biomes, RandomState noise, StructureTemplateManager templates, long seed, ChunkPos at, int references,
                                LevelHeightAccessor heights, Predicate<Holder<Biome>> valid, CallbackInfoReturnable<StructureStart> cir) {
        StructureStart was = cir.getReturnValue(), now = DeepCities.ancient((Structure) (Object) this, was, registries, generator, templates, seed);
        if (now != was) cir.setReturnValue(now);
    }
}
