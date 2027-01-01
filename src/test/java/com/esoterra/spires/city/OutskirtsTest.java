package com.esoterra.spires.city;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** What lies outside the walls, on made-up land: pieces of an older wall, old roads, and the ruins of those who lived there. */
class OutskirtsTest {
    /** Low hills that run down into a sea in the east, a cliff in the north and a lone rock here and there. */
    private static final Land COAST = new Land() {
        private final Noise n = new Noise(99), rocks = new Noise(7);

        @Override
        public int ground(int x, int z) {
            double h = 84 + 14 * n.rough(x / 210.0, z / 210.0) - Math.max(0, x - 760) * 0.2;
            if (z < 250) h += 40;
            if (rocks.rough(x / 26.0, z / 26.0) > 0.62) h += 30;
            return (int) h;
        }

        @Override
        public int sea() { return 63; }
    };
    private static final Land HILLS = new Land() {
        private final Noise n = new Noise(99);

        @Override
        public int ground(int x, int z) { return (int) (84 + 14 * n.rough(x / 210.0, z / 210.0)); }

        @Override
        public int sea() { return 63; }
    };

    private static City city(long seed, Veil veil, Land land) {
        for (Site s : Site.find(seed, 340, 340, 600, 150, 6, land)) {
            City c = City.plan(seed, s.x, s.z, s.size, veil.buries() ? 0.08 : 0.6, veil, land);
            if (c != null) return c;
        }
        return fail("no room for a city, seed " + seed);
    }

    private static int what(City c, int x, int z) { return c.outskirts().at(x, z) & Outskirts.WHAT; }

    /** They are planned last and by chances of their own, so that the city within the walls is the same as it ever was. */
    @Test
    void theCityComesFirst() {
        City a = city(5, Veil.GREEN, HILLS), b = city(5, Veil.GREEN, HILLS);
        boolean outside = false;
        int n = 0;
        for (int i = 0; i < a.lots.size(); i++) {
            Lot p = a.lots.get(i), q = b.lots.get(i);
            assertTrue(p.kind == q.kind && p.x0 == q.x0 && p.z0 == q.z0 && p.y == q.y && p.seed == q.seed && p.turn == q.turn && p.tint == q.tint && p.a == q.a && p.b == q.b && p.outer == q.outer, "lot " + i);
            if (outside) assertTrue(p.outer, "a building of the city after a ruin outside it");
            outside |= p.outer;
            if (p.outer) n++;
            if (p.outer && i % 9 == 0) {
                Lot.Built s = p.build(), t = q.build();
                assertArrayEquals(s.v.a, t.v.a);
                assertArrayEquals(s.heap, t.heap);
            }
        }
        assertEquals(n, a.outskirts().lots());
        assertTrue(n > 90 && n < 320, n + " ruins");
        for (int x = a.cx - 340; x <= a.cx + 340; x++) for (int z = a.cz - 340; z <= a.cz + 340; z++) {
            assertEquals(a.outskirts().at(x, z), b.outskirts().at(x, z));
            assertEquals(a.outskirts().up(x, z), b.outskirts().up(x, z));
        }
    }

    /** Every shape in every size it may have, from every draw of the dice: no larger and no smaller than the ground it is given. */
    @Test
    void everyDrawingFitsItsGround() {
        Rand r = new Rand(4);
        for (Remains.Shape s : Remains.Shape.values()) for (int k = 0; k < 60; k++) {
            int[] m = s == Remains.Shape.OUTGATE ? new int[]{3 + k % 2, 0} : Remains.measures(s, r), n = Remains.size(s, m[0], m[1]);
            Remains.Two t = Remains.draw(r.fork(k), s, m[0], m[1]);
            for (Vox v : new Vox[]{t.stands(), t.lies()}) assertTrue(v.w == n[0] && v.d == n[1], s + " " + m[0] + " " + m[1] + ": " + v.w + " by " + v.d + " on " + n[0] + " by " + n[1]);
            int stones = 0;
            for (int c : t.stands().a) if (Part.stone(c)) stones++;
            for (int c : t.lies().a) if (Part.stone(c)) stones++;
            assertTrue(stones > 2, "nothing of a " + s);
        }
    }

