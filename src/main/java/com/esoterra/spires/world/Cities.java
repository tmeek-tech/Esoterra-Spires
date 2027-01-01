package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import com.esoterra.spires.city.City;
import com.esoterra.spires.city.Dress;
import com.esoterra.spires.city.Land;
import com.esoterra.spires.city.Lot;
import com.esoterra.spires.city.Rand;
import com.esoterra.spires.city.Site;
import com.esoterra.spires.city.Veil;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraftforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.lang.ref.SoftReference;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.FutureTask;

/**
 * The cities of a world: one to a cell of {@link CityPlacement#spacing()} chunks a side where the land has room, planned when any chunk of its cell is
 * first asked about and the same every time. Any thread may ask.
 */
public final class Cities {
    private Cities() {}

    /** How far from its middle a city may touch the land: its size, the ground it draws after it, and the aqueduct and the older ruins beyond its wall. */
    public static final int REACH = 340;
    /** The chunks one structure start answers for, a side: the game looks for starts no farther than eight chunks off. */
    static final int TILE = 16;

    private static final List<World> WORLDS = new CopyOnWriteArrayList<>();
    /** The buildings worked out last, whichever city they are of, the oldest forgotten first once all of them together hold so many blocks. */
    private static final long KEPT = 9_000_000;
    private static long kept;
    private static final LinkedHashMap<Building, Lot.Built> BUILT = new LinkedHashMap<>(1024, 0.75F, true);

    private static void keep(Building k, Lot.Built b) {
        synchronized (BUILT) {
            if (BUILT.put(k, b) == null) kept += b.size();
            for (var i = BUILT.values().iterator(); kept > KEPT && i.hasNext(); ) {
                Lot.Built o = i.next();
                if (o == b) break;
                kept -= o.size();
                i.remove();
            }
        }
    }

    private record Building(Cell cell, int n) {}

    /** One world's cities. */
    public static final class World {
        final long seed;
        final ChunkGenerator generator;
        final RandomState noise;
        final CityPlacement placement;
        final HolderSet<Biome> biomes;
        final LevelHeightAccessor heights;
        private final Map<Long, FutureTask<Cell>> cells = new ConcurrentHashMap<>();
        private volatile Cell last;
        private volatile Lay lay;

        /** The lie of its land. */
        Lay lay() {
            Lay l = lay;
            if (l == null) synchronized (this) {
                l = lay;
                if (l == null) lay = l = Lay.of(generator, noise, heights);
            }
            return l;
        }

        World(long seed, ChunkGenerator generator, RandomState noise, CityPlacement placement, HolderSet<Biome> biomes) {
            this.seed = seed;
            this.generator = generator;
            this.noise = noise;
            this.placement = placement;
            this.biomes = biomes;
            this.heights = LevelHeightAccessor.create(generator.getMinY(), generator.getGenDepth());
        }

        /** The cell a chunk lies in. */
        public Cell cell(int chunkX, int chunkZ) {
            int s = placement.spacing(), i = Math.floorDiv(chunkX, s), k = Math.floorDiv(chunkZ, s);
            Cell l = last;
            if (l != null && l.i == i && l.k == k) return l;
            long key = ChunkPos.asLong(i, k);
            FutureTask<Cell> t = cells.computeIfAbsent(key, n -> new FutureTask<>(() -> found(i, k)));
            try {
                return last = Aside.done(t);
            } catch (Exception e) {
                Throwable c = e.getCause() == null ? e : e.getCause();
                Spires.LOGGER.error("The city of cell {} {} could not be planned, so none stands there", i, k, c);
                Cell none = new Cell(this, i, k, null);
                FutureTask<Cell> gone = new FutureTask<>(() -> none);
                gone.run();
                cells.put(key, gone);
                return none;
            }
        }

        /** The cells somebody was sent to look at. */
        private final Set<Long> sent = ConcurrentHashMap.newKeySet();

        /** The cell a column lies in where that is known yet. Where not, it is worked out aside: for the game's own thread, which must not wait for it. */
        @Nullable
        Cell known(int x, int z) {
            int s = placement.spacing() * 16, i = Math.floorDiv(x, s), k = Math.floorDiv(z, s);
            Cell l = last;
            if (l != null && l.i == i && l.k == k) return l;
            long key = ChunkPos.asLong(i, k);
            FutureTask<Cell> t = cells.get(key);
            if (t != null && t.isDone()) return cell(x >> 4, z >> 4);
            if (sent.add(key)) Util.backgroundExecutor().execute(() -> cell(x >> 4, z >> 4));
            return null;
        }

