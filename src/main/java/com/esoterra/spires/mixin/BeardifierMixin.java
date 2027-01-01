package com.esoterra.spires.mixin;

import com.esoterra.spires.world.Cities;
import com.esoterra.spires.world.CityBeardifier;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Where a city reaches into a chunk, its terrain follows the city's ground ({@link CityBeardifier}). */
@Mixin(Beardifier.class)
public abstract class BeardifierMixin {
    @Shadow @Final protected ObjectListIterator<Beardifier.Rigid> pieceIterator;
    @Shadow @Final protected ObjectListIterator<JigsawJunction> junctionIterator;

    @Inject(method = "forStructuresInChunk", at = @At("RETURN"), cancellable = true)
    private static void spires$cityGround(StructureManager structures, ChunkPos chunk, CallbackInfoReturnable<Beardifier> cir) {
        if (!(((StructureManagerAccessor) structures).spires$level() instanceof ServerLevelAccessor a)) return;
        ServerLevel level = a.getLevel();
        Cities.Cell c = Cities.at(level, level.getChunkSource().getGenerator(), chunk);
        if (c == null) return;
        BeardifierMixin b = (BeardifierMixin) (Object) cir.getReturnValue();
        cir.setReturnValue(new CityBeardifier(b.pieceIterator, b.junctionIterator, c.city(), chunk));
    }
}
