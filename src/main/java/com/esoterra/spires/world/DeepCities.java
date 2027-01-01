package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import com.esoterra.spires.city.Deep;
import com.esoterra.spires.city.Gardens;
import com.esoterra.spires.city.Rand;
import com.esoterra.spires.city.Reaches;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import javax.annotation.Nullable;
import java.lang.ref.SoftReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.FutureTask;

/**
 * The cities in Esoterra: Depths' deep layers: the ancient cities of the Blue Reaches, which keep the game's portal and get a new city round it, and those of
 * the Deep Gardens. Each is one structure start with one piece of ours, planned whole when the first chunk of it is asked for. Any thread may ask.
 */
public final class DeepCities {
    private DeepCities() {}

    public enum Kind {
        REACHES("reaches"), GARDENS("gardens");

        final String land;

        Kind(String land) { this.land = land; }
    }

    /** What a city was planned from: its own seed, the place it is hung on, and how it is turned. */
    record Place(Kind kind, long seed, int x, int y, int z, int turn) {}

    /** Set on a thread while it builds a chunk's part of a city, for its structure start is built twice: once in its turn, when it does nothing yet. */
    static final ThreadLocal<Boolean> BUILDING = ThreadLocal.withInitial(() -> false);

    private static final Map<Place, SoftReference<Deep>> PLANS = new ConcurrentHashMap<>();
    /** The plans asked for last, held fast: where memory is short the others are let go between one chunk and the next. */
    private static final Deep[] LATEST = new Deep[2];
    private static volatile long asked;
    private static final Map<Place, FutureTask<Deep>> MAKING = new ConcurrentHashMap<>();
    private static final Map<Place, Palette> PALETTES = new ConcurrentHashMap<>();
    private static final Map<Place, Deep.Outline> OUTLINES = new ConcurrentHashMap<>();

    /** The plan of a city; null if there is something wrong with it, which the log tells. */
    @Nullable
    static Deep plan(Place p, ChunkGenerator generator) {
        SoftReference<Deep> had = PLANS.get(p);
        Deep c = had == null ? null : had.get();
        if (c != null) {
            hold(c);
            return c;
        }
        FutureTask<Deep> mine = new FutureTask<>(() -> {
            long t = System.nanoTime();
            Deep.Hollow land = DepthsCaves.hollow(generator);
            if (land == null) land = (x, y, z) -> true;
            Deep made = p.kind == Kind.GARDENS ? new Gardens(p.seed, p.x, p.y, p.z, land) : new Reaches(p.seed, p.x, p.y, p.z, p.turn, land);
            PLANS.put(p, new SoftReference<>(made));
            hold(made);
            Spires.LOGGER.debug("{} at {} {} {} planned in {} ms", p.kind, p.x, p.y, p.z, (System.nanoTime() - t) / 1000000);
            return made;
        }), t = MAKING.putIfAbsent(p, mine);
        if (t == null) t = mine;
        try {
            return Aside.done(t);
        } catch (Exception e) {
            Spires.LOGGER.error("The city at {} {} {} could not be planned", p.x, p.y, p.z, e.getCause() == null ? e : e.getCause());
            return null;
        } finally {
            MAKING.remove(p, t);
        }
    }

    private static void hold(Deep c) {
        asked = System.nanoTime();
        if (LATEST[0] == c) return;
        synchronized (LATEST) {
            LATEST[1] = LATEST[0];
            LATEST[0] = c;
        }
    }

    /** Lets go of plans nobody has asked for in the last minutes: their chunks are made. To be called now and then. */
    static void rest() {
        if (LATEST[0] == null || System.nanoTime() - asked < 180_000_000_000L) return;
        synchronized (LATEST) {
            LATEST[0] = LATEST[1] = null;
        }
    }

    static Palette palette(Place p) { return PALETTES.computeIfAbsent(p, k -> new Palette(Lands.dress(p.kind.land, p.seed))); }

    /** How far a city reaches; no need to plan it for that. */
    static Deep.Outline outline(Place p) {
        return OUTLINES.computeIfAbsent(p, k -> k.kind == Kind.GARDENS ? Gardens.outline(k.seed, k.x, k.y, k.z) : Reaches.outline(k.seed, k.x, k.y, k.z, k.turn));
    }

