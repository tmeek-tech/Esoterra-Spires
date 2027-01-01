package com.esoterra.spires.city;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** The cities in the deep layers: each planned in caves of a made-up land. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DeepTest {
    private static final int SEEDS = 4;

    /** Wide caverns with a level floor, as the Blue Reaches have them. */
    private static Deep.Hollow caverns(double s) {
        return (x, y, z) -> y < -235 || y > -200 || Math.sin(x / 23.0 + s) * Math.cos(z / 19.0 - s) + Math.sin((y + 235) / 12.0) * 0.4 > 0.45;
    }

    /** Winding caves one over the other, as the Deep Gardens have them. */
    private static Deep.Hollow caves(double s) {
        return (x, y, z) -> y < -480 || y > -290
                || Math.sin(x / 17.0 + s) * Math.cos(y / 11.0) + Math.sin(y / 11.0) * Math.cos(z / 17.0 - s) + Math.sin(z / 17.0 - s) * Math.cos(x / 17.0 + s) < 0.35;
    }

    private static Reaches reaches(long seed) { return new Reaches(seed, 40, -237, -60, (int) (seed & 3), caverns(seed * 7.3)); }

    private static Gardens gardens(long seed) { return new Gardens(seed, 40, -470, -60, caves(seed * 5.1)); }

    private final List<Reaches> reaches = new ArrayList<>();
    private final List<Gardens> gardens = new ArrayList<>();

    DeepTest() {
        for (long s = 1; s <= SEEDS; s++) {
            reaches.add(reaches(s));
            gardens.add(gardens(s));
        }
    }

    private static boolean sensor(int c) { return Fix.is(c, Fix.SENSOR); }

    @Test
    void theSameSeedMakesTheSameCity() {
        assertEquals(reaches.get(1).v.hashCode(), reaches(2).v.hashCode());
        assertEquals(gardens.get(1).v.hashCode(), gardens(2).v.hashCode());
        assertNotEquals(reaches.get(0).v.hashCode(), reaches.get(1).v.hashCode());
        assertNotEquals(gardens.get(0).v.hashCode(), gardens.get(1).v.hashCode());
    }

    /** Where a city ends is asked about far more often than what stands in it, and long before it is planned. */
    @Test
    void itsOutlineIsKnownBeforeItIsPlanned() {
        Random r = new Random(5);
        for (long s = 1; s <= SEEDS; s++) {
            Reaches a = reaches.get((int) s - 1);
            Gardens b = gardens.get((int) s - 1);
            Deep.Outline ao = Reaches.outline(s, 40, -237, -60, (int) (s & 3)), bo = Gardens.outline(s, 40, -470, -60);
            for (int n = 0; n < 20000; n++) {
                int x = 40 + r.nextInt(300) - 150, z = -60 + r.nextInt(300) - 150, out = r.nextInt(20), y = -270 + r.nextInt(110), y2 = -490 + r.nextInt(150);
                assertEquals(a.within(x, y, z, out), ao.within(x, y, z, out), "reaches " + s + ": " + x + " " + y + " " + z + " " + out);
                assertEquals(b.within(x, y2, z, out), bo.within(x, y2, z, out), "gardens " + s + ": " + x + " " + y2 + " " + z + " " + out);
            }
        }
    }

    /** Whatever a city says of a block lies in its box, and its drawing ends at its outline but for the ways that lead in. */
    @Test
    void aCityKeepsToItsBox() {
        for (Reaches c : reaches) Reaches.box(40, -237, -60, c.turn, (x0, y0, z0, x1, y1, z1) -> {
            assertArrayEquals(new int[]{x0, y0, z0, x1, y1, z1}, new int[]{c.x0, c.lo(), c.z0, c.x0 + c.w - 1, c.hi(), c.z0 + c.d - 1});
            return null;
        });
        for (Gardens c : gardens) Gardens.box(40, -470, -60, (x0, y0, z0, x1, y1, z1) -> {
            assertArrayEquals(new int[]{x0, y0, z0, x1, y1, z1}, new int[]{c.x0, c.lo(), c.z0, c.x0 + c.w - 1, c.hi(), c.z0 + c.d - 1});
            return null;
        });
    }

    // ------------------------------------------------------------------------------------------------ the ancient cities

    /** From the great gate one comes to the portal, and to most streets that are not the sculk's, without a sensor ever hearing a step. */
    @Test
    void oneWalksThroughAnAncientCityInPeace() {
        for (Reaches c : reaches) {
            Reaches.Reached w = c.reach();
            assertTrue(w.portal(), c.seed + ": the portal");
            assertTrue(w.streets() > 0.9, c.seed + ": " + w);
            assertTrue(w.calm() > 0.85, c.seed + ": " + w);
            assertEquals(0, w.chestsLost());
        }
    }

    /** Large parts of it are overgrown all the same, and there it is as it always was. */
    @Test
    void largePartsOfItBelongToTheSculk() {
        for (Reaches c : reaches) {
            assertTrue(c.share() > 0.22 && c.share() < 0.42, c.seed + ": " + c.share());
            int sensors = 0, shriekers = 0, catalysts = 0, sculk = 0, deaf = 0;
            for (int x = 0; x < c.v.w; x++) for (int z = 0; z < c.v.d; z++) for (int y = c.v.lo; y <= c.v.hi; y++) {
                int q = c.v.get(x, y, z);
                if (sensor(q)) sensors++;
                else if (Fix.is(q, Fix.SHRIEKER)) {
                    shriekers++;
                    assertTrue(c.taken(x, z) > 0, "a shrieker in a calm street");
                    boolean woken = false;
                    for (int i = -7; i <= 7; i++) for (int k = -7; k <= 7; k++) for (int j = -7; j <= 7; j++) woken |= i * i + j * j + k * k <= 56 && sensor(c.v.get(x + i, y + j, z + k));
                    if (!woken) deaf++;
                } else if (Fix.is(q, Fix.CATALYST)) catalysts++;
                else if (Part.part(q) == Part.SCULK) sculk++;
            }
            assertTrue(sensors > 60 && shriekers > 8 && catalysts > 8 && sculk > 8000, c.seed + ": " + sensors + " " + shriekers + " " + catalysts + " " + sculk);
            assertTrue(deaf <= 2, c.seed + ": " + deaf + " shriekers hear nothing");
            int near = 0;
            for (Deep.Chest h : c.chests) if (c.taken(h.x(), h.z()) > 0) near++;
            assertTrue(near > c.chests.size() / 2, "most of what there is to find lies with the sculk");
        }
    }

    /** The game's own piece with the portal is set into it afterwards: nothing of ours stands in its frame or before it, and behind it only the lamps that light it. */
    @Test
    void thePortalHasItsRoom() {
        for (Reaches c : reaches) for (int x = Reaches.FX - 3; x <= Reaches.FX + 1; x++) for (int z = Reaches.FZ - 11; z <= Reaches.FZ + 11; z++) for (int y = Reaches.PY + 1; y < Reaches.PY + 31; y++)
            assertEquals(Part.VOID, Part.part(c.v.get(x, y, z)), x + " " + y + " " + z);
    }

    // ------------------------------------------------------------------------------------------------ those of the Deep Gardens

    @Test
    void oneWalksThroughAllOfAGardensCity() {
        for (Gardens c : gardens) {
            Gardens.Reached w = c.reach();
            assertTrue(w.gates() >= 4, c.seed + ": " + w);
            for (double l : w.lanes()) assertTrue(l > 0.95, c.seed + ": " + w);
            assertEquals(0, w.chestsLost() + w.densLost());
            assertTrue(c.chests.size() >= 10);
        }
    }

    /** A few dens, each with a vent of its own, a hoard and room over its rim. */
    @Test
    void someSpidersLiveInIt() {
        for (Gardens c : gardens) {
            assertTrue(c.dens.size() >= 3 && c.dens.size() <= 5, c.seed + ": " + c.dens.size());
            for (Deep.Den d : c.dens) {
                assertTrue(c.chests.stream().anyMatch(h -> h.loot().endsWith("gardens_den") && Math.hypot(h.x() - d.x(), h.z() - d.z()) < 12 && Math.abs(h.y() - d.foot()) < 6));
                for (int y = d.mouth(); y < d.mouth() + 3; y++) assertEquals(Part.VOID, Part.part(c.v.get((int) Math.floor(d.x()), y, (int) Math.floor(d.z()))));
                for (Deep.Den o : c.dens) if (o != d) assertTrue(Math.hypot(o.x() - d.x(), o.z() - d.z()) + Math.abs(o.foot() - d.foot()) > 24);
            }
        }
    }

    private static boolean shut(Vox v, int x, int y, int z) {
        int c = v.get(x, y, z), p = Part.part(c);
        return c == 0 || p == Part.NATIVE || p != Part.VOID && p != Part.WATER && (p == Part.FIX ? Fix.fills(c) : Part.stone(c) && Part.kind(c) == Part.OCT && Part.arg(c) == Part.FULL);
    }

    private static boolean sees(Vox v, double[] a, double[] b) {
        double l = Math.sqrt(Solid.sq(b[0] - a[0]) + Solid.sq(b[1] - a[1]) + Solid.sq(b[2] - a[2]));
        int n = (int) Math.ceil(l * 3);
        for (int k = 1; k < n; k++) {
            double t = k / (double) n;
            if (shut(v, (int) Math.floor(a[0] + (b[0] - a[0]) * t), (int) Math.floor(a[1] + (b[1] - a[1]) * t), (int) Math.floor(a[2] + (b[2] - a[2]) * t))) return false;
        }
        return true;
    }

    /** Mostly close spaces, some longer views, and never much of the city at once. */
    @Test
    void oneNeverSeesTheWholeCityAtOnce() {
        for (Gardens c : gardens) {
            List<double[]> eyes = c.eyes();
            Random r = new Random(c.seed);
            int places = 150, others = 1200, far = 0;
            List<Double> walls = new ArrayList<>();
            for (int n = 0; n < places; n++) {
                double[] a = eyes.get(r.nextInt(eyes.size()));
                int seen = 0;
                for (int m = 0; m < others; m++) if (sees(c.v, a, eyes.get(r.nextInt(eyes.size())))) seen++;
                assertTrue(seen < 0.1 * others, c.seed + ": " + seen + " of " + others + " seen from " + a[0] + " " + a[1] + " " + a[2]);
                double most = 0;
                for (int k = 0; k < 48; k++) {
                    double g = k * Math.PI / 24, d = 0;
                    while (d < 120 && !shut(c.v, (int) Math.floor(a[0] + Math.cos(g) * d), (int) Math.floor(a[1]), (int) Math.floor(a[2] + Math.sin(g) * d))) d += 0.5;
                    walls.add(d);
                    most = Math.max(most, d);
                }
                if (most > 32) far++;
            }
            walls.sort(null);
            assertTrue(walls.get(walls.size() / 2) < 9, "close: " + walls.get(walls.size() / 2));
            assertTrue(far > places / 8 && far < places * 3 / 4, "longer views: " + far);
        }
    }

    // ------------------------------------------------------------------------------------------------ their blocks

    /** With the pack's mods or with none of them a city is built of blocks there are, and of none of this mod's making. */
    @Test
    void everyPartHasItsBlock() throws IOException {
        Map<String, Map<String, ?>> lands = CityTest.files("lands"), stones = CityTest.files("stones");
        for (String n : List.of("reaches", "gardens")) {
            Dress all = new Dress(n, lands.get(n), stones, b -> true, 3), bare = new Dress(n, lands.get(n), stones, b -> b.startsWith("minecraft:"), 3);
            for (String f : all.forms()) assertFalse(f.startsWith("esoterra_spires:"), f);
            for (String f : bare.forms()) assertTrue(f.startsWith("minecraft:"), f);
            Vox v = n.equals("reaches") ? reaches.get(0).v : gardens.get(0).v;
            java.util.Set<Integer> codes = new java.util.HashSet<>();
            for (int x = 0; x < v.w; x++) for (int z = 0; z < v.d; z++) for (int y = v.lo; y <= v.hi; y++) codes.add(v.get(x, y, z));
            for (int q : codes) {
                int p = Part.part(q);
                if (q == 0 || p == Part.VOID) continue;
                // what grows on the land grows here only where the land's file says so
                if (p < Part.LEAF || p > Part.BLOOM) assertTrue(all.form(q, 3, -240, 9, b -> true) >= 0, n + ": nothing for part " + p + " kind " + Part.kind(q));
                int f = bare.form(q, 3, -240, 9, b -> true);
                assertTrue(f >= 0 || f == Dress.LEAVE, n + ": nothing of the game's for part " + p);
            }
        }
    }
}
