package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraftforge.fml.ModList;

import javax.annotation.Nullable;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.Map;

/**
 * The lie of the land before any of it is made: the ground's height, whether water lies over it, and the biome on it. In a
 * world of Esoterra: Depths from its surface oracle, which knows them cheaply and keeps them; elsewhere from the
 * generator's own height probes, slower. The same answer every time and on any thread.
 */
public interface Lay {
    /** The top solid block of the ground at a column. */
    int ground(int x, int z);

    /** The biome that lies on it. */
    Holder<Biome> biome(int x, int z);

    int sea();

    /** Whether a sea, a river or a lake lies over a column. */
    default boolean wet(int x, int z) { return ground(x, z) < sea(); }

    static Lay of(ChunkGenerator g, RandomState noise, LevelHeightAccessor heights) {
        Lay d = Depths.lay(g);
        if (d != null) return d;
        if (g instanceof NoiseBasedChunkGenerator n) {
            NoiseSettings s = n.generatorSettings().value().noiseSettings();
            int cell = s.getCellHeight();
            return new Dense(noise.router().finalDensity(), g, noise, Math.floorDiv(s.minY(), cell) * cell, Math.floorDiv(s.minY() + s.height(), cell) * cell, cell);
        }
        return new Probed(g, noise, heights);
    }

    /**
     * The world's own density asked at single points. The game's height probe sets up a chunk's whole noise for every column it is asked about,
     * which with a large terrain mod takes a tenth of a second; a handful of points of the density tell the ground as well and far sooner.
     * One thread at a time.
     */
    final class Dense implements Lay {
        private static final int STRIDE = 32;
        private final DensityFunction density;
        private final ChunkGenerator generator;
        private final RandomState noise;
        private final int bottom, top, cell;
        /** Where the ground lies in the middle of each square of land, for the columns round it to start from: seldom far off, and the same whoever asks first. */
        private final Map<Long, Integer> middles = new HashMap<>();

        Dense(DensityFunction density, ChunkGenerator generator, RandomState noise, int bottom, int top, int cell) {
            this.density = density.mapAll(new Kept());
            this.generator = generator;
            this.noise = noise;
            this.bottom = bottom;
            this.top = top;
            this.cell = cell;
        }

        private double at(int x, int y, int z) { return density.compute(new DensityFunction.SinglePointContext(x, y, z)); }

        @Override
        public synchronized int ground(int x, int z) {
            int i = x >> 6, k = z >> 6;
            Integer m = middles.get(ChunkPos.asLong(i, k));
            if (m == null) {
                if (middles.size() > 40000) middles.clear();
                middles.put(ChunkPos.asLong(i, k), m = from((i << 6) + 32, (k << 6) + 32, top - STRIDE));
            }
            return from(x, z, bottom + (m - bottom) / cell * cell - STRIDE / 2);
        }

        /** The ground at a column, looked for up or down from a height. */
        private int from(int x, int z, int start) {
            // the corners the game works its cells out from
            x = Math.floorDiv(x + 2, 4) * 4;
            z = Math.floorDiv(z + 2, 4) * 4;
            int lo = Math.max(bottom, Math.min(top - STRIDE, start)), hi = lo + STRIDE;
            double under = at(x, lo, z), over;
            if (under > 0) {
                // up until there is sky
                while ((over = at(x, hi, z)) > 0) {
                    if (hi >= top) return top - 1;
                    lo = hi;
                    under = over;
                    hi = Math.min(top, hi + STRIDE);
                }
            } else {
                // down until there is rock
                do {
                    if (lo <= bottom) return bottom;
                    hi = lo;
                    over = under;
                    lo = Math.max(bottom, lo - STRIDE);
                } while ((under = at(x, lo, z)) <= 0);
            }
            while (hi - lo > cell) {
                int mid = lo + (hi - lo) / cell / 2 * cell;
                double d = at(x, mid, z);
                if (d > 0) {
                    lo = mid;
                    under = d;
                } else {
                    hi = mid;
                    over = d;
                }
            }
            return lo + Math.max(0, Math.min(hi - lo - 1, (int) Math.ceil((hi - lo) * under / (under - over)) - 1));
        }

        @Override
        public Holder<Biome> biome(int x, int z) {
            return generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(Math.max(sea(), ground(x, z)) + 1), QuartPos.fromBlock(z), noise.sampler());
        }

        @Override
        public int sea() { return generator.getSeaLevel(); }

        /** Gives a density what the game gives it in a chunk: those of its parts that are the same all the way down a column are worked out once for it. */
        private static final class Kept implements DensityFunction.Visitor {
            private final Map<DensityFunction, DensityFunction> seen = new HashMap<>();