        private Cell found(int i, int k) {
            long t = System.nanoTime();
            int width = placement.spacing() * 16, x0 = i * width, z0 = k * width;
            long s = Rand.hash(seed ^ placement.saltValue(), i, k);
            Lay lay = lay();
            Land land = land(lay);
            int highest = heights.getMaxBuildHeight() - 172;
            for (Site site : Site.find(s, x0 + REACH, z0 + REACH, Math.max(1, width - 2 * REACH), highest, 10, land)) {
                Holder<Biome> biome = lay.biome(site.x, site.z);
                double lush = Climate.lush(biome);
                Dress dress = Lands.dress(Climate.land(biome), s);
                Veil veil = Climate.veil(biome, dress.veil);
                City c = City.plan(s, site.x, site.z, site.size, lush, veil, land);
                if (c == null) continue;
                Cell cell = new Cell(this, i, k, new Found(s, site.x, site.z, site.size, lush, veil, c.radius));
                cell.palette = new Palette(dress);
                cell.city = new SoftReference<>(c);
                Spires.LOGGER.debug("City at {} {}, {} across, planned in {} ms", site.x, site.z, 2 * c.radius, (System.nanoTime() - t) / 1000000);
                return cell;
            }
            return new Cell(this, i, k, null);
        }

        /** The level that is made here; null while nobody has one. */
        @Nullable
        private ServerLevel level() {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) for (ServerLevel l : server.getAllLevels()) if (l.getChunkSource().getGenerator() == generator) return l;
            return null;
        }

        Land land(Lay lay) {
            ServerLevel level = level();
            return new Land() {
                @Override
                public int ground(int x, int z) { return lay.ground(x, z); }

                @Override
                public int sea() { return lay.sea(); }

                @Override
                public boolean allowed(int x, int z) { return biomes.contains(lay.biome(x, z)); }

                @Override
                public int kind(int x, int z) { return Climate.kind(lay.biome(x, z)); }

                @Override
                public double charm(int x, int z) { return Climate.charm(lay.biome(x, z)); }

                @Override
                public Cover cover(int x, int z) {
                    Holder<Biome> b = lay.biome(x, z);
                    double lush = Climate.lush(b);
                    return new Cover(lush, Climate.sand(b), Climate.moss(b, lush, level == null ? null : Growth.of(b, level.registryAccess())),
                            b.value().hasPrecipitation() && b.value().coldEnoughToSnow(new BlockPos(x, lay.ground(x, z) + 1, z)));
                }

                @Override
                public double[] wind() { return level == null ? null : DepthsLand.wind(level); }
            };
        }

        /** The city whose ground a column may lie on, or null. */
        @Nullable
        public Cell near(int x, int z, int margin) {
            Cell c = cell(x >> 4, z >> 4);
            return c.reaches(x, z, margin) ? c : null;
        }