    /** Forgets everything: the server stopped. */
    static void forget() {
        PLANS.clear();
        synchronized (LATEST) {
            LATEST[0] = LATEST[1] = null;
        }
        PALETTES.clear();
        OUTLINES.clear();
        IN_CHUNKS.clear();
    }

    // ================================================================================================ the ancient cities

    /** The element of an ancient city's heart: the piece with the portal. */
    private static final String HEART = "ancient_city/city_center/city_center";
    /** Where the middle of the portal's frame lies in that piece. */
    private static final int IN_X = 13, IN_Z = 20;

    /**
     * An ancient city that is about to begin in one of the deep layers begins with ours instead: of the game's pieces only the one with the portal is kept, as
     * it is, turned so that its front looks out into the open.
     */
    public static StructureStart ancient(Structure s, StructureStart start, RegistryAccess registries, ChunkGenerator generator, StructureTemplateManager templates, long worldSeed) {
        if (!start.isValid() || !DepthsCaves.under(generator) || !registries.registryOrThrow(Registries.STRUCTURE).getResourceKey(s).filter(BuiltinStructures.ANCIENT_CITY::equals).isPresent()) return start;
        PoolElementStructurePiece heart = null;
        for (StructurePiece p : start.getPieces()) if (p instanceof PoolElementStructurePiece q && q.getElement().toString().contains(HEART)) heart = q;
        // somebody else's ancient city
        if (heart == null) return start;
        BlockPos at = heart.getPosition(), in = StructureTemplate.transform(new BlockPos(IN_X, 0, IN_Z), net.minecraft.world.level.block.Mirror.NONE, heart.getRotation(), BlockPos.ZERO);
        int x = at.getX() + in.getX(), y = at.getY(), z = at.getZ() + in.getZ();
        long seed = Rand.hash(worldSeed, start.getChunkPos().x, start.getChunkPos().z);
        Deep.Hollow land = DepthsCaves.hollow(generator);
        int turn = land == null ? 0 : Reaches.facing(seed, x, y, z, land);
        Rotation r = Rotation.values()[turn];
        BlockPos out = StructureTemplate.transform(new BlockPos(IN_X, 0, IN_Z), net.minecraft.world.level.block.Mirror.NONE, r, BlockPos.ZERO), corner = new BlockPos(x - out.getX(), y, z - out.getZ());
        PoolElementStructurePiece turned = new PoolElementStructurePiece(templates, heart.getElement(), corner, heart.getGroundLevelDelta(), r, heart.getElement().getBoundingBox(templates, corner, r));
        Place p = new Place(Kind.REACHES, seed, x, y, z, turn);
        return new StructureStart(s, start.getChunkPos(), start.getReferences(), new PiecesContainer(List.of(new DeepPiece(p, Reaches.box(x, y, z, turn, BoundingBox::new)), turned)));
    }

    // ================================================================================================ the cities of the Deep Gardens

    /** How far a city's middle keeps from every way down, and how far it may lie off the place it was given to keep that. */
    private static final int ROOM = 104, ASIDE = 28;

    /** The city of the Deep Gardens that begins in a chunk, or null if there is no room for it there. */
    @Nullable
    static Place gardens(long worldSeed, ChunkPos at, ChunkGenerator generator) {
        Integer floor = DepthsCaves.floor(generator);
        if (floor == null) return null;
        List<double[]> ways = DepthsCaves.ways(at.getMiddleBlockX(), at.getMiddleBlockZ(), ROOM + 2 * ASIDE);
        int x = 0, z = 0;
        double most = 0;
        for (int i : new int[]{0, -1, 1}) for (int k : new int[]{0, -1, 1}) {
            int px = at.getMiddleBlockX() + i * ASIDE, pz = at.getMiddleBlockZ() + k * ASIDE;
            double room = ROOM + 30;
            for (double[] w : ways) room = Math.min(room, Math.hypot(w[0] - px, w[1] - pz));
            if (room > most) {
                most = room;
                x = px;
                z = pz;
            }
        }
        return most < ROOM ? null : new Place(Kind.GARDENS, Rand.hash(worldSeed ^ 0x6761726465L, at.x, at.z), x, floor + 10, z, 0);
    }

    // ================================================================================================ building

