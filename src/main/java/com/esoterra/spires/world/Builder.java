package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import com.esoterra.spires.city.City;
import com.esoterra.spires.city.Dress;
import com.esoterra.spires.city.Lot;
import com.esoterra.spires.city.Paint;
import com.esoterra.spires.city.Part;
import com.esoterra.spires.city.Rand;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Lays the part of a city that lies in one chunk. */
final class Builder {
    private Builder() {}

    /** Takes a city's blocks into a chunk. */
    private static final class Mason implements Paint.Sink {
        private final WorldGenLevel level;
        private final ChunkAccess here;
        private final Palette pal;
        private final long seed;
        private final int x0, z0, floor, roof;
        private final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        /** The land's own turf, or whatever else lies in the streets of such a land. */
        final BlockState[] turf = new BlockState[256];
        /** What grows in the land, by squares of four blocks, and how high that lies. */
        final Growth[] growth = new Growth[16];
        final int[] band = new int[16];
        /** What may climb on the walls of a city, and the one of them that does on this one's; null for none. */
        private final Set<String> climbers;
        @Nullable private final String climber;
        /** The kind of tree that took root in the building being laid; null for none, and out of doors. */
        @Nullable Growth.Tree tree;
        final DustFeature.Heap dust;

        Mason(WorldGenLevel level, ChunkAccess here, Palette pal, long seed, @Nullable String climber) {
            this.level = level;
            this.here = here;
            this.pal = pal;
            this.seed = seed;
            this.climbers = Set.copyOf(pal.dress.climbers());
            this.climber = climber;
            this.dust = new DustFeature.Heap(here.getPos());
            this.x0 = here.getPos().getMinBlockX();
            this.z0 = here.getPos().getMinBlockZ();
            this.floor = level.getMinBuildHeight();
            this.roof = level.getMaxBuildHeight();
        }

        private boolean in(int x, int z) { return x >= x0 && z >= z0 && x < x0 + 16 && z < z0 + 16; }

        private int at(int x, int z) { return (x - x0) * 16 + z - z0; }

        BlockState turf(int x, int z) { return turf[at(x, z)]; }

        private int square(int x, int z) { return (x - x0 >> 2) * 4 + (z - z0 >> 2); }

        private boolean grows(String block, int x, int z) { return climbers.contains(block) ? block.equals(climber) : growth[square(x, z)].has(block); }

        /** What only the land has a block for. */
        @Nullable
        private BlockState land(int what, int x, int y, int z) {
            return switch (what) {
                case Dress.TURF -> held(turf(x, z), x, y, z);
                case Dress.TURF_HALF -> Soil.half(turf(x, z));
                case Dress.EARTH -> pal.earth(turf(x, z), x, y, z);
                case Dress.WOOD -> tree == null ? null : tree.wood();
                case Dress.LEAVES -> {
                    Growth.Tree t = tree != null ? tree : growth[square(x, z)].tree(Rand.unit(seed ^ 4, Math.floorDiv(x, 5), Math.floorDiv(z, 5)), band[square(x, z)]);
                    yield t == null ? null : t.leaves();
                }
                // one kind to a patch, with another in it here and there
                case Dress.FLOWER -> growth[square(x, z)].flower(0.8 * Rand.unit(seed ^ 3, Math.floorDiv(x, 9), 0, Math.floorDiv(z, 9)) + 0.2 * Rand.unit(seed, x, y, z));
                default -> null;
            };
        }

        /** Sand hangs on nothing: over a hollow it is what lies under it. */
        private BlockState held(BlockState s, int x, int y, int z) {
            return s.getBlock() instanceof FallingBlock && y > floor && here.getBlockState(p.set(x, y - 1, z)).isAir() ? pal.earth(s, x, y, z) : s;
        }

        @Override
        public void set(int x, int y, int z, int code) {
            if (y < floor || y >= roof || !in(x, z)) return;
            BlockState s = pal.state(code, x, y, z, b -> grows(b, x, z), f -> land(f, x, y, z));
            if (s == null) return;
            if (Part.part(code) == Part.DRIFT) {
                if (Part.arg(code) < 8) {
                    dust.add(x, y, z, s, Part.arg(code));
                    return;
                }
                s = held(s, x, y, z);
            }
            BlockState old = here.getBlockState(p.set(x, y, z));
            if (old == s) return;
            // the crowns of trees that stand beyond the city's edge are let be where nothing but air would take their place
            if (s.isAir() && (old.is(BlockTags.LEAVES) || old.is(BlockTags.LOGS))) return;
            level.setBlock(p, s, 2 | 16);
            if (joins(s.getBlock())) here.markPosForPostprocessing(p);
            if (!s.is(Blocks.SNOW)) return;
            BlockState under = here.getBlockState(p.move(Direction.DOWN));
            if (under.hasProperty(BlockStateProperties.SNOWY)) level.setBlock(p, under.setValue(BlockStateProperties.SNOWY, true), 2 | 16);
        }