            @Override
            public DensityFunction apply(DensityFunction f) {
                DensityFunction k = seen.get(f);
                if (k == null) {
                    k = f;
                    if (f instanceof DensityFunctions.MarkerOrMarked m) {
                        String type = String.valueOf((Object) m.type());
                        if (type.equals("FlatCache")) k = new Column(m.wrapped(), true);
                        else if (type.equals("Cache2D")) k = new Column(m.wrapped(), false);
                    }
                    seen.put(f, k);
                }
                return k;
            }
        }

        /** Remembers a function's answer for the column it was asked about last. */
        private static final class Column implements DensityFunction.SimpleFunction {
            private final DensityFunction of;
            private final boolean flat;
            private int x = Integer.MIN_VALUE, z;
            private double value;

            Column(DensityFunction of, boolean flat) {
                this.of = of;
                this.flat = flat;
            }

            @Override
            public double compute(FunctionContext at) {
                int i = flat ? at.blockX() & ~3 : at.blockX(), k = flat ? at.blockZ() & ~3 : at.blockZ();
                if (i != x || k != z || x == Integer.MIN_VALUE) {
                    value = of.compute(flat ? new DensityFunction.SinglePointContext(i, 0, k) : at);
                    x = i;
                    z = k;
                }
                return value;
            }

            @Override
            public double minValue() { return of.minValue(); }

            @Override
            public double maxValue() { return of.maxValue(); }

            @Override
            public KeyDispatchDataCodec<? extends DensityFunction> codec() { throw new UnsupportedOperationException("never saved"); }
        }
    }

    /** The generator's own answers. */
    record Probed(ChunkGenerator generator, RandomState noise, LevelHeightAccessor heights) implements Lay {
        @Override
        public int ground(int x, int z) { return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, noise) - 1; }

        @Override
        public Holder<Biome> biome(int x, int z) {
            return generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(Math.max(sea(), ground(x, z)) + 1), QuartPos.fromBlock(z), noise.sampler());
        }

        @Override
        public int sea() { return generator.getSeaLevel(); }
    }

    /** Esoterra: Depths' surface oracle, found by name so that nothing here needs that mod. */
    final class Depths implements Lay {
        private static MethodHandle installed, isDeep, oracleOf, packGround, biomeAt;
        private static boolean looked;
        private final Object oracle;
        private final int sea;

        private Depths(Object oracle, int sea) {
            this.oracle = oracle;
            this.sea = sea;
        }

        private static synchronized void look() {
            if (looked) return;
            looked = true;
            if (ModList.get() == null || !ModList.get().isLoaded("esoterra_depths")) return;
            try {
                Class<?> world = Class.forName("com.explorationremix.world.DeepWorld"), oracle = Class.forName("com.explorationremix.world.gen.SurfaceOracle");
                MethodHandles.Lookup l = MethodHandles.publicLookup();
                MethodHandle in = l.findStatic(world, "installed", MethodType.methodType(boolean.class));
                isDeep = l.unreflect(java.util.Arrays.stream(world.getMethods()).filter(m -> m.getName().equals("isDeepGenerator")).findFirst().orElseThrow())
                        .asType(MethodType.methodType(boolean.class, Object.class));
                oracleOf = l.findStatic(world, "oracle", MethodType.methodType(oracle)).asType(MethodType.methodType(Object.class));
                packGround = l.findVirtual(oracle, "packGround", MethodType.methodType(int.class, int.class, int.class))
                        .asType(MethodType.methodType(int.class, Object.class, int.class, int.class));
                biomeAt = l.findVirtual(oracle, "biome", MethodType.methodType(Holder.class, int.class, int.class))
                        .asType(MethodType.methodType(Holder.class, Object.class, int.class, int.class));
                installed = in;
            } catch (Throwable t) {
                Spires.LOGGER.warn("Esoterra: Depths' surface oracle is not where it was, so the ground is read the slow way: {}", t.toString());
            }
        }

        @Nullable
        static Lay lay(ChunkGenerator g) {
            look();
            if (installed == null) return null;
            try {
                if (!(boolean) installed.invokeExact() || !(boolean) isDeep.invokeExact((Object) g)) return null;
                Object o = (Object) oracleOf.invokeExact();
                return o == null ? null : new Depths(o, g.getSeaLevel());
            } catch (Throwable t) {
                return null;
            }
        }

        @Override
        public int ground(int x, int z) {
            try {
                return (int) packGround.invokeExact(oracle, x, z);
            } catch (Throwable t) {
                throw new IllegalStateException(t);
            }
        }

        @Override
        @SuppressWarnings("unchecked")
        public Holder<Biome> biome(int x, int z) {
            try {
                return (Holder<Biome>) (Holder) biomeAt.invokeExact(oracle, x, z);
            } catch (Throwable t) {
                throw new IllegalStateException(t);
            }
        }

        @Override
        public int sea() { return sea; }
    }

    static boolean watery(Holder<Biome> b) {
        return b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_DEEP_OCEAN) || b.is(BiomeTags.IS_RIVER);
    }
}