        public CityPlacement placement() { return placement; }
    }

    /** What is kept of a city that was found: enough to plan it again. */
    public record Found(long seed, int x, int z, int size, double lush, Veil veil, int radius) {}

    /** One cell of the world and its city, if it has one. */
    public static final class Cell {
        final World world;
        final int i, k;
        @Nullable public final Found found;
        private volatile SoftReference<City> city = new SoftReference<>(null);
        private FutureTask<City> again;
        private Palette palette;
        private final Map<Integer, FutureTask<Lot.Built>> making = new ConcurrentHashMap<>();

        Cell(World world, int i, int k, @Nullable Found found) {
            this.world = world;
            this.i = i;
            this.k = k;
            this.found = found;
        }

        /** Whether its city may lie within a distance of a column, by its square. */
        boolean reaches(int x, int z, int margin) { return found != null && Math.abs(x - found.x) <= found.radius + margin && Math.abs(z - found.z) <= found.radius + margin; }

        /** The city, planned again where memory ran short. */
        public City city() {
            City c = city.get();
            if (c != null) return c;
            FutureTask<City> t;
            synchronized (this) {
                c = city.get();
                if (c != null) return c;
                if (again == null) again = new FutureTask<>(this::plan);
                t = again;
            }
            try {
                return Aside.done(t);
            } catch (Exception e) {
                synchronized (this) {
                    if (again == t) again = null;
                }
                throw new IllegalStateException("The city at " + found.x + " " + found.z + " could not be planned again", e.getCause() == null ? e : e.getCause());
            }
        }

        private City plan() {
            Found f = found;
            City c = City.plan(f.seed, f.x, f.z, f.size, f.lush, f.veil, world.land(world.lay()));
            synchronized (this) {
                city = new SoftReference<>(c);
                again = null;
            }
            Spires.LOGGER.debug("City at {} {} planned again", f.x, f.z);
            return c;
        }

        /** The city if it is at hand. Where it has to be planned again that is done aside: for the game's own thread, which must not wait for it. */
        @Nullable
        City ready() {
            City c = city.get();
            if (c != null) return c;
            synchronized (this) {
                if (city.get() == null && again == null) {
                    again = new FutureTask<>(this::plan);
                    Util.backgroundExecutor().execute(this::city);
                }
            }
            return null;
        }

        /** What it is built of. */
        Palette palette() { return palette; }

        /** The trees that took root in its buildings, by the building, and those along its avenues, by the land they stand in. */
        private final Map<Integer, Optional<Growth.Tree>> rooted = new ConcurrentHashMap<>();
        private final Map<Growth, Optional<Growth.Tree>> planted = new ConcurrentHashMap<>();

        /** The kind of tree that came up in a building: one of those that grow in the land there; null for none. */
        @Nullable
        Growth.Tree tree(City c, int n, RegistryAccess all) {
            return rooted.computeIfAbsent(n, k -> {
                Lot l = c.lots.get(n);
                Lay lay = world.lay();
                return Optional.ofNullable(Growth.of(lay.biome(l.x0 + l.w / 2, l.z0 + l.d / 2), all).tree(Rand.unit(Rand.hash(c.seed, n, 0x77)), Growth.band(l.y - lay.sea())));
            }).orElse(null);
        }

        /** The kind of tree that was planted out of doors there. */
        @Nullable
        Growth.Tree planted(int x, int z, RegistryAccess all) {
            Lay lay = world.lay();
            return planted.computeIfAbsent(Growth.of(lay.biome(x, z), all), g -> Optional.ofNullable(g.planted(palette.fond(all.registryOrThrow(Registries.CONFIGURED_FEATURE)), all,
                    Rand.unit(found.seed, 0x7472, 0x6565), Growth.band((int) city().level(found.x, found.z) - lay.sea())))).orElse(null);
        }

        private volatile Optional<String> climber;

        /**
         * What climbs on its walls: the first of those that suit such a city which grows on a fair part of the land under it, so that one city has ivy and
         * another vines but none both; null for nothing.
         */
        @Nullable
        String climber(City c, RegistryAccess all) {
            Optional<String> k = climber;
            if (k == null) {
                Lay lay = world.lay();
                List<String> some = palette.dress.climbers();
                int[] n = new int[some.size()];
                int places = 0;
                for (int x = -c.radius; x <= c.radius; x += 32)
                    for (int z = -c.radius; z <= c.radius; z += 32) {
                        if (c.outside(c.cx + x, c.cz + z) > 0) continue;
                        places++;
                        Growth g = Growth.of(lay.biome(c.cx + x, c.cz + z), all);
                        for (int q = 0; q < n.length; q++) if (g.has(some.get(q))) n[q]++;
                    }
                k = Optional.empty();
                for (int q = n.length - 1; q >= 0; q--) if (4 * n[q] >= places) k = Optional.of(some.get(q));
                climber = k;
            }
            return k.orElse(null);
        }

        /** A building of it, block by block. */
        public Lot.Built building(City c, int n) {
            Building key = new Building(this, n);
            synchronized (BUILT) {
                Lot.Built b = BUILT.get(key);
                if (b != null) return b;
            }
            FutureTask<Lot.Built> mine = new FutureTask<>(() -> c.lots.get(n).build()), t = making.putIfAbsent(n, mine);
            if (t == null) {
                t = mine;
                mine.run();
            }
            try {
                Lot.Built b = t.get();
                keep(key, b);
                return b;
            } catch (Exception e) {
                throw new IllegalStateException("building " + n + " (" + c.lots.get(n).kind + ") of the city at " + found.x + " " + found.z, e.getCause());
            } finally {
                making.remove(n, t);
            }
        }

        /** The chunks its starts lie in: a lattice round the city's own, each answering for the land round it. */
        ChunkPos start(int a, int b) { return new ChunkPos((found.x >> 4) + a * TILE, (found.z >> 4) + b * TILE); }

        public BlockPos middle() { return new BlockPos(found.x, (int) city().level(found.x, found.z) + 1, found.z); }
    }

    // ================================================================================================ which world

    /** Called when the game works out where a generator puts its structures. */
    public static void bind(ChunkGenerator generator, RandomState noise, long seed, ChunkGeneratorStructureState state) {
        for (Holder<StructureSet> h : state.possibleStructureSets()) {
            if (!(h.value().placement() instanceof CityPlacement p)) continue;
            HolderSet<Biome> biomes = h.value().structures().get(0).structure().value().biomes();
            WORLDS.removeIf(w -> w.generator == generator);
            WORLDS.add(new World(seed, generator, noise, p, biomes));
            return;
        }
    }

    /** The world a generator makes; null where no city can stand in it. */
    @Nullable
    public static World world(ChunkGenerator generator, long seed) {
        for (World w : WORLDS) if (w.generator == generator && w.seed == seed) return w;
        return null;
    }

    /** The same by the noise it is made from. */
    @Nullable
    static World world(RandomState noise) {
        for (World w : WORLDS) if (w.noise == noise) return w;
        return null;
    }

    /** The first world with a seed and this placement: all the game tells when it is asked to locate a city. */
    @Nullable
    static World world(CityPlacement placement, long seed) {
        for (World w : WORLDS) if (w.placement == placement && w.seed == seed) return w;
        return null;
    }

    @Nullable
    public static World world(ServerLevel level) { return world(level.getChunkSource().getGenerator(), level.getSeed()); }

    /** The nearest city to a place, by its middle, among the cells some rings round it; null for none. */
    @Nullable
    public static BlockPos nearest(ChunkGenerator generator, long seed, BlockPos from, int rings) {
        World w = world(generator, seed);
        if (w == null) return null;
        int s = w.placement.spacing(), stop = rings;
        BlockPos best = null;
        for (int r = 0; r <= stop; r++)
            for (int i = -r; i <= r; i++)
                for (int k = -r; k <= r; k += Math.abs(i) == r ? 1 : 2 * r) {
                    Cell c = w.cell((from.getX() >> 4) + i * s, (from.getZ() >> 4) + k * s);
                    if (c.found == null) continue;
                    BlockPos p = new BlockPos(c.found.x, 0, c.found.z);
                    if (best == null || flat(from, p) < flat(from, best)) best = p;
                    // one in the next ring may still be nearer than one in a corner of this
                    stop = Math.min(stop, r + 1);
                }
        return best;
    }

    private static double flat(BlockPos a, BlockPos b) { return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ()); }

    /** The cell whose city has something to do in a chunk, to its ground or on it; null for none, or where the world is made without structures. */
    @Nullable
    public static Cell at(ServerLevel level, ChunkGenerator generator, ChunkPos chunk) {
        World w = world(generator, level.getSeed());
        if (w == null || !level.structureManager().shouldGenerateStructures()) return null;
        int x = chunk.getMinBlockX(), z = chunk.getMinBlockZ();
        Cell c = w.near(x + 8, z + 8, REACH);
        if (c == null) return null;
        City city = c.city();
        // the ground gives way to the land's over some thirty blocks outside the limits; the aqueduct and the ruins out there go on past that
        if (city.outside(x + 8, z + 8) < 60 || city.beyond(x - 1, z - 1, x + 16, z + 16)) return c;
        for (Lot l : city.lots) if (l.touches(x, z, x + 15, z + 15)) return c;
        return null;
    }

    /** Forgets every world: the server stopped. */
    public static void forget() {
        WORLDS.clear();
        DeepCities.forget();
        Growth.forget();
        synchronized (BUILT) {
            BUILT.clear();
            kept = 0;
        }
    }

    /** The lots that touch a square of land. */
    static List<Integer> lots(City c, int ax, int az, int bx, int bz) {
        List<Integer> l = new java.util.ArrayList<>();
        for (int n = 0; n < c.lots.size(); n++) if (c.lots.get(n).touches(ax, az, bx, bz)) l.add(n);
        return l;
    }
}