    /** All of it outside the walls and within reach, on dry land that is no steeper than it can stand on, and nowhere in the way of the roads or the aqueduct. */
    @Test
    void itKeepsToItsGround() {
        for (long seed = 1; seed < 5; seed++) {
            City c = city(seed, seed % 2 == 0 ? Veil.SAND : Veil.GREEN, COAST);
            Set<Long> taken = new HashSet<>();
            int n = 0;
            for (Lot l : c.lots) {
                if (!l.outer) continue;
                n++;
                String who = (l.kind == Lot.Kind.REMAIN ? Remains.shape(l.a).name() : l.kind.name()) + " at " + l.x0 + " " + l.z0 + ", seed " + seed;
                boolean work = l.kind == Lot.Kind.REMAIN && Remains.shape(l.a).sort == Remains.Sort.WORK;
                assertTrue(l.x0 - Age.MARGIN >= c.cx - Outskirts.REACH && l.z0 - Age.MARGIN >= c.cz - Outskirts.REACH && l.x0 + l.w + Age.MARGIN <= c.cx + Outskirts.REACH && l.z0 + l.d + Age.MARGIN <= c.cz + Outskirts.REACH, who);
                int lo = 999, off = 0;
                for (int x = l.x0; x < l.x0 + l.w; x++) for (int z = l.z0; z < l.z0 + l.d; z++) {
                    assertTrue(c.outside(x + 0.5, z + 0.5) > 8, who);
                    if (!work) {
                        assertTrue(taken.add((long) x << 32 | z & 0xffffffffL), who + " in another's place");
                        assertNotEquals(Outskirts.ROAD, what(c, x, z), who + " in the road");
                    }
                    int h = (int) Math.round(c.outskirts().ground(x, z));
                    lo = Math.min(lo, h);
                    if (Math.abs(h - l.y) > (work ? 7 : 5)) off++;
                }
                assertTrue(lo > 60, who + " in the sea");
                // the land is asked every few blocks; the foot of a rock may reach in between two of them
                assertTrue(off <= 0.06 * l.w * l.d, who + " hangs over a drop or lies under a rock in " + off + " of " + l.w * l.d + " columns");
                for (Lot o : c.lots) if (!o.outer) assertFalse(l.x0 < o.x0 + o.w && o.x0 < l.x0 + l.w && l.z0 < o.z0 + o.d && o.z0 < l.z0 + l.d, who + " in a " + o.kind);
            }
            assertTrue(n > 50, "seed " + seed + ": " + n);
            for (int x = c.cx - 340; x <= c.cx + 340; x++) for (int z = c.cz - 340; z <= c.cz + 340; z++) {
                int w = what(c, x, z);
                if (w == Outskirts.NONE) continue;
                assertTrue(c.outside(x + 0.5, z + 0.5) > 3, "on the city's ground at " + x + " " + z);
                if (w == Outskirts.FACE || w == Outskirts.HEART) assertTrue(COAST.ground(x, z) > 62 && c.outskirts().up(x, z) / 2.0 - COAST.ground(x, z) < 16, "the wall at " + x + " " + z);
            }
        }
    }

    /** Pieces of an older wall: on every side some of it, high enough in places to be seen from the city's own, and nowhere near a whole ring. */
    @Test
    void theOuterWallIsInPieces() {
        for (long seed = 1; seed < 7; seed++) {
            City c = city(seed, Veil.GREEN, HILLS);
            int stands = 0, sides = 0, tall = 0, gap = 0, widest = 0;
            for (int q = 0; q < 4; q++) {
                int before = stands;
                for (int k = 0; k < 180; k++) {
                    double a = (q * 180 + k) * Math.PI / 360;
                    boolean any = false;
                    for (double d = c.edge(a) + 30; d < 470 && !any; d++) {
                        int x = (int) Math.floor(c.cx + Math.cos(a) * d), z = (int) Math.floor(c.cz + Math.sin(a) * d), w = what(c, x, z);
                        any = w == Outskirts.FACE || w == Outskirts.HEART || w == Outskirts.LOW;
                        if ((w == Outskirts.FACE || w == Outskirts.HEART) && c.outskirts().up(x, z) / 2.0 - c.land(x, z) > 7) tall++;
                    }
                    if (any) stands++;
                    gap = any ? 0 : gap + 1;
                    widest = Math.max(widest, gap);
                }
                if (stands > before + 9) sides++;
            }
            assertTrue(stands > 0.2 * 720 && stands < 0.72 * 720, "seed " + seed + ": it stands on " + stands + " of 720 sides");
            assertTrue(sides >= 3, "seed " + seed + ": only to " + sides + " sides");
            assertTrue(tall > 12, "seed " + seed + ": nothing of it stands high");
            assertTrue(widest > 12, "seed " + seed + ": no breach in it is wider than " + widest + " half degrees");
        }
    }

