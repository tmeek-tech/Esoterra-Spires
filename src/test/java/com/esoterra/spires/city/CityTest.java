package com.esoterra.spires.city;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

/** Plans cities on made-up land and holds them to what must always be so. */
class CityTest {
    /** Low hills with a sea to one side. */
    private static final Land HILLS = new Land() {
        private final Noise n = new Noise(99);

        @Override
        public int ground(int x, int z) { return (int) (84 + 14 * n.rough(x / 210.0, z / 210.0) - Math.max(0, x - 380) * 0.2); }

        @Override
        public int sea() { return 63; }

        @Override
        public boolean allowed(int x, int z) { return true; }
    };
    private static final Land SEA = new Land() {
        @Override
        public int ground(int x, int z) { return 40; }

        @Override
        public int sea() { return 63; }

        @Override
        public boolean allowed(int x, int z) { return true; }
    };

    private static City city(long seed) { return city(seed, Veil.GREEN); }

    private static City city(long seed, Veil veil) {
        for (Site s : Site.find(seed, 340, 340, 600, 150, 6, HILLS)) {
            City c = City.plan(seed, s.x, s.z, s.size, veil.buries() ? 0.08 : 0.6, veil, HILLS);
            if (c != null) return c;
        }
        return fail("no room for a city on open hills, seed " + seed);
    }

    private static boolean home(Lot l) { return l.kind == Lot.Kind.HOUSE || l.kind == Lot.Kind.PALACE; }

    private static int pad(Lot l) { return l.kind == Lot.Kind.HOUSE ? l.house.pad() : 3; }

    @Test
    void theSameSeedMakesTheSameCity() {
        City a = city(5), b = city(5);
        assertEquals(a.lots.size(), b.lots.size());
        for (int i = 0; i < a.lots.size(); i++) {
            Lot p = a.lots.get(i), q = b.lots.get(i);
            assertTrue(p.kind == q.kind && p.x0 == q.x0 && p.z0 == q.z0 && p.y == q.y && p.seed == q.seed && p.turn == q.turn && p.tint == q.tint, "lot " + i);
        }
        for (int x = a.cx - 250; x < a.cx + 250; x += 7) for (int z = a.cz - 250; z < a.cz + 250; z += 7) {
            assertEquals(a.use(x, z), b.use(x, z));
            assertEquals(a.level(x, z), b.level(x, z));
        }
        for (int k = 0; k < a.lots.size(); k += 37) assertArrayEquals(a.lots.get(k).build().v.a, b.lots.get(k).build().v.a);
    }

    @Test
    void everyDrawingFitsItsLot() {
        for (Lot l : city(8).lots) {
            Lot.Built b = l.build();
            assertEquals(l.w, b.v.w, l.kind + " across x");
            assertEquals(l.d, b.v.d, l.kind + " across z");
        }
    }

    @Test
    void noTwoHousesShareGround() {
        for (long s = 1; s < 9; s++) {
            Map<Long, Lot> at = new HashMap<>();
            for (Lot l : city(s).lots) {
                if (!home(l)) continue;
                int p = pad(l);
                for (int x = l.x0 + p; x < l.x0 + l.w - p; x++) for (int z = l.z0 + p; z < l.z0 + l.d - p; z++) assertNull(at.put((long) x << 32 | z & 0xffffffffL, l), "at " + x + " " + z + ", seed " + s);
            }
        }
    }

    /** What the quarters are for: houses wall to wall, with next to nothing left between them. */
    @Test
    void housesStandWallToWall() {
        for (long s = 1; s < 6; s++) {
            City c = city(s);
            int built = 0, bare = 0;
            for (int x = c.cx - c.radius; x < c.cx + c.radius; x++) for (int z = c.cz - c.radius; z < c.cz + c.radius; z++) {
                byte u = c.use(x, z);
                if (c.outside(x, z) > -14) continue;
                if (u == City.FLOOR) built++;
                if (u == City.YARD) bare++;
            }
            assertTrue(bare < 0.22 * built, "seed " + s + ": " + bare + " columns lie bare beside " + built + " built on");
            int homes = 0, touching = 0;
            for (Lot l : c.lots) {
                if (l.kind != Lot.Kind.HOUSE) continue;
                homes++;
                int n = 0;
                for (short[] side : l.house.cover) for (short h : side) if (h > 3) n++;
                if (n > 4) touching++;
            }
            assertTrue(homes > 350, "seed " + s + ": " + homes + " houses");
            assertTrue(touching > 0.93 * homes, "seed " + s + ": only " + touching + " of " + homes + " houses lean on another");
        }
    }

