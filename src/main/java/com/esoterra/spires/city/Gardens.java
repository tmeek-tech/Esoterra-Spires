package com.esoterra.spires.city;

import java.util.ArrayList;
import java.util.List;

import static com.esoterra.spires.city.Part.*;
import static com.esoterra.spires.city.Quarter.*;

/**
 * A city of the Deep Gardens: five storeys of narrow lanes in the rock between the vent field's halls, houses wall to wall under a low roof of stone. One
 * sees a few houses far at most, but for a handful of places: a round well as deep as the city, with a walk winding down its side and a moon of lamps hung
 * over it; a garden under a dome; a still canal; a vaulted gallery; a stair that climbs through three storeys.
 *
 * <p>Row 0 lies four rows under the lowest street.
 */
public final class Gardens extends Deep {
    static final int S = 178, MID = 89, LO = -7, HI = 112, LEVELS = 5, STOREY = 21;
    /** The row of each level's streets. */
    static final int[] ROW = {4, 25, 46, 67, 88};
    /** Where one stands on its middle level. */
    public static final int MIDDLE = ROW[2] + 1;
    /** Neon colours, as {@link Fix} counts them. */
    static final int MAGENTA = 0, VIOLET = 1, LIME = 2, BLUE = 3;

    private final Quarter[] q = new Quarter[LEVELS];
    private final Warren[] lanes = new Warren[LEVELS];
    private final Hollow land;
    private final Noise[] bend = new Noise[LEVELS];
    /** Which way the city lies: the garden under its dome this way from the middle, the rest round it. */
    private final int axis;
    /** The well's middle and the angle at which its walk meets each level. */
    private final double wellX, wellZ, wellTurn;
    private static final double WELL = 13, WALK = 17;
    /** Doors of the great halls and mouths of the caves: level, column, row of the floor, whether a cave's, the way one looks who comes out into the lanes. */
    private final List<int[]> doors = new ArrayList<>();
    /** The gates: level, column of the lane's end, column at the edge, the cave's floor there. */
    private final List<int[]> gates = new ArrayList<>();
    /** The small courts among the houses: level, middle, radius. */
    private final List<int[]> courts = new ArrayList<>();
    /** What was drawn first and waits until the houses stand: halls. */
    private final List<Runnable> halls = new ArrayList<>();

    /** @param x,y,z the city's middle in the world, and the row of its row 0 */
    public Gardens(long seed, int x, int y, int z, Hollow land) {
        super(seed, S, S, LO, HI, 0);
        this.land = land;
        this.y0 = y;
        lay(MID, MID, x, z);
        this.axis = r.below(4);
        this.wellX = MID + r.range(-5, 5);
        this.wellZ = MID + r.range(-5, 5);
        this.wellTurn = r.below(4) * Math.PI / 2;
        for (int k = 0; k < LEVELS; k++) {
            q[k] = new Quarter(v, 2, r.fork(k + 1));
            bend[k] = new Noise(r.next());
        }
        well();
        garden();
        canal();
        gallery();
        climb();
        towers();
        mouths();
        lairs();
        for (int k = 0; k < LEVELS; k++) {
            lanes(k);
            level(k);
            q[k].pack(7, 14);
            fill(k);
        }
        for (int k = 0; k < LEVELS; k++) ground(k);
        for (Runnable h : halls) h.run();
        for (int k = 0; k < LEVELS; k++) q[k].build(ways());
        for (int[] g : gates) gate(g);
        for (int k = 0; k < LEVELS; k++) dress(k);
        for (int k = 0; k < LEVELS; k++) grow(k);
        light();
        left();
    }

    /** The box such a city fills. */
    public static <T> T box(int x, int y, int z, Box<T> to) { return to.of(x - MID, y + LO, z - MID, x - MID + S - 1, y + HI, z - MID + S - 1); }

    private Quarter.Ways ways() {
        return new Quarter.Ways() {
            @Override
            public double harm(double x, double z) { return 0.27 + 0.2 * wide.rough(x / 30, z / 30); }

            @Override
            public double storeys(double x, double z) { return 2.35 + 0.5 * wide.at(x / 25 + 9, z / 25); }

            @Override
            public double rooms() { return 0.95; }

            @Override
            public double lit(double x, double z) { return 0.36; }
        };
    }

    // ================================================================================================ its body

    /** How far inside the city's skin a place lies. */
    private double in(double x, double z, double row) { return in(wide, x, z, row); }

    private static double in(Noise wide, double x, double z, double row) {
        double dx = x - MID, dz = z - MID, d = Math.hypot(dx, dz), up = (row - 52) / 58;
        double e = 83 - 9 * up * up * up * up + 4.5 * wide.rough(dx / Math.max(1, d) * 2.4 + 30, dz / Math.max(1, d) * 2.4 + row / 40.0);
        return e - d;
    }

    @Override
    public boolean within(int x, int y, int z, int out) { return within(wide, x - x0, y - y0, z - z0, out); }

    private static boolean within(Noise wide, int x, int y, int z, int out) {
        return y >= LO - out && y <= HI + out && in(wide, x + 0.5, z + 0.5, Math.max(LO, Math.min(HI, y))) > -out;
    }

    /** What {@link #within} says of the city with this seed at this place. */
    public static Outline outline(long seed, int x, int y, int z) {
        Noise wide = edge(seed);
        return (px, py, pz, out) -> within(wide, px - x + MID, py - y, pz - z + MID, out);
    }

    /** The row of a level's ground at a column: it rises and falls a little, but lies even about the doors of the halls. */
    private int lie(int k, int x, int z) {
        double y = 2.6 * bend[k].at(x / 30.0, z / 30.0) + 0.9 * bend[k].at(x / 12.0 + 40, z / 12.0), flat = 1;
        for (int[] d : doors) if (d[0] == k) flat = Math.min(flat, Math.max(0, (Math.hypot(d[1] - x, d[2] - z) - 7) / 10));
        return ROW[k] + (int) Math.round(y * flat);
    }

    /** Takes a column for a hall, between two rows, on every level it touches. */
    private void claim(int x, int z, int from, int to) {
        for (int k = 0; k < LEVELS; k++) if (from <= ROW[k] + 17 && to >= ROW[k] - 5 && q[k].on(x, z)) q[k].use[q[k].g(x, z)] = TAKEN;
    }