        @Override
        public double fine(int x, int z) { return DepthsLand.fine(x, z); }

        @Override
        public boolean open(int x, int y, int z) {
            if (!in(x, z) || y < floor || y >= roof) return true;
            BlockState s = here.getBlockState(p.set(x, y, z));
            return s.isAir() || s.getFluidState().isEmpty() && (s.canBeReplaced() || s.is(Blocks.MOSS_CARPET) || s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty());
        }

        @Override
        public boolean wet(int x, int y, int z) { return in(x, z) && y >= floor && y < roof && !here.getFluidState(p.set(x, y, z)).isEmpty(); }

        @Override
        public boolean firm(int x, int y, int z) { return in(x, z) && y >= floor && y < roof && here.getBlockState(p.set(x, y, z)).isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP); }
    }

    static void build(WorldGenLevel level, ChunkGenerator generator, Cities.Cell cell, ChunkPos chunk) {
        City c = cell.city();
        int x0 = chunk.getMinBlockX(), z0 = chunk.getMinBlockZ(), floor = level.getMinBuildHeight();
        ChunkAccess here = level.getChunk(chunk.x, chunk.z);
        Palette pal = cell.palette();
        RegistryAccess all = level.registryAccess();
        Mason out = new Mason(level, here, pal, c.seed, cell.climber(c, all));
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int[] h = new int[256], top = new int[256];
        for (int i = 0; i < 256; i++) h[i] = ground(here, x0 + (i >> 4), z0 + (i & 15), floor, p);
        for (int i = 0; i < 16; i++) {
            int x = x0 + (i >> 2) * 4 + 2, z = z0 + (i & 3) * 4 + 2;
            int y = h[(x - x0) * 16 + z - z0];
            out.growth[i] = Growth.of(here.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y + 1), QuartPos.fromBlock(z)), all);
            out.band[i] = Growth.band(y - generator.getSeaLevel());
        }
        // the ground
        for (int i = 0; i < 256; i++) {
            int x = x0 + (i >> 4), z = z0 + (i & 15);
            BlockState own = Soil.own(here.getBlockState(p.set(x, h[i], z)), here.getBlockState(p.set(x, h[i] + 1, z)));
            out.turf[i] = own == null ? pal.turf(x, z) : own;
            if (c.use(x, z) != City.WILD || c.sandy(x, z) || c.beyond(x, z, x, z)) sweep(level, here, x, z, h[i], p);
            Paint.ground(c, x, z, h[i], out);
            // the city's own wall stands no higher than this
            top[i] = h[i] + 15;
        }
        // what stands on it, the later over the earlier
        for (int n : Cities.lots(c, x0, z0, x0 + 15, z0 + 15)) {
            Lot.Built b = cell.building(c, n);
            Growth.Tree t = cell.tree(c, n, all);
            for (int i = 0; i < 256; i++) {
                int x = x0 + (i >> 4), z = z0 + (i & 15);
                if (!b.near(x, z)) continue;
                out.tree = t;
                Paint.building(c, b, x, z, h[i], out);
                top[i] = Math.max(top[i], b.hi() + 1);
                left(level, c, b, x, z, h[i], out.turf[i], p);
            }
        }
        out.tree = null;
        // and what the years laid over it all
        for (int i = 0; i < 256; i++) Paint.veil(c, x0 + (i >> 4), z0 + (i & 15), h[i], top[i], out);
        trees(level, generator, cell, c, out, chunk);
        out.dust.leave();
    }

    /** How far from the middle an outline goes: about as far as the one start that is asked for it answers for. */
    static final double OUTLINE = 114;

    /**
     * Sets what a square of land holds of a city's heart down in a stand-in world, whole and at once, for somebody who wants its outline: the top of its
     * ground and what shows of its buildings from outside. Not what grows on them or lies about, nor what is hidden, to keep it light: Distant Horizons
     * holds on to a structure of a quarter of a million blocks at most, and makes a heavier one again for every tile of its map.
     */
    static void outline(WorldGenLevel level, Cities.Cell cell, BoundingBox box) {
        City c = cell.city();
        Palette pal = cell.palette();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        Paint.Sink out = new Paint.Sink() {
            @Override
            public void set(int x, int y, int z, int code) {
                BlockState s = pal.state(code, x, y, z, b -> false, f -> f == Dress.TURF ? pal.turf(x, z) : f == Dress.EARTH ? pal.earth(pal.turf(x, z), x, y, z) : null);
                if (s != null && !s.isAir()) level.setBlock(p.set(x, y, z), s, 2);
            }

            @Override
            public boolean open(int x, int y, int z) { return true; }
        };
        List<Lot.Built> built = new ArrayList<>();
        for (int n : Cities.lots(c, box.minX(), box.minZ(), box.maxX(), box.maxZ())) {
            Lot l = c.lots.get(n);
            if (Math.hypot(l.x0 + l.w / 2.0 - c.cx, l.z0 + l.d / 2.0 - c.cz) < OUTLINE) built.add(cell.building(c, n));
        }
        Paint.outline(c, built, box.minX(), box.minZ(), box.maxX(), box.maxZ(), OUTLINE + 6, out);
    }

    private static final ResourceLocation FINDS = new ResourceLocation(Spires.MOD_ID, "archaeology/city");

    /** What the people left: jars standing by a wall here and there, and small things under the fallen stones for those who bring a brush. */
    private static void left(WorldGenLevel level, City c, Lot.Built b, int x, int z, int ground, BlockState turf, BlockPos.MutableBlockPos p) {
        double u = Rand.unit(c.seed ^ 0x6A6172, x, z);
        if (u > 0.985) {
            int y = b.floor(x, z);
            if (y != Integer.MIN_VALUE && level.getBlockState(p.set(x, y + 1, z)).isAir() && level.getBlockState(p.set(x, y, z)).isFaceSturdy(level, p, Direction.UP))
                level.setBlock(p.set(x, y + 1, z), Blocks.DECORATED_POT.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue((int) (u * 4e5) & 3)), 2 | 16);
        } else if (u < 0.012) {
            int h = b.heap(x, z);
            if (h < 2 || h > 7 || c.use(x, z) == City.POOL) return;
            int y = Paint.heapFoot(c, b, x, z, ground) + 1;
            BlockState there = level.getBlockState(p.set(x, y, z));
            if (there.isAir() || there.hasBlockEntity() || !there.isCollisionShapeFullBlock(level, p) || level.getBlockState(p.set(x, y - 1, z)).isAir()) return;
            level.setBlock(p.set(x, y, z), (turf.is(Blocks.SAND) ? Blocks.SUSPICIOUS_SAND : Blocks.SUSPICIOUS_GRAVEL).defaultBlockState(), 2 | 16);
            level.getBlockEntity(p, BlockEntityType.BRUSHABLE_BLOCK).ifPresent(e -> e.setLootTable(FINDS, Rand.hash(c.seed, x, y, z)));
        }
    }

    /** Set while the trees of the avenues are planted, so that they are not taken for the wild wood. */
    static final ThreadLocal<Boolean> PLANTING = ThreadLocal.withInitial(() -> false);

    /** Plants the trees of the avenues and squares: of a kind that grows in the land there, one kind to a land, and none where it has none. */
    private static void trees(WorldGenLevel level, ChunkGenerator generator, Cities.Cell cell, City c, Mason out, ChunkPos chunk) {
        for (City.Tree t : c.trees) {
            if (t.x() >> 4 != chunk.x || t.z() >> 4 != chunk.z) continue;
            Growth.Tree kind = cell.planted(t.x(), t.z(), level.registryAccess());
            if (kind == null) continue;
            // the ground may lie higher by now than the street did
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(t.x(), t.y() + 1, t.z());
            for (int k = 0; k < 12 && !level.getBlockState(at).canBeReplaced() && !level.getBlockState(at).is(Blocks.MOSS_CARPET); k++) at.move(Direction.UP);
            BlockState on = level.getBlockState(at.below()), in = level.getBlockState(at);
            if (!in.canBeReplaced() && !in.is(Blocks.MOSS_CARPET) || !in.getFluidState().isEmpty()) continue;
            if (!on.is(BlockTags.DIRT) && !on.is(BlockTags.SAND)) {
                if (on.is(BlockTags.SLABS)) at.move(Direction.DOWN);
                level.setBlock(at.below(), out.turf(t.x(), t.z()), 2 | 16);
            }
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
            PLANTING.set(true);
            try {
                kind.feature().place(level, generator, RandomSource.create(Rand.hash(c.seed, t.x(), t.z())), at.immutable());
            } finally {
                PLANTING.set(false);
            }
        }
    }

    /** Takes away what little lies on the land in a column before it is built on: dripstone, slabs, somebody else's stones. */
    private static void sweep(WorldGenLevel level, ChunkAccess here, int x, int z, int h, BlockPos.MutableBlockPos p) {
        for (int y = here.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15); y > h; y--) {
            BlockState s = here.getBlockState(p.set(x, y, z));
            if (!s.isAir() && s.getFluidState().isEmpty() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
    }

    /** The top of the land in a column: trees and what lies on the ground do not count, nor does water. */
    static int ground(ChunkAccess here, int x, int z, int floor, BlockPos.MutableBlockPos p) {
        int y = here.getHeight(Heightmap.Types.OCEAN_FLOOR, x & 15, z & 15);
        for (; y > floor; y--) {
            BlockState s = here.getBlockState(p.set(x, y, z));
            if (s.isAir() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || !s.getFluidState().isEmpty() || s.canBeReplaced()) continue;
            if (s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) break;
        }
        return y;
    }

    /** Whether a block's shape hangs on its neighbours', to be worked out once they all stand. */
    private static boolean joins(Block b) { return b instanceof WallBlock || b instanceof CrossCollisionBlock; }
}
