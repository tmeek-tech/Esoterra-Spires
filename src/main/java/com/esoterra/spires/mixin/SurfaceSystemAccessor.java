package com.esoterra.spires.mixin;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SurfaceSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The bands of coloured clay in the badlands, which the game tells to nobody but its own surface rules. */
@Mixin(SurfaceSystem.class)
public interface SurfaceSystemAccessor {
    @Invoker("getBand")
    BlockState spires$band(int x, int y, int z);
}