    private void claim(int x0, int z0, int x1, int z1, int from, int to) { for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) claim(x, z, from, to); }

    /** The city's own rock, wherever a hall is cut into it: solid to begin with. */
    private void rock(int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = Math.max(0, x0); x <= Math.min(S - 1, x1); x++) for (int z = Math.max(0, z0); z <= Math.min(S - 1, z1); z++) for (int y = Math.max(LO, y0); y <= Math.min(HI, y1); y++)
            if (v.get(x, y, z) == 0) v.put(x, y, z, NATIVE);
    }

    private void door(int k, int x, int z, int row) { doors.add(new int[]{k, x, z, row}); }

    // ================================================================================================ the well

    private static double turnOf(double a) { return a / (2 * Math.PI) - Math.floor(a / (2 * Math.PI)); }

    /** The row of the well's walk at an angle, on its way from one level up to the next. */
    private double walk(double a, int k) { return ROW[k] + STOREY * turnOf(a - wellTurn); }

    private void well() {
        int b = (int) WALK + 4, cx = (int) Math.floor(wellX), cz = (int) Math.floor(wellZ);
        for (int x = cx - b; x <= cx + b; x++) for (int z = cz - b; z <= cz + b; z++) if (Math.hypot(x + 0.5 - wellX, z + 0.5 - wellZ) < WALK + 3) claim(x, z, -4, HI);
        for (int k = 0; k < LEVELS; k++) {
            // where the walk comes by, and across a bridge on the other side
            int dx = (int) Math.round(Math.cos(wellTurn)), dz = (int) Math.round(Math.sin(wellTurn)), far = (int) WALK + 4;
            door(k, cx + dx * far, cz + dz * far, ROW[k]);
            door(k, cx - dx * far, cz - dz * far, ROW[k]);
        }
        halls.add(this::drawWell);
    }

    private void drawWell() {
        for (int k = 0; k < LEVELS; k += 2) sight("well" + k, wellX + 14.8 * Math.cos(wellTurn + 0.35), ROW[k] + 3 + 21 * 0.35 / 6.28, wellZ + 14.8 * Math.sin(wellTurn + 0.35), wellX - 8 * Math.cos(wellTurn), ROW[k] + (k == 0 ? 9 : -4), wellZ - 8 * Math.sin(wellTurn));
        int b = (int) WALK + 4, cx = (int) Math.floor(wellX), cz = (int) Math.floor(wellZ), top = ROW[LEVELS - 1] + 9;
        rock(cx - b, LO, cz - b, cx + b, HI, cz + b);
        for (int x = cx - b; x <= cx + b; x++) for (int z = cz - b; z <= cz + b; z++) {
            double dx = x + 0.5 - wellX, dz = z + 0.5 - wellZ, d = Math.hypot(dx, dz), a = Math.atan2(dz, dx), arc = turnOf(a - wellTurn) * 2 * Math.PI * WELL;
            if (d > WALK + 2.2) continue;
            // the shaft, a pool at its foot, and a dome over it
            double dome = d < WALK + 1 ? top + 12 * Math.sqrt(Math.max(0, 1 - Solid.sq(d / (WALK + 1)))) : -99;
            for (int y = 0; y <= HI; y++) {
                int code;
                if (y >= top) code = y < dome ? VOID : y < dome + 1.6 ? WALL : NATIVE;
                else if (d < WELL) code = y > ROW[0] ? VOID : NATIVE;
                else code = d < WELL + 1.3 || d > WALK ? WALL : NATIVE;
                if (code == NATIVE) continue;
                v.set(x, y, z, code == VOID ? of(VOID) : aged(of(code), x, y, z, 0.15));
            }
            if (d < WELL) {
                boolean kerb = d > 10.6 && d < 11.7, water = d <= 10.6 && d > 4.2;
                v.set(x, ROW[0], z, water ? of(VOID) : kerb ? of(TRIM) : d <= 4.2 ? Fix.MAT.of(VIOLET) : aged(of(PAVE), x, 0, z, 0.2));
                if (water) {
                    v.put(x, ROW[0] - 1, z, WATER);
                    v.put(x, ROW[0] - 2, z, WATER);
                    v.put(x, ROW[0] - 3, z, FLOOR);
                }
                continue;
            }
            // the walk, winding up a storey with every turn; over it a passage's height, then wall again up to the next turn's floor
            for (int k = -1; k < LEVELS; k++) {
                double row = k < 0 ? walk(a, 0) - STOREY : walk(a, k);
                if (k == LEVELS - 1 && turnOf(a - wellTurn) > 0.06 && turnOf(a - wellTurn) < 0.9) continue;
                int y = (int) Math.floor(row + 0.25);
                if (y < ROW[0]) {
                    // the last of it lies level round the pool
                    y = ROW[0];
                    row = y;
                    if (k >= 0) continue;
                }
                if (y > top - 1) continue;
                boolean half = row - y > 0.2;
                boolean pier = d < WELL + 1.3 && Math.floorMod((int) Math.floor(arc), 9) < 1, rail = d < WELL + 1.3;
                if (d > WALK) continue;
                v.set(x, y, z, rail ? of(TRIM) : aged(of(FLOOR), x, y, z, 0.15));
                for (int j = 1; j <= 6; j++) if (y + j < top + 1) {
                    if (pier) v.set(x, y + j, z, j == 1 ? of(BASE) : j == 6 ? of(TRIM) : j == 5 && Math.floorMod((int) Math.floor(arc) / 9, 2) == 0 ? of(LAMP) : of(COLUMN, PILLAR, 0));
                    else if (rail && j == 6) v.set(x, y + j, z, of(TRIM));
                    else if (rail && j == 1) v.set(x, y + j, z, unit(51, (int) arc / 4, k, 0) < 0.8 ? of(TRIM, POST, 0) : of(VOID));
                    else clear(x, y + j, z);
                }
                if (half && !rail) v.set(x, y + 1, z, of(FLOOR, SLAB));
                // lamps in the wall beside it
                if (d > WALK - 1 && Math.floorMod((int) Math.floor(arc), 13) == 6) v.set(x, y + 7, z, of(LAMP));
            }
        }
        // the bridges, and the ways out of it
        int dx = (int) Math.round(Math.cos(wellTurn)), dz = (int) Math.round(Math.sin(wellTurn));
        for (int k = 0; k < LEVELS; k++) for (int e = -b; e <= b; e++) for (int s = -1; s <= 1; s++) {
            int x = cx + dx * e + dz * s, z = cz + dz * e + dx * s, y = ROW[k];
            double d = Math.hypot(x + 0.5 - wellX, z + 0.5 - wellZ);
            if (d < WELL) {
                if (k == 0 || k == LEVELS - 1) continue;
                v.set(x, y, z, aged(of(s == 0 ? FLOOR : TRIM), x, y, z, 0.2));
                if (s != 0) v.set(x, y + 1, z, Math.floorMod(e, 4) == 0 ? of(TRIM) : of(TRIM, POST, 0));
                if (Math.abs(e) > WELL - 3) v.set(x, y - 1, z, stairTop(TRIM, dx != 0 ? e > 0 ? 0 : 2 : e > 0 ? 1 : 3));
                continue;
            }
            // through the wall on either side
            if (d > WALK + 2.9) continue;
            boolean flush = e > 0;
            for (int j = 1; j <= 4; j++) if (!(j == 4 && s != 0)) clear(x, y + j, z);
            if (!flush || d > WALK) v.set(x, y, z, of(FLOOR));
            if (d > WALK + 0.5) for (int o = -2; o <= 2; o += 4) for (int j = 1; j <= 5; j++) v.set(cx + dx * e + dz * o, y + j, cz + dz * e + dx * o, of(j == 1 ? BASE : TRIM));
        }
        // the moon: a ball of lamps on a chain
        int my = top - 2;
        for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) for (int k = -2; k <= 2; k++) if (Math.sqrt(i * i + j * j + k * k) < 2.6) v.put(cx + i, my + j, cz + k, LAMP);
        for (int y = my + 3; y < HI && air(cx, y, cz); y++) v.set(cx, y, cz, Fix.CHAIN.of());
        cap(cx, ROW[0] + 1, cz, 9, 4.2, VIOLET);
        for (int n = 0; n < 60; n++) plant(cx + r.between(-4, 4), ROW[0] + 1, cz + r.between(-4, 4), VIOLET);
    }

    // ================================================================================================ the garden under its dome

    private static final int ROUND = 17;
    private int gardenX, gardenZ;
    /** For pictures: places to look from and at, a line each. */
    final List<String> sights = new ArrayList<>();

    private void sight(String name, double x, double y, double z, double tx, double ty, double tz) {
        sights.add(String.format(java.util.Locale.ROOT, "%s %.1f,%.1f,%.1f,%.1f,%.1f,%.1f", name, x, y, z, tx, ty, tz));
    }

    private void garden() {
        gardenX = MID + DX[axis] * 47 + DZ[axis] * r.between(-8, 8);
        gardenZ = MID + DZ[axis] * 47 + DX[axis] * r.between(-8, 8);
        int b = ROUND + 3;
        for (int x = gardenX - b; x <= gardenX + b; x++) for (int z = gardenZ - b; z <= gardenZ + b; z++) if (Math.hypot(x - gardenX, z - gardenZ) < b) claim(x, z, ROW[1] - 4, ROW[1] + 15);
        for (int f = 0; f < 4; f++) if (f != axis) door(1, gardenX + DX[f] * (b + 1), gardenZ + DZ[f] * (b + 1), ROW[1]);
        halls.add(this::drawGarden);
    }

    private void drawGarden() {
        int y0 = ROW[1], b = ROUND + 3;
        sight("garden", gardenX + 11, y0 + 2.7, gardenZ + 11, gardenX - 4, y0 + 5, gardenZ - 4);
        double cx = gardenX + 0.5, cz = gardenZ + 0.5;
        rock(gardenX - b, y0 - 6, gardenZ - b, gardenX + b, y0 + 20, gardenZ + b);
        for (int x = gardenX - b; x <= gardenX + b; x++) for (int z = gardenZ - b; z <= gardenZ + b; z++) {
            double d = Math.hypot(x + 0.5 - cx, z + 0.5 - cz), a = Math.atan2(z + 0.5 - cz, x + 0.5 - cx) * 6 / Math.PI, rib = Math.abs(a - Math.rint(a)) * d * Math.PI / 6;
            if (d > ROUND + 1.6) continue;
            double roof = y0 + 5 + 12.5 * Math.sqrt(Math.max(0, 1 - Solid.sq(d / (ROUND + 0.4))));
            for (int y = y0 - 3; y <= y0 + 19; y++) {
                double skin = y <= y0 + 5 ? d - ROUND : y - roof;
                if (skin < 0) clear(x, y, z);
                else if (skin < 1.7) v.set(x, y, z, aged(of(rib < 0.7 ? RIB : y < y0 + 2 ? BASE : WALL), x, y, z, 0.15));
            }
            if (d >= ROUND) continue;
            // a walk round it, steps down, and beds of light about the vent in the middle
            int floor = d > ROUND - 4 ? y0 : d > ROUND - 5 ? y0 - 1 : y0 - 2;
            boolean path = Math.min(Math.abs(x - gardenX), Math.abs(z - gardenZ)) < 1.5 || d < 6 && d > 4.4;
            for (int y = y0 - 3; y < floor; y++) v.put(x, y, z, CORE);
            v.set(x, floor, z, d > ROUND - 5 ? aged(of(d > ROUND - 4 ? PAVE : TRIM), x, floor, z, 0.2) : path ? aged(of(PAVE), x, floor, z, 0.35) : bed(x, z, d));
            if (d > ROUND - 5 && d <= ROUND - 4) v.set(x, floor, z, of(TRIM));
            if (d <= ROUND - 5 && !path) plant(x, floor + 1, z, colourAt(x, z));
        }
        // columns round the walk
        for (int k = 0; k < 24; k++) {
            double a = (k + 0.5) * Math.PI / 12;
            int x = (int) Math.floor(cx + Math.cos(a) * (ROUND - 1)), z = (int) Math.floor(cz + Math.sin(a) * (ROUND - 1));
            if (Math.min(Math.abs(x - gardenX), Math.abs(z - gardenZ)) < 3) continue;
            for (int y = 1; y <= 5; y++) v.set(x, y0 + y, z, y == 1 ? of(BASE) : y == 5 ? of(ORN) : of(COLUMN, PILLAR, 0));
            if (k % 4 == 1) v.put(x, y0 + 5, z, LAMP);
        }
        for (int f = 0; f < 4; f++) if (f != axis) for (int e = ROUND - 1; e <= b + 1; e++) for (int s = -2; s <= 2; s++) {
            int x = gardenX + DX[f] * e + DZ[f] * s, z = gardenZ + DZ[f] * e + DX[f] * s;
            for (int y = 1; y <= 5; y++) if (Math.abs(s) < 2 && y < 5) clear(x, y0 + y, z);
                else if (e > ROUND) v.set(x, y0 + y, z, of(y == 1 ? BASE : TRIM));
            if (Math.abs(s) < 2) v.set(x, y0, z, of(FLOOR));
        }
        for (int n = 0; n < 2; n++) {
            double a = r.unit() * 6.283;
            fall((int) (cx + Math.cos(a) * 11), (int) (cz + Math.sin(a) * 11), y0 - 2, y0 + 6, r.range(2.4, 3.4), VIOLET);
        }
        vent(gardenX, y0 - 2, gardenZ, 7, 1.25, 1.1, MAGENTA);
        for (int k = 0, from = r.below(4); k < 3; k++) {
            double a = (from + k * 1.33 + 0.5) * Math.PI / 2;
            cap((int) (cx + Math.cos(a) * 9), y0 - 1, (int) (cz + Math.sin(a) * 9), r.between(7, 10), r.range(3, 4.2), k == 1 ? VIOLET : MAGENTA);
        }
    }

    private int colourAt(int x, int z) { return patch.at(x / 9.0, z / 9.0) > 0 ? MAGENTA : VIOLET; }

    /** The ground of a bed: glowing film over the rock, thin at its edges. */
    private int bed(int x, int z, double d) {
        double n = patch.rough(x / 5.0 + 60, z / 5.0);
        return n > 0.05 ? Fix.MAT.of(colourAt(x, z)) : n > -0.25 ? Fix.THIN_MAT.of(colourAt(x, z)) : of(NATIVE);
    }

    /** Something of what grows on such ground, on it or not. */
    private void plant(int x, int y, int z, int colour) {
        int on = v.get(x, y - 1, z);
        if (!air(x, y, z) || !Fix.is(on, Fix.MAT) && !Fix.is(on, Fix.THIN_MAT)) return;
        double u = unit(61, x, y, z);
        colour = arg(on) & 3;
        if (u < 0.2 && air(x, y + 1, z)) {
            v.set(x, y, z, Fix.TALL_FOOT.of(colour));
            v.set(x, y + 1, z, Fix.TALL_HEAD.of(colour));
        } else if (u < 0.5) v.set(x, y, z, Fix.GRASS.of(colour));
        else if (u < 0.68) v.set(x, y, z, Fix.TUFT.of(colour));
        else if (u < 0.72) v.set(x, y, z, Fix.MUSHROOMS.of(colour));
    }

    /** A giant cap on its pale stem, a bell one can look up into. */
    private void cap(int x, int y, int z, int tall, double rad, int colour) {
        double lean = r.range(-0.12, 0.12), lean2 = r.range(-0.12, 0.12);
        for (int k = -1; k < tall; k++) v.set((int) Math.round(x + lean * k), y + k, (int) Math.round(z + lean2 * k), Fix.STEM.of());
        int tx = (int) Math.round(x + lean * tall), tz = (int) Math.round(z + lean2 * tall), b = (int) Math.ceil(rad) + 1;
        for (int i = -b; i <= b; i++) for (int k = -b; k <= b; k++) for (int j = -2; j <= 3; j++) {
            double d = Math.hypot(i, k), e = Math.sqrt(Solid.sq(d / rad) + Solid.sq((j + 1.6) / (rad * 0.95 + 0.6)));
            if (e <= 1 && e > 1 - 1.25 / rad && j > -2 || j == -2 && d <= rad && d > rad - 1.15) if (air(tx + i, y + tall + j - 1, tz + k)) v.set(tx + i, y + tall + j - 1, tz + k, (j == -2 ? Fix.CAP_RIM : Fix.CAP).of(colour));
        }
    }

    /** A live vent: a hollow chimney of black stone, beads of light down its sides and a bright rim. */
    private void vent(int x, int y, int z, int tall, double flue, double rim, int colour) {
        double foot = flue + rim + 1.2, neck = flue + rim;
        int b = (int) Math.ceil(foot) + 1;
        for (int j = -1; j <= tall; j++) {
            double t = Math.max(0, j) / (double) tall, out = foot + (neck - foot) * Math.sqrt(t);
            for (int i = -b; i <= b; i++) for (int k = -b; k <= b; k++) {
                double d = Math.hypot(i, k), a = Math.atan2(k, i);
                if (d <= flue && j > 0) {
                    clear(x + i, y + j, z + k);
                    continue;
                }
                if (d > out + (j < tall - 1 ? 0.3 * Math.sin(a * 3 + j * 0.5) : 0)) continue;
                boolean streak = Math.sin(a * 5 + j * 0.35 + colour) > 0.72;
                v.set(x + i, y + j, z + k, j == tall ? Fix.CROWN.of(colour) : d <= flue ? Fix.BEADS.of(colour) : streak && d > out - 1.2 ? Fix.BEADS.of(colour) : of(MOSS));
            }
        }
        for (int n = 0; n < 40; n++) {
            double a = r.unit() * 6.283, d = foot + r.range(0.2, 1.8);
            int i = x + (int) Math.round(Math.cos(a) * d), k = z + (int) Math.round(Math.sin(a) * d);
            if (air(i, y + 1, k) && solidMat(i, y, k)) v.set(i, y + 1, k, Fix.WORMS.of(colour));
        }
    }

    private boolean solidMat(int x, int y, int z) { return whole(x, y, z) || Fix.is(v.get(x, y, z), Fix.MAT) || Fix.is(v.get(x, y, z), Fix.THIN_MAT); }

    // ================================================================================================ the canal, the gallery, the great stair

    /** A box along one of the axes: from its middle, along, across. */
    private record Run(int x, int z, boolean alongX) {
        int x(int a, int c) { return alongX ? x + a : x + c; }

        int z(int a, int c) { return alongX ? z + c : z + a; }
    }

    private Run run(int way, double far, int aside) {
        int f = axis + way & 3;
        return new Run(MID + (int) Math.round(DX[f] * far) + DZ[f] * aside, MID + (int) Math.round(DZ[f] * far) + DX[f] * aside, (f & 1) == 1);
    }

    private static final int LONG = 29;

    /** Still water between two quays, with houses down to it and small bridges over it. */
    private void canal() {
        Run c = run(2, 41, r.between(-6, 6));
        Quarter o = q[0];
        for (int a = -LONG; a <= LONG; a++) for (int e = -5; e <= 5; e++) {
            int g = o.g(c.x(a, e), c.z(a, e));
            o.use[g] = Math.abs(e) <= 2 && Math.abs(a) < LONG - 2 ? WET : STREET;
        }
        for (int a : new int[]{-LONG + 1, LONG - 1}) for (int e : new int[]{-4, 4}) door(0, c.x(a, e), c.z(a, e), ROW[0]);
        door(0, c.x(0, 4), c.z(0, 4), ROW[0]);
        halls.add(() -> {
            sight("canal", c.x(-LONG + 2, 4), ROW[0] + 2.7, c.z(-LONG + 2, 4), c.x(0, -1), ROW[0] + 3.5, c.z(0, -1));
            for (int a = -LONG; a <= LONG; a++) for (int e = -5; e <= 5; e++) {
                int x = c.x(a, e), z = c.z(a, e);
                boolean wet = Math.abs(e) <= 2 && Math.abs(a) < LONG - 2, bridge = Math.floorMod(a + LONG, 19) >= 8 && Math.floorMod(a + LONG, 19) <= 10;
                if (!wet) {
                    if (Math.abs(e) == 3 || Math.abs(a) == LONG - 2) v.set(x, ROW[0], z, of(TRIM));
                    if (Math.abs(e) == 3 && !bridge && Math.floorMod(a, 5) == 0 && Math.abs(a) < LONG - 3) v.set(x, ROW[0] + 1, z, Math.floorMod(a, 10) == 0 ? of(LAMP) : of(TRIM, SLAB));
                    continue;
                }
                clear(x, ROW[0], z);
                v.put(x, ROW[0] - 1, z, WATER);
                v.put(x, ROW[0] - 2, z, WATER);
                v.put(x, ROW[0] - 3, z, WATER);
                v.set(x, ROW[0] - 4, z, Math.floorMod(a, 9) == 4 && e == 0 ? of(LAMP) : of(FLOOR));
                if (bridge) {
                    int up = ROW[0] + (Math.abs(e) == 2 ? 0 : 1);
                    boolean side = Math.floorMod(a + LONG, 19) != 9;
                    v.set(x, up, z, Math.abs(e) == 2 ? of(FLOOR) : of(FLOOR, FULL));
                    if (Math.abs(e) == 1) v.set(x, up - 1, z, stairTop(TRIM, c.alongX ? e > 0 ? 1 : 3 : e > 0 ? 0 : 2));
                    if (side) v.set(x, up + 1, z, of(TRIM, POST, 0));
                }
            }
        });
    }

    /** A long vaulted hall with niches down both its sides. */
    private void gallery() {
        Run c = run(1, 43, r.between(-6, 6));
        int y = ROW[3], half = 5, long1 = LONG + 2;
        for (int a = -long1 - 2; a <= long1 + 2; a++) for (int e = -half - 3; e <= half + 3; e++) claim(c.x(a, e), c.z(a, e), y - 2, y + 15);
        for (int s = -1; s <= 1; s += 2) {
            door(3, c.x(s * (long1 + 4), 0), c.z(s * (long1 + 4), 0), y);
            door(3, c.x(s * 12, s * (half + 5)), c.z(s * 12, s * (half + 5)), y);
        }
        halls.add(() -> {
            sight("gallery", c.x(-long1 + 2, 2), y + 2.7, c.z(-long1 + 2, 2), c.x(0, -1), y + 5, c.z(0, -1));
            int ax = c.x(-long1 - 2, -half - 3), az = c.z(-long1 - 2, -half - 3), bx = c.x(long1 + 2, half + 3), bz = c.z(long1 + 2, half + 3);
            rock(ax, y - 3, az, bx, y + 17, bz);
            for (int a = -long1 - 3; a <= long1 + 3; a++) for (int e = -half - 4; e <= half + 4; e++) {
                int x = c.x(a, e), z = c.z(a, e), bay = Math.floorMod(a, 8);
                double u = Math.abs(e);
                boolean rib = bay == 4, end = Math.abs(a) > long1;
                double roof = 8 + Math.sqrt(Math.max(0, Solid.sq(half + 0.5) - u * u));
                for (int j = 0; j <= 15; j++) {
                    boolean room = !end && u <= half && j >= 1 && j <= roof, niche = !end && u > half && u <= half + 2 && j >= 1 && j <= (bay == 0 ? 6 : bay == 1 || bay == 7 ? 5 : bay == 2 || bay == 6 ? 4 : 0) && bay != 4;
                    boolean way = u <= 1.5 && end && Math.abs(a) <= long1 + 3 && j >= 1 && j <= (u < 1 ? 5 : 4) || Math.abs(a - 12 * Math.signum(e)) <= 1 && u > half && j >= 1 && j <= 4;
                    if (way) clear(x, y + j, z);
                    else if (room) {
                        if (rib && (u == half || j > roof - 1.2 && u < half)) v.set(x, y + j, z, u == half && j < 8 ? j == 1 ? of(BASE) : of(COLUMN, PILLAR, 0) : of(RIB));
                        else clear(x, y + j, z);
                    } else if (niche) clear(x, y + j, z);
                    else if (j >= 1 && (u <= half + 3 || end)) v.set(x, y + j, z, aged(of(j == 1 ? BASE : j == 7 && u > half ? TRIM : WALL), x, y + j, z, 0.15));
                }
                if (u <= half + 2 || end) v.set(x, y, z, u == 0 || u == 3 && bay != 4 ? of(TRIM) : aged(of(PAVE), x, y, z, 0.2));
                if (!end && u == half + 2 && bay == 0) v.set(x, y + 1, z, unit(52, a, e, 0) < 0.6 ? of(STATUE) : of(TRIM));
                if (!end && u == half + 2 && bay == 0) v.set(x, y + 2, z, unit(52, a, e, 0) < 0.6 ? of(STATUE, POST, 0) : Fix.JAR.of(0));
                if (!end && u == half + 2 && bay == 0 && unit(53, a, e, 0) < 0.8) v.set(x, y + 6, z, of(LAMP));
                if (e == 0 && bay == 4 && !end) v.set(x, y + 13, z, of(LAMP));
            }
            for (int n = 0, a = r.between(-22, -10); n < 2; n++, a += r.between(20, 30)) fall(c.x(a, r.between(-3, 3)), c.z(a, r.between(-3, 3)), y, y + 8, r.range(2.6, 3.8), n == 0 ? VIOLET : BLUE);
        });
    }

    /** A stair as broad as a street that climbs straight through three levels. */
    private void climb() {
        Run c = run(3, 42, r.between(-5, 5));
        int from = ROW[2], rise = ROW[4] - ROW[2], half = 3, flight = STOREY, rest = 6, len = 2 * flight + 3 * rest;
        java.util.function.IntUnaryOperator row = a -> a < rest ? from : a < rest + flight ? from + a - rest + 1 : a < 2 * rest + flight ? from + flight : a < 2 * rest + 2 * flight ? from + a - 2 * rest + 1 : from + rise;
        for (int a = -2; a <= len + 1; a++) for (int e = -half - 2; e <= half + 2; e++) {
            int y = row.applyAsInt(Math.max(0, Math.min(len - 1, a)));
            claim(c.x(a - len / 2, e), c.z(a - len / 2, e), y - 3, y + 11);
        }
        door(2, c.x(-len / 2 - 4, 0), c.z(-len / 2 - 4, 0), from);
        door(4, c.x(len - len / 2 + 3, 0), c.z(len - len / 2 + 3, 0), from + rise);
        int mid = rest + flight + rest / 2 - len / 2;
        door(3, c.x(mid, -half - 4), c.z(mid, -half - 4), from + flight);
        door(3, c.x(mid, half + 4), c.z(mid, half + 4), from + flight);
        halls.add(() -> {
            sight("stair", c.x(2 - len / 2, 1), from + 2.7, c.z(2 - len / 2, 1), c.x(20 - len / 2, 0), from + 20, c.z(20 - len / 2, 0));
            sight("stairdown", c.x(len - 3 - len / 2, 1), from + rise + 2.7, c.z(len - 3 - len / 2, 1), c.x(len - 22 - len / 2, 0), from + rise - 14, c.z(len - 22 - len / 2, 0));
            for (int a = -3; a <= len + 2; a++) for (int e = -half - 3; e <= half + 3; e++) {
                int x = c.x(a - len / 2, e), z = c.z(a - len / 2, e), y = row.applyAsInt(Math.max(0, Math.min(len - 1, a))), b = Math.abs(e);
                boolean end = a < 0 || a >= len, step = !end && a > 0 && row.applyAsInt(a) > row.applyAsInt(a - 1), side = Math.abs(a - len / 2 - mid) <= 1;
                rock(x, y - 4, z, x, y + 13, z);
                double roof = 7 + Math.sqrt(Math.max(0, Solid.sq(half + 0.5) - e * e));
                for (int j = 1; j <= 12; j++) {
                    boolean way = end && b <= 1 && j <= 4 || side && b > half && j <= 4;
                    if (way || !end && b <= half && j <= roof) clear(x, y + j, z);
                    else if (b <= half + 1) v.set(x, y + j, z, aged(of(j < 2 ? BASE : b <= half && Math.floorMod(a, 7) == 0 ? RIB : WALL), x, y + j, z, 0.15));
                }
                if (b > half + 1 && !side && !end) continue;
                v.set(x, y, z, step ? stair(b == half ? TRIM : FLOOR, c.alongX ? 0 : 1) : of(FLOOR));
                v.put(x, y - 1, z, CORE);
                if (!end && b == half + 1 && Math.floorMod(a, 7) == 3 && !side) v.set(x, y + 4, z, of(LAMP));
            }
        });
    }

    /** Towers with a winding stair round an open eye, from one level to the next. */
    private void towers() {
        int[][] t = {{0, 1, 0, 3}, {1, 2, 2, 3}, {3, 4, 0, 1}, {0, 1, 2, 1}};
        for (int[] o : t) {
            // on the diagonals, between the great halls
            int f = axis + o[2], g = f + 1;
            double far = 33 + r.unit() * 7;
            int sx = DX[f & 3] + DX[g & 3], sz = DZ[f & 3] + DZ[g & 3];
            if (o[3] == 1) {
                sx = -sx;
                sz = -sz;
            }
            int x = MID + (int) Math.round(sx * far), z = MID + (int) Math.round(sz * far), y0 = ROW[o[0]], y1 = ROW[o[1]];
            boolean free = true;
            for (int i = -7; i <= 7; i++) for (int k = -7; k <= 7; k++) for (int l = o[0]; l <= o[1]; l++) free &= q[l].use(x + i, z + k) == ROCK;
            if (!free) continue;
            claim(x - 6, z - 6, x + 6, z + 6, y0 - 3, y1 + 9);
            int d = r.below(4);
            door(o[0], x + DX[d] * 8, z + DZ[d] * 8, y0);
            door(o[1], x + DX[d] * 8, z + DZ[d] * 8, y1);
            halls.add(() -> tower(x, z, y0, y1, d));
        }
    }

    private void tower(int x, int z, int y0, int y1, int face) {
        sight("tower" + sights.size(), x + DX[face] * 7, y0 + 2.7, z + DZ[face] * 7, x, y0 + 7, z);
        rock(x - 7, y0 - 3, z - 7, x + 7, y1 + 12, z + 7);
        for (int i = -5; i <= 5; i++) for (int k = -5; k <= 5; k++) for (int y = y0; y <= y1 + 9; y++) {
            int e = Math.max(Math.abs(i), Math.abs(k));
            if (e == 5) v.set(x + i, y, z + k, aged(of(y < y0 + 2 ? BASE : WALL), x + i, y, z + k, 0.15));
            else if (y == y0) v.set(x + i, y, z + k, of(e < 2 ? INLAY : FLOOR));
            else if (y > y1 + 8 - Math.max(0, e - 2)) v.set(x + i, y, z + k, of(WALL));
            else clear(x + i, y, z + k);
        }
        // three blocks broad, once round: it begins and ends at the door
        int steps = 0, n = y1 - y0;
        double from = Math.atan2(DZ[face], DX[face]);
        for (int i = -4; i <= 4; i++) for (int k = -4; k <= 4; k++) {
            int e = Math.max(Math.abs(i), Math.abs(k));
            if (e < 2) continue;
            // how far round, by the square's own measure
            double a = turnOf(Math.atan2(k, i) - from), row = y0 + Math.max(0, Math.min(n, (a - 0.07) / 0.86 * n));
            int y = (int) Math.floor(row + 0.25);
            boolean half = row - y > 0.25;
            if (y > y0) {
                v.set(x + i, y, z + k, of(e == 2 ? TRIM : FLOOR));
                v.set(x + i, y - 1, z + k, e == 2 || y - y0 < 3 ? of(WALL) : of(WALL, SLAB_TOP));
                if (half) v.set(x + i, y + 1, z + k, of(e == 2 ? TRIM : FLOOR, SLAB));
            } else if (half) v.set(x + i, y + 1, z + k, of(FLOOR, SLAB));
            if (e == 2 && y > y0 + 1) v.set(x + i, y + (half ? 2 : 1), z + k, of(TRIM, POST, 0));
        }
        for (int y : new int[]{y0, y1}) for (int e = 4; e <= 7; e++) for (int s = -2; s <= 2; s++) {
            int i = x + DX[face] * e + DZ[face] * s, k = z + DZ[face] * e + DX[face] * s;
            for (int j = 1; j <= 5; j++) if (Math.abs(s) < 2 && j < 5) clear(i, y + j, k);
                else if (e > 4) v.set(i, y + j, k, of(j == 1 ? BASE : TRIM));
            if (Math.abs(s) < 2) v.set(i, y, k, of(FLOOR));
        }
        // a lamp hung down its eye
        int hang = y1 + 8;
        while (hang > y0 + 9 && !whole(x, hang + 1, z)) hang--;
        for (int y = hang; y > y0 + 8; y--) v.set(x, y, z, y > y0 + 9 ? Fix.CHAIN.of() : of(LAMP));
        plant2(x, y0, z);
    }

    private void plant2(int x, int y, int z) {
        for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) {
            v.set(x + i, y, z + k, Fix.MAT.of(BLUE));
            plant(x + i, y + 1, z + k, BLUE);
        }
    }

    // ================================================================================================ the dens

    /** How far from the middle of a den one's steps are felt in it, and how far below its rim: no lane but its own leads through there. */
    private static final int FELT = 15;

    /** Finds room for a few dens: old round rooms a little off the lanes, whose floors a vent has burst since. */
    private void lairs() {
        int want = r.between(3, 5);
        List<int[]> had = new ArrayList<>();
        for (int tries = 0; tries < 900 && had.size() < want; tries++) {
            int k = had.isEmpty() ? 0 : r.pick(5, 3, 1.5, 0.4, 0.4);
            double a = r.unit() * 2 * Math.PI, far = r.range(26, 66);
            int x = MID + (int) (Math.cos(a) * far), z = MID + (int) (Math.sin(a) * far);
            if (in(x, z, ROW[k]) < 14) continue;
            boolean free = true;
            for (int[] o : had) free &= Math.hypot(o[1] - x, o[2] - z) > (Math.abs(o[0] - k) <= 2 ? 44 : 20);
            for (int[] g : gates) free &= g[0] != k || Math.min(Math.hypot(g[1] - x, g[2] - z), Math.hypot(g[3] - x, g[4] - z)) > FELT + 6;
            for (int l = Math.max(0, k - 2); l <= k && free; l++) for (int i = -FELT; i <= FELT && free; i++) for (int j = -FELT; j <= FELT && free; j++)
                if (Math.hypot(i, j) <= FELT) free = q[l].use(x + i, z + j) == ROCK;
            for (int[] d : doors) free &= d[0] > k || d[0] < k - 2 || Math.hypot(d[1] - x, d[2] - z) > FELT + 2;
            if (!free) continue;
            // its way in, from the side the city lies on
            double way = 0, best = 99;
            for (int n = 0; n < 12; n++) {
                double w = n * Math.PI / 6 + 0.1, ex = x + Math.cos(w) * (FELT + 4), ez = z + Math.sin(w) * (FELT + 4);
                double v = Math.hypot(ex - MID, ez - MID) / 20 + r.unit();
                if (q[k].use((int) ex, (int) ez) != ROCK || in(ex, ez, ROW[k]) < 9) v += 50;
                if (v < best) {
                    best = v;
                    way = w;
                }
            }
            if (best > 40) continue;
            int colour = had.size() % 3 == 0 ? VIOLET : had.size() % 3 == 1 ? MAGENTA : BLUE;
            had.add(new int[]{k, x, z});
            for (int l = Math.max(0, k - 2); l <= k; l++) for (int i = -FELT; i <= FELT; i++) for (int j = -FELT; j <= FELT; j++)
                if (Math.hypot(i, j) <= FELT + 0.5 && q[l].on(x + i, z + j)) q[l].use[q[l].g(x + i, z + j)] = TAKEN;
            double to = way, tc = Math.cos(way), ts = Math.sin(way);
            for (int i = -FELT - 4; i <= FELT + 4; i++) for (int j = -FELT - 4; j <= FELT + 4; j++) {
                double along = i * tc + j * ts, off = Math.abs(i * ts - j * tc);
                if (along > 0 && along < FELT + 3 && off <= 3.2 && q[k].on(x + i, z + j)) q[k].use[q[k].g(x + i, z + j)] = TAKEN;
            }
            door(k, x + (int) Math.round(tc * (FELT + 4)), z + (int) Math.round(ts * (FELT + 4)), ROW[k]);
            halls.add(() -> lair(k, x, z, to, colour));
        }
    }

    /** The vent is as Depths' chimney spiders want one: a mouth their body sinks into, a rim their spines find, and room over it to climb out. */
    private void lair(int k, int x, int z, double way, int colour) {
        int y0 = ROW[k] - 1, b = FELT + 3, tall = 5;
        double c = Math.cos(way), s = Math.sin(way), flue = 1.6;
        for (int i = -b; i <= b; i++) for (int j = -b; j <= b; j++) {
            double d = Math.hypot(i, j), a = Math.atan2(j, i), wide = 9.3 + 0.8 * rough.rough(Math.cos(a) * 1.6 + x, Math.sin(a) * 1.6 + z);
            int px = x + i, pz = z + j;
            if (d > FELT + 1) continue;
            rock(px, y0 - 5, pz, px, y0 + 17, pz);
            double roof = y0 + 5.5 + 10.3 * Math.sqrt(Math.max(0, 1 - Solid.sq(d / wide))) + rough.rough(px / 3.0, pz / 3.0 + 50);
            boolean built = rough.rough(Math.cos(a) * 1.3 + z, Math.sin(a) * 1.3 + x) > -0.25;
            if (d < wide) {
                for (int y = y0 + 1; y < roof; y++) clear(px, y, pz);
                double n = patch.rough(px / 3.5, pz / 3.5 + 90);
                v.set(px, y0, pz, d < 7 && n > 0.25 - (7 - d) * 0.1 ? (d < 5.6 ? Fix.MAT : Fix.THIN_MAT).of(colour) : n < -0.05 ? of(NATIVE) : aged(of(d > wide - 1.4 ? TRIM : PAVE), px, y0, pz, 0.4));
            } else if (d < wide + 1.5 && built) for (int y = y0; y <= y0 + 6 + (int) (2 * rough.rough(px / 2.0, pz / 2.0)); y++)
                v.set(px, y, pz, aged(of(y <= y0 + 1 ? BASE : y == y0 + 5 ? TRIM : WALL), px, y, pz, 0.5));
        }
        // the passage in: whole at its far end, and the nearer the den the more of it is bare rock and beads of light
        for (int i = -b - 1; i <= b + 1; i++) for (int j = -b - 1; j <= b + 1; j++) {
            double along = i * c + j * s, off = Math.abs(i * s - j * c + 0.6 * Math.sin(along * 0.5)), d = Math.hypot(i, j);
            int px = x + i, pz = z + j;
            if (along < 7.5 || along > FELT + 3.4 || off > 3.2) continue;
            boolean end = along > FELT + 1.6;
            if (off <= 1.6) {
                int high = off < 1 ? 4 : 3;
                if (d >= 8) {
                    boolean step = along < 9.6;
                    if (!step) v.set(px, y0 + 1, pz, aged(of(along > 12 || unit(71, px, 0, pz) < 0.5 ? PAVE : CORE), px, y0 + 1, pz, 0.4));
                    else if (air(px, y0 + 1, pz) || part(v.get(px, y0 + 1, pz)) != VOID) v.set(px, y0 + 1, pz, along < 8.6 ? of(FLOOR, SLAB) : of(FLOOR));
                }
                for (int y = y0 + 2; y <= y0 + 1 + high; y++) clear(px, y, pz);
                if (end) for (int y = y0 + 2 + high; y <= y0 + 6; y++) v.set(px, y, pz, of(TRIM));
            } else if (d > 8.5) for (int y = y0 + 1; y <= y0 + 6; y++) {
                if (air(px, y, pz)) continue;
                double u = unit(72, px, y, pz), near = (FELT + 3 - along) / 10;
                v.set(px, y, pz, end ? of(y == y0 + 1 ? BASE : TRIM) : u < 0.16 * near && off < 2.7 ? Fix.BEADS.of(colour) : u > near ? aged(of(WALL), px, y, pz, 0.5) : of(NATIVE));
            }
        }
        vent(x, y0, z, tall, flue, 1.6, colour);
        // what is left of those who came before
        for (int n = 0, set = 0; n < 60 && set < 9; n++) {
            double a = r.unit() * 6.283, d = r.range(5.2, 8.2);
            int i = x + (int) Math.round(Math.cos(a) * d), j = z + (int) Math.round(Math.sin(a) * d);
            if (!air(i, y0 + 1, j) || !whole(i, y0, j) && !solidMat(i, y0, j)) continue;
            v.set(i, y0 + 1, j, set < 6 ? Fix.BONE.of(r.between(1, 2)) : of(set == 6 ? RUBBLE : WALL, set == 8 ? FULL : SLAB));
            set++;
        }
        for (int n = 0; n < 26; n++) {
            double a = r.unit() * 6.283, d = r.range(4.8, 8.4);
            spike(x + (int) Math.round(Math.cos(a) * d), z + (int) Math.round(Math.sin(a) * d), y0 + 4, y0 + 16, r.between(1, 4));
        }
        // and two chests on the far side, a stone with a rune in the vent before them
        for (int n = 0, set = 0; n < 40 && set < 2; n++) {
            double a = way + Math.PI + (n % 2 == 0 ? 1 : -1) * (0.35 + n * 0.02);
            for (double d = 9.5; d > 6; d -= 0.5) {
                int i = x + (int) Math.round(Math.cos(a) * d), j = z + (int) Math.round(Math.sin(a) * d);
                if (!air(i, y0 + 1, j) || !air(i, y0 + 2, j) || !whole(i, y0, j) && !solidMat(i, y0, j)) continue;
                v.set(i, y0 + 1, j, Fix.CHEST.of(Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? Math.cos(a) > 0 ? 2 : 0 : Math.sin(a) > 0 ? 3 : 1));
                chests.add(new Chest(i, y0 + 1, j, "esoterra_spires:chests/gardens_den"));
                set++;
                break;
            }
        }
        rune(x, y0 + 2, z, way + Math.PI);
        dens.add(new Den(x + 0.5, z + 0.5, y0, y0 + tall, flue, colour, c, s));
    }

    /** A stone with a rune in the side of a vent. */
    private void rune(int x, int y, int z, double way) {
        for (double d = 6; d > 1; d -= 0.4) {
            int i = x + (int) Math.round(Math.cos(way) * d), k = z + (int) Math.round(Math.sin(way) * d);
            if (!whole(i, y, k) && !Fix.is(v.get(i, y, k), Fix.BEADS)) continue;
            v.set(i, y, k, Fix.RUNE_GARDENS.of());
            return;
        }
    }

    /** Black dripstone hung from the rock over a place, if that lies between two rows. */
    private void spike(int x, int z, int lo, int hi, int long1) {
        int y = lo;
        if (!air(x, y, z)) return;
        while (y < hi && air(x, y + 1, z)) y++;
        if (part(v.get(x, y + 1, z)) != NATIVE || !air(x, y - long1 - 2, z)) return;
        for (int n = 0; n < long1; n++) v.set(x, y - n, z, Fix.SPIKE.of(n == long1 - 1 ? 0 : n == long1 - 2 ? 1 : n == 0 ? 3 : 2));
    }

    // ================================================================================================ where the caves come in

    /** Asks the land where caves touch the city's skin near one of its levels, and makes a gate of the best of them. */
    private void mouths() {
        List<int[]> all = new ArrayList<>();
        for (int k = 0; k < LEVELS; k++) for (int n = 0; n < 150; n++) {
            double a = n * 2 * Math.PI / 150, c = Math.cos(a), s = Math.sin(a), e = in(MID, MID, ROW[k]);
            // out along the ray to the skin
            while (e < 95 && in(MID + c * e, MID + s * e, ROW[k]) > -1.5) e += 1;
            int x = (int) (MID + c * e), z = (int) (MID + s * e);
            for (int y = ROW[k] + 8; y >= ROW[k] - 9; y--) {
                if (!cave(x, y + 1, z) || !cave(x, y + 2, z) || !cave(x, y + 3, z) || cave(x, y, z)) continue;
                // how open it is out there: the more, the better the gate
                int open = 0;
                for (int o = 2; o <= 20; o += 3) for (int t = -2; t <= 2; t++) if (cave((int) (MID + Math.cos(a + t * 0.05) * (e + o)), y + 2, (int) (MID + Math.sin(a + t * 0.05) * (e + o)))) open++;
                if (open >= 8) all.add(new int[]{k, x, z, y, open + r.below(5)});
                break;
            }
        }
        all.sort((a, b) -> b[4] - a[4]);
        int[] had = new int[LEVELS];
        for (int[] m : all) {
            if (gates.size() >= 11 || had[m[0]] >= 3) continue;
            boolean apart = true;
            for (int[] g : gates) apart &= Math.hypot(g[3] - m[1], g[4] - m[2]) > (g[0] == m[0] ? 55 : 24);
            if (!apart) continue;
            // the lane ends some way in, and a passage goes on from there to the cave
            double dx = MID - m[1], dz = MID - m[2], l = Math.hypot(dx, dz), deep = 9 + 1.6 * Math.abs(m[3] - ROW[m[0]]);
            int x = (int) (m[1] + dx / l * deep), z = (int) (m[2] + dz / l * deep);
            if (q[m[0]].use(x, z) != ROCK) continue;
            gates.add(new int[]{m[0], x, z, m[1], m[2], m[3]});
            door(m[0], x, z, ROW[m[0]]);
            had[m[0]]++;
        }
    }

    private boolean cave(int x, int y, int z) { return !land.rock(x0 + x, y0 + y, z0 + z); }

    /** From the end of a lane out into a cave: a passage, and in the cave's side a front of dressed stone. */
    private void gate(int[] g) {
        int k = g[0], y1 = q[k].y(g[1], g[2]), y2 = g[5], vx = g[3] - g[1], vz = g[4] - g[2];
        int f = Math.abs(vx) >= Math.abs(vz) ? vx > 0 ? 0 : 2 : vz > 0 ? 1 : 3, ax = g[3] - 6 * DX[f], az = g[4] - 6 * DZ[f];
        sight("gate" + sights.size(), g[3] + DX[f] * 13 + DZ[f] * 3, y2 + 4, g[4] + DZ[f] * 13 + DX[f] * 3, g[3], y2 + 6, g[4]);
        passage(k, g[1], g[2], y1, ax, az, y2, false);
        passage(k, ax, az, y2, g[3], g[4], y2, true);
        front(k, g[3], g[4], y2, f);
    }

    private void passage(int k, int x1, int z1, int y1, int x2, int z2, int y2, boolean last) {
        double len = Math.max(1, Math.hypot(x2 - x1, z2 - z1)), dx = (x2 - x1) / len, dz = (z2 - z1) / len;
        int b = 5;
        for (int x = Math.min(x1, x2) - b; x <= Math.max(x1, x2) + b; x++) for (int z = Math.min(z1, z2) - b; z <= Math.max(z1, z2) + b; z++) {
            double at = (x - x1) * dx + (z - z1) * dz, off = Math.hypot((x - x1) - dx * Math.max(0, Math.min(len, at)), (z - z1) - dz * Math.max(0, Math.min(len, at)));
            if (off > 3.6 || last && at > len + 0.4 || q[k].use(x, z) == TAKEN || x < 0 || z < 0 || x >= S || z >= S) continue;
            double t = Math.max(0, Math.min(1, at / len)), row = y1 + (y2 - y1) * t;
            int y = (int) Math.floor(row + 0.5);
            boolean half = row - y > 0.24, inner = q[k].walked(x, z);
            if (off <= 1.9) {
                v.set(x, y, z, aged(of(FLOOR), x, y, z, 0.3));
                v.put(x, y - 1, z, CORE);
                for (int j = 1; j <= (off < 1 ? 5 : 4); j++) clear(x, y + j, z);
                if (half) v.set(x, y + 1, z, of(FLOOR, SLAB));
            }
            if (!inner) for (int j = off <= 1.9 ? off < 1 ? 6 : 5 : -1; j <= 7; j++) if (v.get(x, y + j, z) == 0 || part(v.get(x, y + j, z)) == NATIVE) {
                boolean bare = rough.rough(x / 3.5, (y + j) / 3.5, z / 3.5) > 0.3;
                v.set(x, y + j, z, bare ? of(NATIVE) : aged(of(j <= 1 ? BASE : WALL), x, y + j, z, 0.25));
            }
        }
    }

    /** A gate's front: a high arch between columns, with a niche to either side and a gable over it, steps before it and lamps beside them. */
    private void front(int k, int x, int z, int y, int f) {
        for (int e = -7; e <= 7; e++) for (int a = -2; a <= 7; a++) {
            int px = x + DX[f] * a - DZ[f] * e, pz = z + DZ[f] * a + DX[f] * e, u = Math.abs(e);
            if (px < 0 || pz < 0 || px >= S || pz >= S || q[k].use(px, pz) == TAKEN) continue;
            int head = u <= 6 ? 12 - (u + 1) / 2 : 6;
            if (a >= 1) {
                // room before it, and steps down to the cave's floor
                int step = y - (a - 1) / 2;
                if (u <= 5) {
                    for (int j = step + 1; j <= y + 10 - a / 2; j++) if (v.get(px, j, pz) == 0 || part(v.get(px, j, pz)) == NATIVE) clear(px, j, pz);
                    if (u <= 4 && a <= 6) for (int j = step; j > step - 7; j--) {
                        if (j < step && !cave(px, j, pz)) break;
                        v.set(px, j, pz, j == step ? unit(91, px, j, pz) < 0.2 ? of(NATIVE) : a > 1 && (a & 1) == 1 ? of(FLOOR) : aged(of(u == 4 ? TRIM : PAVE), px, j, pz, 0.4) : of(j < step - 2 ? NATIVE : BASE));
                    }
                }
                if (a == 1 && (u == 3 || u == 6) && step == y) for (int j = 1; j <= (u == 3 ? 8 : 5); j++) if (!(u == 6 && e > 0 && j > 3)) v.set(px, y + j, pz, j == 1 ? of(BASE) : j == (u == 3 ? 8 : 5) ? of(ORN) : of(COLUMN, PILLAR, 0));
                if (a == 3 && u == 4) {
                    v.set(px, step + 1, pz, of(TRIM));
                    v.set(px, step + 2, pz, of(LAMP));
                }
                continue;
            }
            boolean gone = rough.rough(px / 3.0, (y + head) / 3.0, pz / 3.0) > 0.25;
            for (int j = 0; j <= head - (gone ? 2 : 0); j++) {
                boolean open = j >= 1 && (u <= 1 ? j <= 6 : u == 2 && j <= 5), niche = a == 0 && (u == 4 || u == 5) && j >= 2 && j <= (u == 4 ? 6 : 5);
                if (open) clear(px, y + j, pz);
                else if (niche) v.set(px, y + j, pz, j == 2 && u == 4 ? of(STATUE) : j == 3 && u == 4 ? of(STATUE, POST, 0) : of(VOID));
                else if (a == 0 || v.get(px, y + j, pz) == 0 || part(v.get(px, y + j, pz)) == NATIVE)
                    v.set(px, y + j, pz, aged(of(j == 0 ? FLOOR : j == 1 ? BASE : j == head ? TRIM : u <= 3 && j <= 7 ? TRIM : j == 9 && u == 0 ? ORN : WALL), px, y + j, pz, 0.35));
            }
            if (a == -1 && u == 0) v.set(px, y + 7, pz, of(LAMP));
        }
    }

    /** Where a piece of a hall's roof has come down: a hole over a place, what fell in a heap under it, and light things grown over that. */
    private void fall(int x, int z, int floor, int from, double rad, int colour) {
        int b = (int) Math.ceil(rad) + 1;
        for (int i = -b; i <= b; i++) for (int j = -b; j <= b; j++) {
            double d = Math.hypot(i, j) / rad + 0.4 * rough.rough((x + i) / 2.5, (z + j) / 2.5);
            if (d > 1) continue;
            int px = x + i, pz = z + j, y = from;
            while (y < from + 14 && air(px, y, pz)) y++;
            int up = y + (d < 0.6 ? 3 : 2) + (unit(95, px, y, pz) < 0.4 ? 1 : 0);
            for (; y <= up; y++) if (stone(v.get(px, y, pz)) || part(v.get(px, y, pz)) == NATIVE) clear(px, y, pz);
            for (int o = 0; o < 2; o++) if (v.get(px, up + 1 + o, pz) == 0 || stone(v.get(px, up + 1 + o, pz))) v.put(px, up + 1 + o, pz, NATIVE);
            int heap = (int) Math.round((1 - d) * 2.6 * unit(96, px, 0, pz) + 0.3);
            for (int o = 1; o <= heap && air(px, floor + o, pz); o++) v.set(px, floor + o, pz, of(o == heap && unit(97, px, o, pz) < 0.5 ? TRIM : unit(98, px, o, pz) < 0.5 ? RUBBLE : WALL, o == heap && unit(99, px, o, pz) < 0.45 ? SLAB : FULL));
        }
        film(x, floor + 1, z, rad * 0.8, colour);
    }

    // ================================================================================================ lanes, courts, and the ground

    private void lanes(int k) {
        Quarter o = q[k];
        Noise hard = new Noise(r.next());
        // lanes wind, but come straight up to the halls and their doors, and else keep off the halls
        double[] sway = far(k, true, 0.55, 5), off = far(k, false, 1, 4);
        lanes[k] = new Warren(o, g -> {
            int x = g / S, z = g % S;
            if (o.use[g] == TAKEN || o.use[g] == WET || in(x, z, ROW[k]) < 8) return -1;
            if (off[g] < 3) {
                double by = 9;
                for (int[] d : doors) if (d[0] == k) by = Math.min(by, Math.max(Math.abs(d[1] - x), Math.abs(d[2] - z)));
                if (by > 4) return -1;
            }
            return 0.7 + 1.5 * hard.rough(x / 15.0, z / 15.0);
        }, (x, z) -> sway[o.g(x, z)] * hard.at(x / 13.0 + 50, z / 13.0), (x, z) -> sway[o.g(x, z)] * hard.at(x / 13.0 - 50, z / 13.0));
        Warren w = lanes[k];
        for (int x = 0; x < S; x++) for (int z = 0; z < S; z++) if (o.walked(x, z)) w.join(x, z);
        List<int[]> ends = new ArrayList<>();
        for (int[] d : doors) if (d[0] == k) ends.add(d);
        // the first lane joins the two doors that lie farthest from each other; the others run to whatever is there
        int[] a = null, b = null;
        double most = -1;
        for (int[] p : ends) for (int[] t : ends) if (Math.hypot(p[1] - t[1], p[2] - t[2]) > most) {
            most = Math.hypot(p[1] - t[1], p[2] - t[2]);
            a = p;
            b = t;
        }
        if (a == null) return;
        for (int[] d : ends) for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) if (o.on(d[1] + i, d[2] + j) && o.use(d[1] + i, d[2] + j) != WET) o.use[o.g(d[1] + i, d[2] + j)] = LANE;
        int goal = w.node(b[1], b[2]);
        w.dig(a[1], a[2], 4, STREET, n -> n == goal);
        for (int[] d : ends) if (d != a && d != b) w.dig(d[1], d[2], r.chance(0.35) ? 4 : 3, r.chance(0.35) ? STREET : LANE, w::joined);
        // and lanes to wherever nobody has been
        for (int tries = 0, made = 0; tries < 400 && made < 17; tries++) {
            int x = r.between(12, S - 13), z = r.between(12, S - 13), n = w.node(x, z);
            if (!w.open(n) || w.joined(n) || near(o, x, z, made < 9 ? 15 : 10)) continue;
            if (w.dig(x, z, r.chance(0.3) ? 2 : 3, LANE, w::joined)) {
                made++;
                // a court at its end, or a second way out so that one need not turn back
                if (r.chance(0.4)) court(k, x, z, r.between(3, 5));
                else {
                    int start = n;
                    w.dig(x, z, r.chance(0.5) ? 2 : 3, LANE, j -> w.joined(j) && Math.hypot(w.x(j) - w.x(start), w.z(j) - w.z(start)) > 26);
                }
            }
        }
        knit(o);
        // the ground on either side of the lanes, in quarters; between those the lanes are only tunnels
        Noise built = new Noise(r.next());
        int[] far = new int[S * S];
        java.util.Arrays.fill(far, 99);
        java.util.ArrayDeque<Integer> next = new java.util.ArrayDeque<>();
        for (int g = 0; g < far.length; g++) if (o.walked(g / S, g % S)) {
            far[g] = 0;
            next.add(g);
        }
        while (!next.isEmpty()) {
            int g = next.poll(), x = g / S, z = g % S;
            if (far[g] >= 15) continue;
            for (int f = 0; f < 4; f++) {
                int i = x + DX[f], j = z + DZ[f];
                if (!o.on(i, j) || far[o.g(i, j)] <= far[g] + 1 || o.use(i, j) != ROCK || in(i, j, ROW[k]) < 5) continue;
                far[o.g(i, j)] = far[g] + 1;
                next.add(o.g(i, j));
            }
        }
        for (int g = 0; g < far.length; g++) if (o.use[g] == ROCK && far[g] <= 14 && built.rough((g / S) / 22.0, (g % S) / 22.0) > -0.42) o.use[g] = FREE;
    }

    /** How far each column lies from what is taken already, and from the doors too, times something and no more than something. */
    private double[] far(int k, boolean ends, double each, double most) {
        Quarter o = q[k];
        double[] a = new double[S * S];
        java.util.Arrays.fill(a, most);
        java.util.ArrayDeque<Integer> next = new java.util.ArrayDeque<>();
        for (int g = 0; g < a.length; g++) if (o.use[g] != ROCK) {
            a[g] = 0;
            next.add(g);
        }
        if (ends) for (int[] d : doors) if (d[0] == k) for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) if (o.on(d[1] + i, d[2] + j)) {
            a[o.g(d[1] + i, d[2] + j)] = 0;
            next.add(o.g(d[1] + i, d[2] + j));
        }
        while (!next.isEmpty()) {
            int g = next.poll(), x = g / S, z = g % S;
            for (int f = 0; f < 4; f++) {
                int i = x + DX[f], j = z + DZ[f];
                if (!o.on(i, j) || a[o.g(i, j)] <= a[g] + each) continue;
                a[o.g(i, j)] = a[g] + each;
                next.add(o.g(i, j));
            }
        }
        return a;
    }

    /** Joins whatever lanes do not meet yet, the nearest way through the rock. */
    private void knit(Quarter o) {
        for (int round = 0; round < 12; round++) {
            int[] from = new int[S * S];
            java.util.Arrays.fill(from, -1);
            java.util.ArrayDeque<Integer> next = new java.util.ArrayDeque<>();
            int first = 0;
            while (first < from.length && !Quarter.trodden(o.use[first])) first++;
            if (first == from.length) return;
            from[first] = first;
            next.add(first);
            // all that hangs together with the first
            List<Integer> all = new ArrayList<>();
            while (!next.isEmpty()) {
                int g = next.poll();
                all.add(g);
                for (int f = 0; f < 4; f++) {
                    int i = g / S + DX[f], j = g % S + DZ[f];
                    if (!o.walked(i, j) || from[o.g(i, j)] >= 0) continue;
                    from[o.g(i, j)] = first;
                    next.add(o.g(i, j));
                }
            }
            for (int g : all) from[g] = g;
            next.addAll(all);
            int end = -1;
            while (!next.isEmpty() && end < 0) {
                int g = next.poll();
                for (int f = 0; f < 4 && end < 0; f++) {
                    int i = g / S + DX[f], j = g % S + DZ[f];
                    if (!o.on(i, j) || from[o.g(i, j)] >= 0 || o.use(i, j) == TAKEN || o.use(i, j) == WET) continue;
                    from[o.g(i, j)] = g;
                    if (o.walked(i, j)) end = o.g(i, j);
                    else next.add(o.g(i, j));
                }
            }
            if (end < 0) return;
            for (int g = end; from[g] != g; g = from[g]) for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
                byte u = o.use(g / S + i, g % S + j);
                if ((u == ROCK || u == FREE) && o.on(g / S + i, g % S + j)) o.use[o.g(g / S + i, g % S + j)] = LANE;
            }
        }
    }

    private static boolean near(Quarter o, int x, int z, int far) {
        for (int i = -far; i <= far; i += 2) for (int j = -far; j <= far; j += 2) if (o.walked(x + i, z + j)) return true;
        return false;
    }

    private void court(int k, int x, int z, int rad) {
        Quarter o = q[k];
        courts.add(new int[]{k, x, z, rad});
        for (int i = -rad; i <= rad; i++) for (int j = -rad; j <= rad; j++) {
            byte u = o.use(x + i, z + j);
            if (u != TAKEN && u != WET && Math.hypot(i, j) < rad + 0.6 + rough.rough((x + i) / 3.0, (z + j) / 3.0)) o.use[o.g(x + i, z + j)] = COURT;
        }
    }

    private void level(int k) {
        for (int x = 0; x < S; x++) for (int z = 0; z < S; z++) q[k].y[q[k].g(x, z)] = (short) (q[k].use(x, z) == WET ? ROW[k] : lie(k, x, z));
    }

    /** Ground nobody built on stays rock, but for a strip along the lanes. */
    private void fill(int k) {
        Quarter o = q[k];
        List<Integer> open = new ArrayList<>();
        for (int x = 0; x < S; x++) for (int z = 0; z < S; z++) {
            int g = o.g(x, z);
            if (o.use[g] != FREE || o.own[g] != 0) continue;
            boolean by = false;
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) by |= o.walked(x + i, z + j);
            if (by) open.add(g);
            else o.use[g] = ROCK;
        }
        for (int g : open) o.use[g] = LANE;
    }

    private void ground(int k) {
        Quarter o = q[k];
        for (int x = 0; x < S; x++) for (int z = 0; z < S; z++) {
            int g = o.g(x, z);
            byte u = o.use[g];
            if (u == TAKEN || u == ROCK) continue;
            int y = o.y[g];
            // under a quarter the rock lies high; a tunnel is as low as people could stand
            boolean low = Quarter.trodden(u) && u != COURT && !beside(o, x, z);
            int roof = low ? y + (o.walked(x - 1, z) && o.walked(x + 1, z) && o.walked(x, z - 1) && o.walked(x, z + 1) ? 5 : 4) : (int) Math.round(ROW[k] + 14.4 + 1.3 * rough.rough(x / 7.0, k * 9, z / 7.0));
            o.roof[g] = (short) roof;
            for (int j = Math.min(y, ROW[k]) - 3; j < y; j++) v.put(x, j, z, NATIVE);
            for (int j = y + 1; j <= roof; j++) clear(x, j, z);
            for (int j = roof + 1; j <= roof + 3; j++) if (!air(x, j, z)) v.put(x, j, z, NATIVE);
            v.set(x, y, z, u == FREE ? of(CORE) : aged(of(PAVE), x, y, z, 0.3));
        }
        // the sides of what was dug are rock, where no cave lies behind them
        for (int x = 1; x < S - 1; x++) for (int z = 1; z < S - 1; z++) {
            if (o.use(x, z) != ROCK) continue;
            boolean side = false;
            for (int i = -2; i <= 2 && !side; i++) for (int j = -2; j <= 2 && !side; j++) side = o.use(x + i, z + j) != ROCK && o.use(x + i, z + j) != TAKEN;
            if (side) for (int j = ROW[k] - 5; j <= ROW[k] + 18; j++) if (v.get(x, j, z) == 0) v.put(x, j, z, NATIVE);
        }
    }

    private static boolean beside(Quarter o, int x, int z) {
        for (int i = -4; i <= 4; i++) for (int j = -4; j <= 4; j++) {
            byte u = o.use(x + i, z + j);
            if (u == FREE || u == COURT || u == WET) return true;
        }
        return false;
    }

    // ================================================================================================ what the lanes look like

    private void dress(int k) {
        Quarter o = q[k];
        // half steps where a lane climbs
        for (int x = 1; x < S - 1; x++) for (int z = 1; z < S - 1; z++) {
            if (!o.walked(x, z)) continue;
            int y = o.y(x, z);
            for (int f = 0; f < 4; f++) if (o.walked(x + DX[f], z + DZ[f]) && o.y(x + DX[f], z + DZ[f]) == y - 1 && whole(x, y, z)) {
                v.set(x, y, z, stair(PAVE, f + 2));
                break;
            }
        }
        // the rock beside a lane was faced with stone, higher here and lower there, with a lamp in it now and then
        for (int x = 1; x < S - 1; x++) for (int z = 1; z < S - 1; z++) {
            if (o.use(x, z) != ROCK) continue;
            int at = -1, y = 0;
            for (int f = 0; f < 4; f++) if (o.walked(x + DX[f], z + DZ[f])) {
                at = f;
                y = o.y(x + DX[f], z + DZ[f]);
            }
            if (at < 0) continue;
            int roof = o.roof[o.g(x + DX[at], z + DZ[at])];
            double n = rough.rough(x / 6.0, z / 6.0);
            int up = roof - y <= 5 ? n > -0.35 ? roof - y : 1 : (int) Math.round(4 + 5 * n);
            for (int j = 1; j <= Math.min(up, roof - y); j++) v.set(x, y + j, z, aged(of(j == 1 ? BASE : j == up && roof - y > 5 ? TRIM : rough.rough(x / 2.5, y + j, z / 2.5) < -0.35 ? CORE : WALL), x, y + j, z, 0.25));
            if (Math.floorMod(x * 3 + z * 5, 23) == 0 && up >= 3) v.set(x, y + 3, z, of(LAMP));
        }
    }

    // ================================================================================================ what grows there now

    private int colourAt(int k, int x, int z) {
        double n = wide.at(x / 38.0, k * 1.7, z / 38.0);
        return n < -0.07 ? VIOLET : n < 0.13 ? MAGENTA : BLUE;
    }

    /** The highest row a thing could stand on at a column between two rows with room over it, or less than nothing. */
    private int top(int x, int z, int from, int to) {
        for (int y = from; y >= to; y--) if (air(x, y + 1, z) && air(x, y + 2, z) && solid(x, y, z)) return y;
        return -99;
    }

    /** A film of light that has crept over the ground about a place, with what grows on it. */
    private void film(int x, int y, int z, double rad, int colour) {
        int b = (int) Math.ceil(rad) + 1;
        for (int i = -b; i <= b; i++) for (int k = -b; k <= b; k++) {
            double d = Math.hypot(i, k) / rad + 0.35 * patch.rough((x + i) / 3.0, (z + k) / 3.0);
            if (d > 1) continue;
            int t = top(x + i, z + k, y + 2, y - 2);
            if (t < 0 || !whole(x + i, t, z + k) || part(v.get(x + i, t, z + k)) == LAMP) continue;
            v.set(x + i, t, z + k, (d < 0.72 ? Fix.MAT : Fix.THIN_MAT).of(colour));
            if (d < 0.9) plant(x + i, t + 1, z + k, colour);
        }
    }

    private void grow(int k) {
        Quarter o = q[k];
        for (int[] c : courts) if (c[0] == k) {
            int y = o.y(c[1], c[2]), roof = o.roof[o.g(c[1], c[2])], colour = colourAt(k, c[1], c[2]);
            film(c[1], y, c[2], c[3] - 0.6, colour);
            int room = roof - y - 4;
            if (c[3] >= 4 && room >= 6) cap(c[1], y + 1, c[2], Math.min(room, r.between(6, 9)), r.range(2.4, 3.6), colour);
        }
        // in houses that fell in
        for (Quarter.Plot p : o.plots) {
            if (p == null || p.harm < 0.36 || !r.chance(0.4)) continue;
            int x = (int) p.mx(), z = (int) p.mz(), colour = colourAt(k, x, z);
            film(x, p.floor, z, r.range(1.8, 3.4), colour);
            int free = 0;
            while (free < 12 && air(x, p.floor + 3 + free, z)) free++;
            if (p.least() >= 7 && free >= 7 && r.chance(0.6)) cap(x, p.floor + 1, z, r.between(6, free), r.range(2, 3), colour);
        }
        // stars under the rock: glowworms and their threads; and in other places black dripstone
        for (int x = 2; x < S - 2; x++) for (int z = 2; z < S - 2; z++) {
            byte u = o.use(x, z);
            if (u == ROCK || u == TAKEN) continue;
            int roof = o.roof[o.g(x, z)], y = o.y(x, z);
            if (!air(x, roof, z) || part(v.get(x, roof + 1, z)) != NATIVE) continue;
            double n = patch.at(x / 13.0 + 7, k * 5, z / 13.0), h = unit(81, x, k, z);
            if (roof - y <= 6) {
                if (n > 0.1 && h < 0.09) v.set(x, roof, z, Fix.GLOWWORMS.of(r.below(3)));
                continue;
            }
            if (n > 0.05 && h < 0.16 * Math.min(1, n * 3)) {
                int l = r.pick(3, 3, 2, 1);
                while (l > 0 && !air(x, roof - l - 3, z)) l--;
                if (l == 0) v.set(x, roof, z, Fix.GLOWWORMS.of(r.below(3)));
                for (int j = 0; j < l; j++) v.set(x, roof - j, z, j == l - 1 ? Fix.THREAD_TIP.of() : Fix.THREAD.of());
            } else if (n > 0.02 && h > 0.86) v.set(x, roof, z, Fix.GLOWWORMS.of(r.below(3)));
            else if (n < -0.2 && h < 0.1) spike(x, z, roof - 1, roof + 1, r.between(1, 4));
        }
    }

    // ================================================================================================ light

    private Light lum;

    /** What light a thing gives. */
    private static int glow(int c) {
        int p = part(c);
        if (p == LAMP) return 15;
        if (p != FIX) return 0;
        if (Fix.is(c, Fix.MAT)) return 9;
        if (Fix.is(c, Fix.THIN_MAT)) return 6;
        if (Fix.is(c, Fix.CAP) || Fix.is(c, Fix.CAP_RIM)) return 12;
        if (Fix.is(c, Fix.CROWN)) return 15;
        if (Fix.is(c, Fix.BEADS)) return 11;
        if (Fix.is(c, Fix.GLOWWORMS)) return 5 + 2 * (arg(c) & 3);
        if (Fix.is(c, Fix.CANDLES)) return 3 + 3 * (arg(c) & 3);
        return Fix.is(c, Fix.CRYSTAL) || Fix.is(c, Fix.CRYSTAL_SIDE) ? 5 : 0;
    }

    /** Where it would be too dark along the lanes something gives light: a lamp still burning in a wall or on a chain, or a patch of what glows of itself. */
    private void light() {
        lum = new Light(v, Gardens::glow);
        for (int k = 0; k < LEVELS; k++) {
            Quarter o = q[k];
            int n = 0;
            int[] order = new int[S * S];
            for (int g = 0; g < order.length; g++) if (Quarter.trodden(o.use[g])) order[n++] = g;
            for (int i = n - 1; i > 0; i--) {
                int j = r.below(i + 1), t = order[i];
                order[i] = order[j];
                order[j] = t;
            }
            for (int i = 0; i < n; i++) {
                int x = order[i] / S, z = order[i] % S, y = o.y(x, z) + 2;
                if (!air(x, y, z)) continue;
                if (lum.at(x, y, z) < 4 + 1.8 * wide.at(x / 11.0, k * 3 + 0.5, z / 11.0)) brighten(o, k, x, y - 2, z);
            }
        }
        lum = null;
    }

    private void brighten(Quarter o, int k, int x, int y, int z) {
        int roof = o.roof[o.g(x, z)];
        double u = r.unit();
        if (u < 0.3 && lampWall(x, y, z)) return;
        if (u < 0.55 && roof - y > 7 && lampHung(x, y, z)) return;
        double rad = r.range(1.6, 3.2);
        film(x, y, z, rad, colourAt(k, x, z));
        int b = (int) rad + 2;
        lum.from(x - b, y - 2, z - b, x + b, y + 2, z + b);
    }

    /** A lamp let into the nearest wall, a little over one's head. */
    private boolean lampWall(int x, int y, int z) {
        int first = r.below(4);
        for (int e = 1; e <= 5; e++) for (int n = 0; n < 4; n++) {
            int f = first + n & 3, i = x + DX[f] * e, j = z + DZ[f] * e, h = y + 3;
            if (!air(i - DX[f], h, j - DZ[f]) || !whole(i, h, j) || !whole(i, h + 1, j) || !whole(i, h - 1, j)) continue;
            v.set(i, h, j, of(LAMP));
            lum.from(i, h, j, i, h, j);
            return true;
        }
        return false;
    }

    private boolean lampHung(int x, int y, int z) {
        for (int h = y + 5; h <= y + 6; h++) if (!air(x, h, z)) return false;
        int up = y + 6;
        while (up < y + 17 && air(x, up + 1, z)) up++;
        if (!whole(x, up + 1, z)) return false;
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) if (!air(x + i, y + 5, z + j)) return false;
        for (int h = y + 6; h <= up; h++) v.set(x, h, z, Fix.CHAIN.of());
        v.set(x, y + 5, z, of(LAMP));
        lum.from(x, y + 5, z, x, y + 5, z);
        return true;
    }

    // ================================================================================================ what was left

    /** Walks in by every gate. */
    Walk walk() {
        Walk w = new Walk(v);
        for (int[] g : gates) w.from(g[1], ROW[g[0]] + 1, g[2]);
        return w;
    }

    /** For the preview and the tests: how much of each level's lanes one gets to, and how many of its chests and dens one does not. */
    record Reached(int gates, double[] lanes, int chestsLost, int densLost) {
        @Override
        public String toString() { return gates + " gates, lanes reached " + java.util.Arrays.toString(lanes) + ", chests lost " + chestsLost + ", dens lost " + densLost; }
    }

    Reached reach() {
        Walk w = walk();
        double[] l = new double[LEVELS];
        for (int k = 0; k < LEVELS; k++) {
            Quarter o = q[k];
            l[k] = Math.round(1000 * w.share(g -> Quarter.trodden(o.use[g]), g -> o.y[g] + 1)) / 1000.0;
        }
        return new Reached(gates.size(), l, (int) chests.stream().filter(c -> !w.beside(c.x(), c.y(), c.z())).count(),
                (int) dens.stream().filter(d -> !w.reached((int) (d.x() + d.dx() * 6.8), (int) (d.z() + d.dz() * 6.8), d.foot(), d.foot() + 3)).count());
    }

    /** For the tests: the eyes of somebody in every lane one gets to. */
    List<double[]> eyes() {
        Walk w = walk();
        List<double[]> l = new ArrayList<>();
        for (Quarter o : q) for (int x = 0; x < S; x++) for (int z = 0; z < S; z++) if (o.walked(x, z) && w.reached(x, z, o.y(x, z) + 1, o.y(x, z) + 3)) l.add(new double[]{x + 0.5, o.y(x, z) + 2.62, z + 0.5});
        return l;
    }

    /** For the preview: each level's ground, a letter a column. */
    String map(int k) {
        Walk w = walk();
        Quarter o = q[k];
        StringBuilder t = new StringBuilder();
        for (int z = 0; z < S; z++) {
            for (int x = 0; x < S; x++) {
                byte u = o.use(x, z);
                boolean on = Quarter.trodden(u) && w.reached(x, z, o.y(x, z) + 1, o.y(x, z) + 4);
                t.append(u == ROCK ? '#' : u == TAKEN ? 'T' : u == WET ? '~' : u == FREE ? o.at(x, z) != null ? 'h' : '.' : on ? ' ' : '!');
            }
            t.append('\n');
        }
        return t.toString();
    }

    private void left() {
        List<int[]> all = new ArrayList<>(), had = new ArrayList<>();
        Walk w = walk();
        for (int k = 0; k < LEVELS; k++) for (int[] c : q[k].corners) if (w.reached(c[0], c[2], c[1], c[1])) all.add(c);
        for (int tries = 0; tries < 3000 && had.size() < 14 && !all.isEmpty(); tries++) {
            int[] c = all.get(r.below(all.size()));
            boolean apart = air(c[0], c[1], c[2]) && whole(c[0], c[1] - 1, c[2]);
            for (int[] o : had) apart &= Math.hypot(o[0] - c[0], o[2] - c[2]) + Math.abs(o[1] - c[1]) > 26;
            if (!apart) continue;
            had.add(c);
            v.set(c[0], c[1], c[2], Fix.CHEST.of(c[3]));
            chests.add(new Chest(c[0], c[1], c[2], "esoterra_spires:chests/gardens_city"));
        }
        rune(gardenX, ROW[1], gardenZ, r.unit() * 6);
    }
}