    /** Ruins on every side, so that one comes upon them whichever way one walks up to the city, and of every sort. */
    @Test
    void thereAreRuinsOnEverySide() {
        Set<Remains.Shape> seen = EnumSet.noneOf(Remains.Shape.class);
        for (long seed = 1; seed < 7; seed++) {
            City c = city(seed, Veil.GREEN, HILLS);
            int[] n = new int[12];
            int low = 0, all = 0;
            for (Lot l : c.lots) {
                if (!l.outer || l.kind != Lot.Kind.REMAIN) continue;
                Remains.Shape s = Remains.shape(l.a);
                seen.add(s);
                if (s.sort == Remains.Sort.WORK || s.sort == Remains.Sort.WAYSIDE) continue;
                n[Math.floorMod((int) Math.floor(Math.atan2(l.z0 + l.d / 2.0 - c.cz, l.x0 + l.w / 2.0 - c.cx) / (Math.PI / 6)), 12)]++;
                all++;
                if (s.sort == Remains.Sort.TRACE) low++;
            }
            for (int k = 0; k < 12; k++) assertTrue(n[k] > 1, "seed " + seed + ": " + n[k] + " ruins in the twelfth " + k);
            assertTrue(low > 0.5 * all, "seed " + seed + ": only " + low + " of " + all + " are easily missed");
        }
        assertEquals(EnumSet.allOf(Remains.Shape.class), seen);
    }

    /** Every stone that is laid rests on the ground or on another that does. */
    @Test
    void nothingHangsInTheAir() {
        for (Veil veil : new Veil[]{Veil.GREEN, Veil.SAND}) {
            City c = city(3, veil, HILLS);
            int laid = 0;
            for (int q = 0; q < 26; q++) {
                double a = q * 2 * Math.PI / 26, d = c.edge(a) + (q % 2 == 0 ? 54 : 30);
                int n = 44, x0 = (int) (c.cx + Math.cos(a) * d) - n / 2, z0 = (int) (c.cz + Math.sin(a) * d) - n / 2;
                CityTest.Pad p = new CityTest.Pad(c, x0, z0, n).lay(true);
                int y0 = 999, y1 = -999;
                for (int x = x0; x < x0 + n; x++) for (int z = z0; z < z0 + n; z++) {
                    y0 = Math.min(y0, p.land(x, z));
                    y1 = Math.max(y1, p.land(x, z) + 40);
                }
                int tall = y1 - y0 + 1;
                boolean[] held = new boolean[n * n * tall];
                ArrayDeque<int[]> open = new ArrayDeque<>();
                for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) for (int y = 0; y <= p.land(x0 + x, z0 + z) - y0; y++) {
                    held[(x * n + z) * tall + y] = true;
                    if (!p.open(x0 + x, y0 + y, z0 + z)) open.add(new int[]{x, y, z});
                }
                int[][] to = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
                while (!open.isEmpty()) {
                    int[] o = open.poll();
                    for (int[] t : to) {
                        int x = o[0] + t[0], y = o[1] + t[1], z = o[2] + t[2];
                        if (x < 0 || z < 0 || y < 0 || x >= n || z >= n || y >= tall || held[(x * n + z) * tall + y] || Part.open(p.get(x0 + x, y0 + y, z0 + z))) continue;
                        held[(x * n + z) * tall + y] = true;
                        open.add(new int[]{x, y, z});
                    }
                }
                // what reaches in from beyond the pad may be held up out there
                for (int x = 9; x < n - 9; x++) for (int z = 9; z < n - 9; z++) for (int y = 0; y < tall; y++) {
                    int code = p.get(x0 + x, y0 + y, z0 + z);
                    if (!Part.stone(code) || c.outside(x0 + x, z0 + z) < 12) continue;
                    laid++;
                    assertTrue(held[(x * n + z) * tall + y], "a stone hangs at " + (x0 + x) + " " + (y0 + y) + " " + (z0 + z) + " in " + veil);
                }
            }
            assertTrue(laid > 1500, laid + " stones looked at");
        }
    }

    /** Where the land has a hole that the plan knows nothing of, nothing is laid at its bottom and no footing goes down to it; on a slope everything is. */
    @Test
    void nothingIsBuiltDownIntoAHole() {
        City c = city(3, Veil.GREEN, HILLS);
        int[] stones = new int[1];
        Paint.Sink out = new Paint.Sink() {
            @Override
            public void set(int x, int y, int z, int code) { if (Part.stone(code)) stones[0]++; }

            @Override
            public boolean open(int x, int y, int z) { return true; }
        };
        for (int down : new int[]{2, 30}) {
            stones[0] = 0;
            for (Lot l : c.lots) {
                if (!l.outer) continue;
                Lot.Built b = l.build();
                for (int x = l.x0 - 3; x < l.x0 + l.w + 3; x++) for (int z = l.z0 - 3; z < l.z0 + l.d + 3; z++) if (b.near(x, z)) Paint.building(c, b, x, z, l.y - down, out);
            }
            for (int x = c.cx - 336; x <= c.cx + 336; x++) for (int z = c.cz - 336; z <= c.cz + 336; z++) if (c.outside(x, z) > 20 && what(c, x, z) != Outskirts.NONE) Paint.ground(c, x, z, (int) Math.floor(c.land(x, z)) - down, out);
            if (down == 2) assertTrue(stones[0] > 9000, stones[0] + " stones on uneven ground");
            else assertEquals(0, stones[0], "stones laid in a hole");
        }
    }
}
