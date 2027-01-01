package com.esoterra.spires.world;

import com.esoterra.spires.city.Deep;
import com.esoterra.spires.city.Part;
import com.esoterra.spires.city.Rand;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.material.FluidState;

/** Lays the part of a city below that lies in one chunk. */
final class DeepBuilder {
    private DeepBuilder() {}

    static void lay(WorldGenLevel level, ChunkAccess here, Deep c, Palette pal) {
        int x0 = here.getPos().getMinBlockX(), z0 = here.getPos().getMinBlockZ(), lo = Math.max(level.getMinBuildHeight(), c.lo()), hi = Math.min(level.getMaxBuildHeight() - 1, c.hi());
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.CAVE_AIR.defaultBlockState();
        // whoever was set down there while the caves were made
        if (here instanceof ProtoChunk q) q.getEntities().removeIf(t -> {
            ListTag at = t.getList("Pos", Tag.TAG_DOUBLE);
            return c.within((int) Math.floor(at.getDouble(0)), (int) Math.floor(at.getDouble(1)), (int) Math.floor(at.getDouble(2)));
        });
        for (int x = x0; x < x0 + 16; x++) for (int z = z0; z < z0 + 16; z++) {
            if (!c.covers(x, z)) continue;
            for (int y = lo; y <= hi; y++) {
                int code = c.at(x, y, z);
                if (code == 0) continue;
                BlockState old = here.getBlockState(p.set(x, y, z)), s;
                int part = Part.part(code);
                if (part == Part.VOID) s = air;
                else if (part == Part.NATIVE && old.getFluidState().isEmpty() && old.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) continue;
                else s = pal.state(code, x, y, z, b -> true, f -> null);
                if (s == null) s = air;
                if (s == old) continue;
                level.setBlock(p, s, 2 | 16);
                if (s.getBlock() instanceof WallBlock || s.getBlock() instanceof CrossCollisionBlock) here.markPosForPostprocessing(p);
            }
        }
        for (Deep.Chest q : c.chests()) {
            if (q.x() >> 4 != here.getPos().x || q.z() >> 4 != here.getPos().z) continue;
            if (level.getBlockEntity(p.set(q.x(), q.y(), q.z())) instanceof RandomizableContainerBlockEntity e) e.setLootTable(new ResourceLocation(q.loot()), Rand.hash(c.seed, q.x(), q.y(), q.z()));
        }
        for (Deep.Den d : c.dens()) if ((int) Math.floor(d.x()) >> 4 == here.getPos().x && (int) Math.floor(d.z()) >> 4 == here.getPos().z) DepthsCaves.settle(level, d, c.seed, new Plan(c, pal, level));
    }

    /** A city as it will stand, all of it, and rock where it leaves the land as it is. */
    private record Plan(Deep c, Palette pal, WorldGenLevel level) implements BlockGetter {
        @Override
        public BlockEntity getBlockEntity(BlockPos p) { return null; }

        @Override
        public BlockState getBlockState(BlockPos p) {
            int code = c.at(p.getX(), p.getY(), p.getZ()), part = Part.part(code);
            BlockState s = part == Part.VOID ? null : code == 0 || part == Part.NATIVE ? Blocks.DEEPSLATE.defaultBlockState() : pal.state(code, p.getX(), p.getY(), p.getZ(), b -> true, f -> null);
            return s == null ? Blocks.CAVE_AIR.defaultBlockState() : s;
        }

        @Override
        public FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }

        @Override
        public int getHeight() { return level.getHeight(); }

        @Override
        public int getMinBuildHeight() { return level.getMinBuildHeight(); }
    }
}
