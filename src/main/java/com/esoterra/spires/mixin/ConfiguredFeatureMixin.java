package com.esoterra.spires.mixin;

import com.esoterra.spires.world.KeepOut;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps the wild wood, boulders and lakes out of the cities ({@link KeepOut}). */
@Mixin(ConfiguredFeature.class)
public abstract class ConfiguredFeatureMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void spires$keepOut(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos at, CallbackInfoReturnable<Boolean> cir) {
        if (KeepOut.feature(level, generator, (ConfiguredFeature<?, ?>) (Object) this, at)) cir.setReturnValue(false);
    }
}