    @Test
    void oneCanWalkToEveryStreet() {
        for (long s = 1; s < 5; s++) {
            City c = city(s);
            int n = 2 * c.radius, x0 = c.cx - c.radius, z0 = c.cz - c.radius, streets = 0, reached = 0;
            boolean[][] seen = new boolean[n][n];
            ArrayDeque<int[]> open = new ArrayDeque<>();
            for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) if (City.trodden(c.use(x0 + x, z0 + z))) {
                streets++;
                if (open.isEmpty() && c.use(x0 + x, z0 + z) == City.AVENUE) {
                    open.add(new int[]{x, z});
                    seen[x][z] = true;
                }
            }
            while (!open.isEmpty()) {
                int[] p = open.poll();
                if (City.trodden(c.use(x0 + p[0], z0 + p[1]))) reached++;
                for (int q = 0; q < 4; q++) {
                    int x = p[0] + Part.DX[q], z = p[1] + Part.DZ[q];
                    if (x < 0 || z < 0 || x >= n || z >= n || seen[x][z]) continue;
                    byte u = c.use(x0 + x, z0 + z);
                    if (!City.trodden(u) && u != City.STAIR && u != City.TERRACE || Math.abs(c.level(x0 + x, z0 + z) - c.level(x0 + p[0], z0 + p[1])) > 1.3) continue;
                    seen[x][z] = true;
                    open.add(new int[]{x, z});
                }
            }
            assertTrue(reached > 0.96 * streets, "seed " + s + ": " + reached + " of " + streets + " columns of street");
        }
    }

    @Test
    void aSpanRestsInTheWallsOfTwoHouses() {
        City c = city(6);
        int n = 0;
        for (Lot l : c.lots) {
            if (l.kind != Lot.Kind.SPAN) continue;
            n++;
            boolean x = l.turn == 0;
            int mid = x ? l.z0 + l.d / 2 : l.x0 + l.w / 2;
            for (int e = 0; e < 2; e++) {
                int px = x ? e == 0 ? l.x0 : l.x0 + l.w - 1 : mid, pz = x ? mid : e == 0 ? l.z0 : l.z0 + l.d - 1;
                assertEquals(City.FLOOR, c.use(px, pz), "span at " + l.x0 + " " + l.z0);
            }
        }
        assertTrue(n > 15, n + " spans");
    }

    @Test
    void noTimberIsLeftInAnyBuilding() {
        for (Lot l : city(3).lots) {
            Vox v = l.kind == Lot.Kind.HOUSE ? Houses.draw(new Rand(l.seed), l.house) : Lot.draw(l.kind, new Rand(l.seed), l.a, l.b, l.c, l.thing);
            for (int c : v.a) assertNotEquals(Part.LOG, Part.part(c), "wood in a " + l.kind);
        }
    }

    @Test
    void theDesertLiesOverItsCities() {
        City c = city(7, Veil.SAND);
        double deep = 0;
        int streets = 0, bare = 0;
        for (int x = c.cx - c.radius; x < c.cx + c.radius; x += 3) for (int z = c.cz - c.radius; z < c.cz + c.radius; z += 3) {
            if (!City.trodden(c.use(x, z))) continue;
            double d = c.mantle.top(x, z) - c.level(x, z);
            streets++;
            deep += d;
            if (d < 1) bare++;
        }
        assertTrue(deep / streets > 4, "only " + deep / streets + " deep");
        assertTrue(bare < 0.1 * streets);
        assertEquals(-9999, city(7).mantle.top(c.cx + 90, c.cz + 40));
    }

    // ------------------------------------------------------------------------------------------------ the land under it

    /** The hills, half of them a dune sea and half of them green: sand to the west of a line, moss and damp to the east of it. */
    private static Land halved(int line) { return hills((x, z) -> x < line ? new Land.Cover(0.05, 1, 0, false) : new Land.Cover(0.8, 0, 1, false), (x, z) -> 0); }

    private static Land hills(BiFunction<Integer, Integer, Land.Cover> cover, BiFunction<Integer, Integer, Integer> kind) {
        return new Land() {
            @Override
            public int ground(int x, int z) { return HILLS.ground(x, z); }

            @Override
            public int sea() { return HILLS.sea(); }

            @Override
            public Cover cover(int x, int z) { return cover.apply(x, z); }

            @Override
            public int kind(int x, int z) { return kind.apply(x, z); }

            @Override
            public double[] wind() { return new double[]{0.6, 0.8}; }
        };
    }

    private static City between(long seed) {
        Land land = halved(city(seed).cx);
        for (Site s : Site.find(seed, 340, 340, 600, 150, 6, HILLS)) {
            City c = City.plan(seed, s.x, s.z, s.size, 0.4, Veil.SAND, land);
            if (c != null) return c;
        }
        return fail("no room, seed " + seed);
    }

    /** Takes the blocks of a square of a city, on land that is whole up to its top block. */
    private static final class Pad implements Paint.Sink {
        final int x0, z0, n;
        final Map<Long, Integer> at = new HashMap<>();
        final City c;

        Pad(City c, int x0, int z0, int n) {
            this.c = c;
            this.x0 = x0;
            this.z0 = z0;
            this.n = n;
        }

        static long key(int x, int y, int z) { return (x + 40000L) * 100000 * 1000 + (z + 40000L) * 1000 + y; }

        int land(int x, int z) { return (int) Math.floor(c.land(x, z) + 0.5); }

        /** How high its sand lies at a column under the open sky; NaN where there is none on top. */
        double top(int x, int z) {
            for (int y = land(x, z) + 30; y > land(x, z) - 10; y--) {
                int code = get(x, y, z);
                if (Part.open(code)) continue;
                return Part.part(code) == Part.DRIFT ? y - 1 + Math.min(8, Part.arg(code)) / 8.0 : Double.NaN;
            }
            return Double.NaN;
        }

        int get(int x, int y, int z) { return at.getOrDefault(key(x, y, z), y <= land(x, z) ? Part.of(Part.EARTH) : 0); }

        boolean mine(int x, int z) { return x >= x0 && z >= z0 && x < x0 + n && z < z0 + n; }

        @Override
        public void set(int x, int y, int z, int code) { if (mine(x, z)) at.put(key(x, y, z), code); }

        @Override
        public boolean open(int x, int y, int z) { return !mine(x, z) || Part.open(get(x, y, z)) || Part.grown(get(x, y, z)); }

        @Override
        public boolean wet(int x, int y, int z) { return mine(x, z) && Part.part(get(x, y, z)) == Part.WATER; }

        @Override
        public boolean firm(int x, int y, int z) { return mine(x, z) && !open(x, y, z) && !wet(x, y, z) && Part.kind(get(x, y, z)) == Part.OCT && (Part.arg(get(x, y, z)) & 0xF0) == 0xF0; }

        /** As the game does it, a chunk at a time; without the buildings if one likes. */
        Pad lay(boolean built) {
            for (int x = x0; x < x0 + n; x++) for (int z = z0; z < z0 + n; z++) Paint.ground(c, x, z, land(x, z), this);
            int top = 0;
            if (built) for (Lot l : c.lots) if (l.x0 - Age.MARGIN < x0 + n && l.z0 - Age.MARGIN < z0 + n && l.x0 + l.w + Age.MARGIN > x0 && l.z0 + l.d + Age.MARGIN > z0) {
                Lot.Built b = l.build();
                top = Math.max(top, b.hi() + 1);
                for (int x = x0; x < x0 + n; x++) for (int z = z0; z < z0 + n; z++) if (b.near(x, z)) Paint.building(c, b, x, z, land(x, z), this);
            }
            for (int x = x0; x < x0 + n; x++) for (int z = z0; z < z0 + n; z++) Paint.veil(c, x, z, land(x, z), Math.max(top, land(x, z) + 15), this);
            return this;
        }
    }

    /** Desert on one side of a city and meadow on the other: nothing grows on the walls in the one, and no dune lies in the other. */
    @Test
    void eachPartOfACityHasWhatTheLandThereHas() {
        City c = between(7);
        int sand = 0, moss = 0;
        for (int q = -3; q <= 3; q++) {
            Pad west = new Pad(c, c.cx - 100, c.cz + q * 48, 16).lay(true), east = new Pad(c, c.cx + 84, c.cz + q * 48, 16).lay(true);
            for (int code : west.at.values()) {
                assertNotEquals(Part.MOSS, Part.part(code), "moss in the desert");
                assertFalse(Part.stone(code) && Part.wear(code) == Part.MOSSY, "mossy stones in the desert");
                assertNotEquals(Part.IVY, Part.part(code), "ivy in the desert");
                assertNotEquals(Part.TRAIL, Part.part(code), "roots hanging in the desert");
                if (Part.part(code) == Part.DRIFT) sand++;
            }
            for (int code : east.at.values()) {
                assertNotEquals(Part.DRIFT, Part.part(code), "a dune in the meadow");
                if (Part.part(code) == Part.MOSS || Part.stone(code) && Part.wear(code) == Part.MOSSY) moss++;
            }
        }
        assertTrue(sand > 4000, sand + " blocks of sand");
        assertTrue(moss > 1000, moss + " mossy stones");
    }

    /** Sand lies by eighths of a block, with no step one would have to jump up but where a wall or a building holds it, and thins out to nothing outside the walls. */
    @Test
    void sandLiesInFineLayers() {
        City c = city(7, Veil.SAND);
        int steep = 0, all = 0;
        int[] seen = new int[8];
        for (int q = 0; q < 6; q++) {
            Pad p = new Pad(c, c.cx - 40 + 23 * q, c.cz + 90, 24).lay(false);
            for (int x = p.x0; x < p.x0 + p.n - 1; x++) for (int z = p.z0; z < p.z0 + p.n; z++) {
                double a = p.top(x, z), b = p.top(x + 1, z);
                if (Double.isNaN(a) || Double.isNaN(b)) continue;
                all++;
                seen[(int) Math.round(a * 8) & 7]++;
                if (Math.abs(a - b) > 1 && c.use(x, z) == c.use(x + 1, z) && Math.abs(c.level(x, z) - c.level(x + 1, z)) < 0.5) steep++;
            }
        }
        assertTrue(all > 2000, all + " places");
        assertTrue(steep < 0.03 * all, steep + " of " + all + " steps are steep");
        for (int e = 0; e < 8; e++) assertTrue(seen[e] > 0.04 * all, "too few " + e + " eighths");
        int ends = 0;
        for (int q = 0; q < 360; q++) {
            double a = Math.toRadians(q), far = c.edge(a) + Mantle.RIM + Mantle.RAGGED + 1;
            assertEquals(0, c.mantle.sand(c.cx + Math.cos(a) * far, c.cz + Math.sin(a) * far), 1e-9);
            if (c.mantle.sand(c.cx + Math.cos(a) * (c.edge(a) + 20), c.cz + Math.sin(a) * (c.edge(a) + 20)) < 0.06) ends++;
        }
        assertTrue(ends > 20 && ends < 200, "it ends along a line: " + ends);
    }

    /** A city stands in one kind of land and its walls stop where another begins, but for a strip as narrow as a river's banks. */
    @Test
    void aCityKeepsToItsOwnLand() {
        for (int broad : new int[]{24, 2000}) {
            Land land = hills((x, z) -> new Land.Cover(0.4, 0, 0, false), (x, z) -> x > 760 && x < 760 + broad ? 2 : 1);
            int n = 0;
            for (Site s : Site.find(3, 340, 340, 600, 150, 10, land)) {
                City c = City.plan(3, s.x, s.z, s.size, 0.4, Veil.GREEN, land);
                if (c == null) continue;
                n++;
                int in = 0, other = 0;
                for (int x = c.cx - c.radius; x < c.cx + c.radius; x += 4) for (int z = c.cz - c.radius; z < c.cz + c.radius; z += 4) {
                    if (c.outside(x, z) > 0) continue;
                    in++;
                    if (land.kind(x, z) != land.kind(c.cx, c.cz)) other++;
                }
                if (broad > 100) assertTrue(other < 0.03 * in, other + " of " + in + " in another land");
            }
            assertTrue(n > 0, "no city beside a land " + broad + " wide");
        }
        // squares of two lands, none of them large enough
        assertTrue(Site.find(3, 340, 340, 600, 150, 10, hills((x, z) -> new Land.Cover(0.4, 0, 0, false), (x, z) -> 1 + (Math.floorDiv(x, 90) + Math.floorDiv(z, 90) & 1))).isEmpty());
    }

    @Test
    void treesOfTheLandStandWhereThereIsLight() {
        City c = city(5);
        int[] n = new int[16], all = new int[16];
        for (int x = c.cx - c.radius; x < c.cx + c.radius; x++) for (int z = c.cz - c.radius; z < c.cz + c.radius; z++) {
            byte u = c.use(x, z);
            all[u]++;
            if (!c.roots(x, z, false)) continue;
            n[u]++;
            for (int q = 0; q < 4; q++) assertNotEquals(City.FLOOR, c.use(x + Part.DX[q], z + Part.DZ[q]), "a tree at a house's wall");
        }
        for (byte u : new byte[]{City.FLOOR, City.AVENUE, City.STAIR, City.TERRACE, City.POOL}) assertEquals(0, n[u], "use " + u);
        assertTrue(n[City.YARD] > 0 && n[City.WILD] > 0.5 * all[City.WILD]);
        assertTrue(n[City.STREET] < 0.1 * all[City.STREET]);
    }

    private static final List<String> ON_LAND = List.of("woodland", "cherry", "cold", "wetland", "jungle", "savanna", "desert", "badlands");

    @Test
    void whatTheLandDoesNotHaveIsNotInTheCity() throws IOException {
        Map<String, Map<String, ?>> lands = files("lands"), stones = files("stones");
        for (String n : ON_LAND) {
            Dress d = new Dress(n, lands.get(n), stones, b -> true, 4);
            for (int code : new int[]{Part.of(Part.IVY, Part.FACES, 1), Part.of(Part.TRAIL, Part.PLANT, 0), Part.of(Part.LILY, Part.PLANT, 0), Part.of(Part.TUFT, Part.PLANT, 0)})
                assertEquals(Dress.LEAVE, d.form(code, 5, 80, 5, b -> false), n);
            assertEquals(List.of("immersive_weathering:ivy", "minecraft:vine"), d.climbers().stream().sorted().toList(), n);
            assertEquals(Dress.TURF, d.form(Part.of(Part.SOIL), 5, 80, 5, b -> true));
            assertEquals(Dress.FLOWER, d.form(Part.of(Part.BLOOM, Part.PLANT, 0), 5, 80, 5, b -> true));
        }
    }

    /** One kind of climber on all of a city's walls, whichever of the two it is. */
    @Test
    void ivyAndVinesDoNotMix() throws IOException {
        Map<String, Map<String, ?>> lands = files("lands"), stones = files("stones");
        for (String n : ON_LAND) {
            Dress d = new Dress(n, lands.get(n), stones, b -> true, 4);
            for (String only : List.of("immersive_weathering:ivy", "minecraft:vine")) for (int k = 0; k < 400; k++) {
                String s = d.forms().get(d.form(Part.of(Part.IVY, Part.FACES, 1), k * 3, 80 + k % 40, -k * 7, b -> b.equals(only)));
                assertTrue(s.startsWith(only + "[") && s.contains("east=true"), n + ": " + s);
            }
        }
    }

    /** A desert's sand is of one colour, by layers where another mod has such, by halves where it has not. */
    @Test
    void sandIsTheLandsOwn() throws IOException {
        Map<String, Map<String, ?>> lands = files("lands"), stones = files("stones");
        for (String n : List.of("desert", "badlands")) {
            String sand = n.equals("desert") ? "sand" : "red_sand";
            Dress all = new Dress(n, lands.get(n), stones, b -> true, 4), slabs = new Dress(n, lands.get(n), stones, b -> !b.startsWith("immersive_weathering:"), 4), bare = new Dress(n, lands.get(n), stones, b -> b.startsWith("minecraft:"), 4);
            for (Dress d : List.of(all, slabs, bare)) assertEquals("minecraft:" + sand, d.forms().get(d.form(Part.of(Part.DRIFT), 5, 80, 5, b -> true)));
            assertEquals("immersive_weathering:" + sand + "_layer_block[layers=3]", all.forms().get(all.form(Part.of(Part.DRIFT, Part.LAYER, 3), 5, 80, 5, b -> true)));
            assertEquals("terrain_slabs:" + sand + "_slab[type=bottom]", slabs.forms().get(slabs.form(Part.of(Part.DRIFT, Part.LAYER, 5), 5, 80, 5, b -> true)));
            assertEquals(Dress.LEAVE, bare.form(Part.of(Part.DRIFT, Part.LAYER, 5), 5, 80, 5, b -> true));
        }
    }

    @Test
    void noCityStandsInTheSea() { assertTrue(Site.find(1, 0, 0, 900, 150, 6, SEA).isEmpty()); }

    @Test
    void theLandRunsOnUntouchedPastTheCity() {
        City c = city(2);
        for (int q = 0; q < 64; q++) {
            double a = q * Math.PI / 32, r = c.edge(a) + 40;
            assertEquals(0, c.hold((int) (c.cx + Math.cos(a) * r), (int) (c.cz + Math.sin(a) * r)), 1e-9);
        }
    }

    // ------------------------------------------------------------------------------------------------ the lands' files

    @SuppressWarnings("unchecked")
    static Map<String, Map<String, ?>> files(String folder) throws IOException {
        Map<String, Map<String, ?>> m = new HashMap<>();
        try (DirectoryStream<Path> d = Files.newDirectoryStream(Path.of("src/main/resources/data/esoterra_spires/esoterra_spires", folder), "*.json")) {
            for (Path p : d) m.put(p.getFileName().toString().replace(".json", ""), new Gson().fromJson(Files.readString(p), Map.class));
        }
        return m;
    }

    /** The other mods may all be missing: a city is built of the game's own blocks then. And nothing in one is of this mod's making. */
    @Test
    void everyLandHasItsBlocks() throws IOException {
        Map<String, Map<String, ?>> lands = files("lands"), stones = files("stones");
        for (String n : ON_LAND) {
            assertTrue(lands.containsKey(n), n);
            for (long seed = 1; seed < 6; seed++) {
                Dress all = new Dress(n, lands.get(n), stones, b -> true, seed), bare = new Dress(n, lands.get(n), stones, b -> b.startsWith("minecraft:"), seed);
                for (String f : all.forms()) assertFalse(f.startsWith("esoterra_spires:"), f);
                for (String f : bare.forms()) assertTrue(f.startsWith("minecraft:"), f);
                for (Dress d : List.of(all, bare)) for (int part = Part.WALL; part <= Part.STATUE; part++) {
                    if (part == Part.WATER || part >= Part.LEAF && part <= Part.BLOOM || part == Part.SOIL || part == Part.MOSS || part == Part.GRAVEL) continue;
                    for (int tint = 0; tint < 9; tint++) for (int wear = 0; wear < 4; wear++)
                        assertTrue(d.form(Part.tinted(Part.worn(Part.of(part), wear), tint), 3, 70, 9, b -> true) > 0, n + ": no block for part " + part);
                }
            }
        }
    }
}
