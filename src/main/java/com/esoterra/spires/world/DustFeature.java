package com.esoterra.spires.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.ArrayList;
import java.util.List;

/**
 * Lays the thin layers of sand on top of a city's dunes and in the corners of its walls. {@link Builder} works them out with everything else, but nothing
 * grows in a thin layer, so they are laid last of all, round whatever of the desert's own came up in the streets.
 */
public final class DustFeature extends Feature<NoneFeatureConfiguration> {
    public DustFeature() { super(NoneFeatureConfiguration.CODEC); }

    /** What is still to be laid in the chunk a thread makes: all of a chunk's features are placed one after another by one thread. */
    static final class Heap {
        private final ChunkPos chunk;
        private final List<BlockPos> at = new ArrayList<>();
        private final List<BlockState> of = new ArrayList<>();
        private final List<Integer> deep = new ArrayList<>();

        Heap(ChunkPos chunk) { this.chunk = chunk; }

        /** @param eighths how much of the block it fills */
        void add(int x, int y, int z, BlockState s, int eighths) {
            at.add(new BlockPos(x, y, z));
            of.add(s);
            deep.add(eighths);
        }

        /** Leaves it to this thread's next {@link DustFeature}. */
        void leave() { LEFT.set(this); }
    }

    private static final ThreadLocal<Heap> LEFT = new ThreadLocal<>();

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        Heap h = LEFT.get();
        if (h == null) return false;
        LEFT.remove();
        // what is left of a chunk that came to grief
        if (!h.chunk.equals(new ChunkPos(ctx.origin()))) return false;
        WorldGenLevel level = ctx.level();
        // what came up where it would lie deep stands on a block of it instead, for in a hole of its own it would look dropped there
        for (int i = 0; i < h.at.size(); i++) if (h.deep.get(i) >= (level.getBlockState(h.at.get(i)).is(Blocks.CACTUS) ? 2 : 4)) lift(level, h.at.get(i));
        for (int i = 0; i < h.at.size(); i++) {
            BlockPos p = h.at.get(i), on = p.below();
            BlockState s = h.of.get(i), there = level.getBlockState(p);
            // the land may have laid its own there a moment before, or a loose stone that more than a dusting covers
            if ((there.isAir() || there.is(s.getBlock()) || h.deep.get(i) >= 2 && stone(there)) && level.getBlockState(on).isFaceSturdy(level, on, Direction.UP) && !crowds(level, p)) level.setBlock(p, s, 2 | 16);
        }
        return !h.at.isEmpty();
    }

    private static boolean plant(BlockState s) { return s.getBlock() instanceof BushBlock || s.is(Blocks.CACTUS); }

    /** Esoterra: Core's loose flint, which Depths strews over the badlands. */
    private static boolean stone(BlockState s) { return s.getBlockHolder().is(new ResourceLocation("esoterra_core", "loose_flint")); }

    /** Heaps a block of the sand that a plant grows in under it. */
    private static void lift(WorldGenLevel level, BlockPos p) {
        BlockState sand = level.getBlockState(p.below());
        if (!sand.is(BlockTags.SAND)) return;
        List<BlockState> all = new ArrayList<>();
        BlockPos.MutableBlockPos up = p.mutable();
        for (BlockState s = level.getBlockState(up); plant(s); s = level.getBlockState(up.move(Direction.UP))) all.add(s);
        if (all.isEmpty() || !level.getBlockState(up).isAir()) return;
        level.setBlock(p, sand, 2 | 16);
        for (int k = all.size(); k > 0; k--) level.setBlock(p.above(k), all.get(k - 1), 2 | 16);
    }

    /** Whether a cactus stands beside a place: it breaks where anything firm lies against it. */
    private static boolean crowds(WorldGenLevel level, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) if (level.getBlockState(p.relative(d)).is(Blocks.CACTUS)) return true;
        return false;
    }
}