    /** Builds what a chunk holds of the cities below, after everything else in it is done: their drawings say of every block what it is, so nothing grows through them. */
    public static void build(WorldGenLevel level, ChunkAccess chunk, StructureManager structures, ChunkGenerator generator) {
        if (chunk.getAllReferences().isEmpty()) return;
        ChunkPos at = chunk.getPos();
        for (StructureStart s : structures.startsForStructure(at, k -> true)) {
            boolean ours = false;
            for (StructurePiece p : s.getPieces()) ours |= p instanceof DeepPiece;
            if (!ours) continue;
            WorldgenRandom r = new WorldgenRandom(new LegacyRandomSource(level.getSeed()));
            r.setLargeFeatureSeed(level.getSeed(), at.x, at.z);
            BUILDING.set(true);
            try {
                s.placeInChunk(level, structures, generator, r, new BoundingBox(at.getMinBlockX(), level.getMinBuildHeight() + 1, at.getMinBlockZ(), at.getMaxBlockX(), level.getMaxBuildHeight() - 1, at.getMaxBlockZ()), at);
            } finally {
                BUILDING.set(false);
            }
        }
    }

    /** The cities below that have a part in a chunk. */
    private static List<Place> places(ChunkAccess chunk, java.util.function.Function<ChunkPos, ChunkAccess> starts) {
        if (chunk.getAllReferences().isEmpty()) return List.of();
        List<Place> l = new ArrayList<>();
        for (Map.Entry<Structure, LongSet> e : chunk.getAllReferences().entrySet()) for (long ref : e.getValue()) {
            ChunkAccess c = starts.apply(new ChunkPos(ref));
            StructureStart start = c == null ? null : c.getStartForStructure(e.getKey());
            if (start != null) for (StructurePiece p : start.getPieces()) if (p instanceof DeepPiece d) l.add(d.place);
        }
        return l;
    }

    /** The cities below that a chunk was last found to hold a part of, on this thread. */
    private record Seen(ChunkAccess chunk, List<Place> places) {}

    private static final ThreadLocal<Seen> SEEN = new ThreadLocal<>();

    /**
     * Whether a place lies in one of the cities below, or closer to one than {@code out} blocks: for what is set down while the chunks round it are made, which
     * may reach into a chunk that is done already.
     */
    static boolean holds(WorldGenLevel level, ChunkGenerator generator, BlockPos at, int out) {
        if (at.getY() >= TOP || !DepthsCaves.under(generator)) return false;
        ChunkAccess chunk = level.getChunk(at);
        Seen s = SEEN.get();
        if (s == null || s.chunk != chunk) SEEN.set(s = new Seen(chunk, places(chunk, c -> level.hasChunk(c.x, c.z) ? level.getChunk(c.x, c.z, ChunkStatus.STRUCTURE_STARTS) : null)));
        for (Place p : s.places) if (outline(p).within(at.getX(), at.getY(), at.getZ(), out)) return true;
        return false;
    }

    /** What is known of the chunks of a finished world: the cities below in each that anybody asked about lately. */
    private static final Map<ServerLevel, Long2ObjectMap<List<Place>>> IN_CHUNKS = new WeakHashMap<>();

    /** The city below that a place in a finished world lies in, or no farther than some blocks outside of; only for the server's own thread. */
    @Nullable
    static Place at(ServerLevel level, double x, double y, double z, int out) {
        if (y >= TOP || !DepthsCaves.under(level.getChunkSource().getGenerator()) || !level.getServer().isSameThread()) return null;
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        Long2ObjectMap<List<Place>> known = IN_CHUNKS.computeIfAbsent(level, k -> new Long2ObjectOpenHashMap<>());
        long key = ChunkPos.asLong(bx >> 4, bz >> 4);
        List<Place> l = known.get(key);
        if (l == null) {
            ChunkAccess chunk = level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
            if (chunk == null) return null;
            if (known.size() > 4000) known.clear();
            known.put(key, l = places(chunk, c -> level.getChunk(c.x, c.z, ChunkStatus.STRUCTURE_STARTS)));
        }
        for (Place p : l) if (outline(p).within(bx, by, bz, out)) return p;
        return null;
    }

    /** Over this row there are none of them. */
    private static final int TOP = -64;
}
