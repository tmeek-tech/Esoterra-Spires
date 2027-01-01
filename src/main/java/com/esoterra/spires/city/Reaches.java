package com.esoterra.spires.city;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.esoterra.spires.city.Part.*;
import static com.esoterra.spires.city.Quarter.*;

/**
 * An ancient city of the Blue Reaches, built anew round its portal. The portal stands on its stage as it always has; before it lie a square and a nave of
 * pillars that carry the cavern's roof, and the houses climb in terraces to either side like the seats of a theatre. Behind it the ground falls away to a
 * still lake and a sunken quarter that sculk has taken.
 *
 * <p>In the drawing the portal looks west: x runs from the great gate over the nave and the square to the stage and on over the lake, z across. Row 0 is
 * the square.
 */
public final class Reaches extends Deep {
    static final int W = 236, D = 228, LO = -19, HI = 56;
    /** The middle of the portal's frame, and the corner of the game's own piece that holds it. */
    static final int FX = 120, FZ = 114, PX = FX - 13, PZ = FZ - 20, PY = -2;
    /** That piece's size. */
    static final int PW = 18, PH = 31, PD = 41;
    private static final double CX = 118, CZ = 114, FRONT = 112, BACK = 108, SIDE = 104;
    private static final int RIM = 18, LAKE = -12, QUAY = -10, STAGE = 6;
    /** Where the upper city ends and the sunken quarter begins. */
    private static final int DIVIDE = 131;

    private final Quarter q;
    /** How far inside the city's edge a column lies. */
    private final float[] in = new float[W * D];
    /** Where each terrace begins, counted from the axis: by side, terrace and x; and behind the portal how far the walls jut there, by side and x and by z. */
    private final int[][][] edge = new int[2][3][W];
    private final int[][] back = new int[2][W];
    private final int[] far = new int[D];
    private final Hollow land;
    /** The ways that climb through the terraces: side (0 north, 1 south, 2 east), and where along it. */
    private final List<int[]> climbs = new ArrayList<>();
    /** The mouths through which the caves come in: the column, the row of their floor. */
    private final List<int[]> mouths = new ArrayList<>();

    /** @param x,y,z where the middle of the portal's frame stands in the world, and the row of the block its piece begins with */
    public Reaches(long seed, int x, int y, int z, int turn, Hollow land) {
        super(seed, W, D, LO, HI, turn);
        this.land = land;
        this.y0 = y - PY;
        lay(FX, FZ, x, z);
        this.q = new Quarter(v, 1, r.fork(1));
        bounds();
        edges();
        hearts();
        levels();
        ground();
        mouths();
        passages();
        walls();
        rim();
        stage();
        nave();
        lake();
        q.pack(9, 14);
        q.build(new Quarter.Ways() {
            @Override
            public double harm(double px, double pz) { return Reaches.this.harm(px, pz); }

            @Override
            public double storeys(double px, double pz) { return px > DIVIDE ? 1.7 : 1.2 + 0.5 * (q.y((int) px, (int) pz) / 6); }

            @Override
            public double rooms() { return 0.5; }

            @Override
            public double lit(double px, double pz) { return taken((int) px, (int) pz) > 0 ? 0.04 : 0.34; }
        });
        lamps();
        sculk();
        crystals();
        lichen();
        light();
        left();
    }
    /** The box such a city fills. */
    public static <T> T box(int x, int y, int z, int turn, Box<T> to) {
        int w = (turn & 1) == 0 ? W : D, d = (turn & 1) == 0 ? D : W, tx = turn == 0 ? FX : turn == 1 ? D - 1 - FZ : turn == 2 ? W - 1 - FX : FZ, tz = turn == 0 ? FZ : turn == 1 ? FX : turn == 2 ? D - 1 - FZ : W - 1 - FX;
        return to.of(x - tx, y - PY + LO, z - tz, x - tx + w - 1, y - PY + HI, z - tz + d - 1);
    }

    /** Which way a city there is best turned: the one in which the caves lie openest before its great gate. */
    public static int facing(long seed, int x, int y, int z, Hollow land) {
        int best = 0;
        double most = -1;
        for (int t = 0; t < 4; t++) {
            // the drawing's west, turned
            int dx = t == 0 ? -1 : t == 2 ? 1 : 0, dz = t == 1 ? -1 : t == 3 ? 1 : 0;
            double open = Rand.unit(seed, t, 0x66);
            for (int far = 114; far <= 134; far += 5) for (int off = -24; off <= 24; off += 6) for (int up = 0; up <= 8; up += 4)
                if (!land.rock(x + dx * far + dz * off, y - PY + up, z + dz * far + dx * off)) open += (Math.abs(off) < 13 ? 2 : 1) * (far < 122 ? 2 : 1);
            if (open > most) {
                most = open;
                best = t;
            }
        }
        return best;
    }

    @Override
    public boolean within(int x, int y, int z, int out) { return within(wide, bx(x - x0, z - z0), y - y0, bz(x - x0, z - z0), out); }

    private static boolean within(Noise wide, int x, int y, int z, int out) { return y >= LO - out && y <= HI + out && inside(wide, x, z) > -out; }

    /** What {@link #within} says of the city with this seed at this place. */
    public static Outline outline(long seed, int x, int y, int z, int turn) {
        Noise wide = edge(seed);
        return (px, py, pz, out) -> {
            int i = px - x, k = pz - z;
            for (int t = turn & 3; t > 0; t--) {
                int s = i;
                i = k;
                k = -s;
            }
            return within(wide, FX + i, py - y + PY, FZ + k, out);
        };
    }

    private double harm(double x, double z) { return 0.32 + 0.22 * wide.rough(x / 40, z / 40) + (x > DIVIDE ? 0.2 : 0); }

    // ================================================================================================ the plan

    private int side(int z) { return z < FZ ? 0 : 1; }

    private static int off(int z) { return Math.abs(z - FZ); }

    private double in(int x, int z) { return x < 0 || z < 0 || x >= W || z >= D ? -9 : in[x * D + z]; }

    private void bounds() {
        for (int x = 0; x < W; x++) for (int z = 0; z < D; z++) in[x * D + z] = inside(wide, x, z);
    }

    private static float inside(Noise wide, int x, int z) {
        double dx = x + 0.5 - CX, dz = z + 0.5 - CZ, a = Math.atan2(dz, dx), c = Math.cos(a) / (dx < 0 ? FRONT : BACK), s = Math.sin(a) / SIDE;
        return (float) (1 / Math.hypot(c, s) + 3.5 * wide.at(Math.cos(a) * 2.2 + 40, Math.sin(a) * 2.2) - Math.hypot(dx, dz));
    }

    /** Walls were built straight for as long as somebody's money lasted, and the next began a step to the side. */
    private void edges() {
        for (int s = 0; s < 2; s++) {
            for (int x = 0; x < W; ) {
                int to = Math.min(W, x + r.between(10, 19)), mid = Math.min(DIVIDE, (x + to) / 2);
                double open = mid < 54 ? 26 : mid < 100 ? 26 + 13 * Math.sqrt(Math.max(0, 1 - Solid.sq((mid - 77) / 24.0))) : 40;
                int a = (int) Math.round(open) + r.between(-1, 2), b = a + 17 + r.between(-2, 2), c = b + 17 + r.between(-2, 2), j = r.between(-2, 2);
                for (; x < to; x++) {
                    edge[s][0][x] = a;
                    edge[s][1][x] = b;
                    edge[s][2][x] = c;
                    back[s][x] = j;
                }
            }
            // three ways climb from the nave and the square on either side, and one behind the portal
            for (int x : new int[]{r.between(26, 34), r.between(56, 66), r.between(88, 98), r.between(160, 172)}) {
                climbs.add(new int[]{s, x});
                for (int k = 0; k < 3; k++) for (int i = x - 2; i <= x + 5; i++) edge[s][k][i] = edge[s][k][x + 1];
                for (int i = x - 2; i <= x + 5; i++) back[s][i] = back[s][x + 1];
            }
        }
        for (int z = 0; z < D; ) {
            int to = Math.min(D, z + r.between(9, 16)), j = r.between(-2, 1);
            for (; z < to; z++) far[z] = j;
        }
        for (int z : new int[]{FZ - r.between(12, 18), FZ + r.between(12, 18)}) {
            climbs.add(new int[]{2, z});
            for (int i = z - 2; i <= z + 5; i++) far[i] = far[z + 1];
        }
    }

    /** How far out from the sunken lake's shore a column lies, as its terraces count. */
    private int shore(int x, int z) { return Math.max(off(z) - 32 - back[side(z)][x], x - 187 - far[z]); }

    private int level(int x, int z) {
        double i = in(x, z);
        int o = off(z);
        if (x > DIVIDE) {
            if (i < 6.5) return RIM;
            int b = shore(x, z);
            return b < 7 ? QUAY : b < 23 ? -5 : b < 39 ? 1 : b < 55 ? 7 : 13;
        }
        if (x >= PX - 1 && o <= edge[side(z)][0][x]) return STAGE;
        if (o < edge[side(z)][0][x]) return 0;
        if (i < 8) return RIM;
        return o < edge[side(z)][1][x] ? 6 : o < edge[side(z)][2][x] ? 12 : RIM;
    }

    private void levels() {
        for (int x = 0; x < W; x++) for (int z = 0; z < D; z++) {
            int g = q.g(x, z), o = off(z), s = side(z);
            double i = in(x, z), dx = x + 0.5 - CX, dz = z + 0.5 - CZ;
            if (i <= 0) continue;
            int y = level(x, z);
            byte u;
            if (x > DIVIDE) {
                int b = shore(x, z), t = b < 7 ? 0 : b < 23 ? b - 7 : b < 39 ? b - 23 : b < 55 ? b - 39 : b - 55;
                u = i < 1.8 ? TAKEN : i < 6.5 ? LANE : b < 0 && x > 149 ? WET : b < 7 ? STREET : t < 3 ? LANE : FREE;
            } else if (o < edge[s][0][x]) u = x >= PX - 1 ? COURT : i < 3 ? TAKEN : x > 53 ? COURT : STREET;
            else {
                int k = o < edge[s][1][x] ? 0 : o < edge[s][2][x] ? 1 : 2, t = o - edge[s][k][x];
                u = i < 3 ? TAKEN : i < 7.5 ? LANE : t < (k == 0 ? 3 : 4) ? LANE : k == 2 && t >= 18 && t < 21 ? LANE : FREE;
            }
            q.use[g] = u;
            q.y[g] = (short) y;
            double vault = 51 - 17 * Math.pow(Math.hypot(dx, dz) / 112, 2.2) + 3.2 * rough.rough(x / 19.0, z / 19.0) + 1.2 * rough.rough(x / 5.0, z / 5.0);
            q.roof[g] = (short) Math.min(HI - 2, Math.max(x > DIVIDE && i < 6.5 ? 23 + (int) Math.min(1.5, i - 2) : y + 11, (int) Math.round(vault)));
            if (x > DIVIDE && i < 6.5) q.roof[g] = (short) (i < 2.8 || i > 5.6 ? 22 : 23);
        }
        for (int[] c : climbs) climb(c);
    }

    /** A straight way out from the middle through all the terraces, its stairs standing out from the walls they climb. */
    private void climb(int[] c) {
        for (int k = 0; k < 4; k++) {
            int last = Integer.MIN_VALUE, from = 0;
            for (int n = 0; n < 130; n++) {
                int x = c[0] == 2 ? 187 + n : c[1] + k, z = c[0] == 2 ? c[1] + k : c[0] == 0 ? FZ - n : FZ + n;
                if (!q.on(x, z) || in(x, z) < (x > DIVIDE ? 1.8 : 3)) break;
                int g = q.g(x, z), y = level(x, z);
                byte u = q.use[g];
                if (u == FREE) q.use[g] = LANE;
                if (last != Integer.MIN_VALUE && y > last && u != WET) {
                    int rise = y - last;
                    for (int j = 1; j <= rise; j++) {
                        int b = n - rise - 1 + j, sx = c[0] == 2 ? 187 + b : x, sz = c[0] == 2 ? z : c[0] == 0 ? FZ - b : FZ + b;
                        if (b <= from) continue;
                        int o = q.g(sx, sz);
                        q.y[o] = (short) (last + j);
                        q.use[o] = STAIR;
                        q.roof[o] = (short) Math.max(q.roof[o], y + 6);
                    }
                    from = n;
                }
                last = y;
            }
        }
    }

    // ================================================================================================ the ground

    private void ground() {
        for (int x = 0; x < W; x++) for (int z = 0; z < D; z++) {
            byte u = q.use(x, z);
            if (u == ROCK) continue;
            int y = q.y(x, z), roof = q.roof[q.g(x, z)];
            for (int k = LO; k < y; k++) v.put(x, k, z, NATIVE);
            for (int k = y + 1; k <= roof; k++) clear(x, k, z);
            // the vault's own rock, for a cave may run just over it
            for (int k = roof + 1; k <= roof + 3; k++) v.put(x, k, z, NATIVE);
            v.set(x, y, z, u == FREE ? of(CORE) : pave(x, y, z, u));
        }
        // the lake lies in its basin
        for (int x = 0; x < W; x++) for (int z = 0; z < D; z++) if (q.use(x, z) == WET) {
            v.put(x, LAKE - 4, z, FLOOR);
            for (int k = LAKE - 3; k <= LAKE; k++) v.put(x, k, z, WATER);
            for (int k = LAKE + 1; k <= QUAY; k++) clear(x, k, z);
            q.y[q.g(x, z)] = LAKE;
        }
    }

    /** The paving of the square and the nave still shows its pattern: rings about the square's middle, bands across the nave. */
    private int pave(int x, int y, int z, byte u) {
        int o = off(z), code;
        if (u == STAIR) return of(FLOOR);
        if (y == 0 && x <= DIVIDE) {
            double e = Math.hypot((x - 77) / 24.0, o / 36.0);
            boolean ring = x > 53 && (Math.abs(e - 0.42) < 0.03 || Math.abs(e - 0.8) < 0.025), band = x <= 53 && o < 22 && Math.floorMod(x, 8) == 5, line = o == 3 || o == 13 && x <= 53;
            code = ring || band ? of(INLAY) : line ? of(TRIM) : of(PAVE);
        } else code = of(u == COURT ? FLOOR : PAVE);
        return part(code) == INLAY ? code : aged(code, x, y, z, 0.25);
    }

    /** Asks the land where caves come up to the city's edge near its ground, and keeps the middle of each such mouth. */
    private void mouths() {
        int n = 240;
        int[] floor = new int[n];
        for (int k = 0; k < n; k++) {
            double a = k * 2 * Math.PI / n;
            int[] p = rimAt(a, -2.5);
            floor[k] = Integer.MIN_VALUE;
            int x = worldX(p[0], p[1]), z = worldZ(p[0], p[1]);
            for (int y = 7; y >= -9; y--) if (land.rock(x, y0 + y, z) && !land.rock(x, y0 + y + 1, z) && !land.rock(x, y0 + y + 2, z) && !land.rock(x, y0 + y + 3, z)) {
                floor[k] = y;
                break;
            }
        }
        // runs of open edge, round the circle from the first shut place
        int start = 0;
        while (start < n && floor[start] != Integer.MIN_VALUE) start++;
        List<int[]> runs = new ArrayList<>();
        for (int k = start, len = 0; k < start + n; k++) {
            boolean open = floor[k % n] != Integer.MIN_VALUE;
            if (open) len++;
            if (len > 0 && (!open || k == start + n - 1)) {
                if (len >= 2) runs.add(new int[]{k - len, len});
                len = 0;
            }
        }
        runs.sort((a, b) -> b[1] - a[1]);
        for (int[] s : runs) for (int part = 0, parts = 1 + s[1] / 45; part < parts; part++) {
            int k = (s[0] + (2 * part + 1) * s[1] / (2 * parts)) % n;
            int[] p = rimAt(k * 2 * Math.PI / n, 0);
            boolean apart = mouths.size() < 7;
            for (int[] o : mouths) apart &= Math.hypot(o[0] - p[0], o[1] - p[1]) > 46;
            if (apart) mouths.add(new int[]{p[0], p[1], floor[k]});
        }
    }

    /** The column on the city's edge in a direction from its middle, {@code inward} blocks inside it. */
    private int[] rimAt(double a, double inward) {
        double c = Math.cos(a), s = Math.sin(a), lo = 60, hi = 130;
        for (int k = 0; k < 14; k++) {
            double m = (lo + hi) / 2;
            int x = (int) (CX + c * m), z = (int) (CZ + s * m);
            if (in(x, z) > inward && x > 0 && z > 0 && x < W - 1 && z < D - 1) lo = m;
            else hi = m;
        }
        return new int[]{(int) (CX + c * lo), (int) (CZ + s * lo)};
    }

    /** From every mouth a vaulted passage runs under the terraces to the streets of the lowest level. */
    private void passages() {
        for (int[] m : mouths) {
            int x = m[0], z = m[1], s = side(z);
            // the one that opens before the nave is the great gate's
            if (x < 30 && off(z) < 40) {
                passage(new int[][]{{x, z}, {5, FZ + Math.max(-2, Math.min(2, z - FZ))}, {14, FZ}}, m[2], 0, 0, 3.2);
                continue;
            }
            if (x <= DIVIDE - 4) {
                int tx = Math.max(16, Math.min(DIVIDE - 32, x)), to = edge[s][0][tx] - 2;
                passage(new int[][]{{x, z}, {tx, s == 0 ? FZ - to : FZ + to}}, m[2], 0, 0, 2.6);
            } else if (off(z) > 46) {
                int tx = Math.max(140, Math.min(182, x)), to = 36 + back[s][tx];
                passage(new int[][]{{x, z}, {tx, s == 0 ? FZ - to : FZ + to}}, m[2], QUAY, 22, 2.6);
            } else passage(new int[][]{{x, z}, {191 + far[z], z}}, m[2], QUAY, 22, 2.6);
        }
    }

    /**
     * A passage from the first of some columns to the last, from row to row. Its last {@code level} blocks lie level, so that it does not come up through a
     * terrace's floor.
     */
    private void passage(int[][] p, int from, int to, double level, double half) {
        double len = 0;
        for (int k = 1; k < p.length; k++) len += Math.hypot(p[k][0] - p[k - 1][0], p[k][1] - p[k - 1][1]);
        int b = (int) half + 2, x0 = W, x1 = 0, z0 = D, z1 = 0;
        for (int[] o : p) {
            x0 = Math.min(x0, o[0] - b);
            x1 = Math.max(x1, o[0] + b);
            z0 = Math.min(z0, o[1] - b);
            z1 = Math.max(z1, o[1] + b);
        }
        double climb = Math.max(1, len - level);
        for (int x = Math.max(0, x0); x <= Math.min(W - 1, x1); x++) for (int z = Math.max(0, z0); z <= Math.min(D - 1, z1); z++) {
            double best = 99, at = 0, done = 0;
            for (int k = 1; k < p.length; k++) {
                double ax = p[k - 1][0], az = p[k - 1][1], bx = p[k][0] - ax, bz = p[k][1] - az, l = Math.hypot(bx, bz), t = Math.max(0, Math.min(1, ((x - ax) * bx + (z - az) * bz) / (l * l)));
                double q = Math.hypot(x - ax - bx * t, z - az - bz * t);
                if (q < best) {
                    best = q;
                    at = done + l * t;
                }
                done += l;
            }
            if (best > half + 1.4) continue;
            double row = at >= climb ? to : from + (to - from) * at / climb;
            int y = (int) Math.floor(row + 0.5), high = 4 + (best < half - 1.4 ? 1 : 0);
            // where it has come out into the open it is only paving
            byte u = q.use(x, z);
            boolean inside = in(x, z) > 0;
            if (inside && q.y(x, z) <= y + 1 && u != ROCK && u != TAKEN) continue;
            if (best > half) {
                for (int k = y - 1; k <= y + high; k++) if (part(v.get(x, k, z)) == NATIVE || !inside && v.get(x, k, z) == 0 && rock(x, k, z)) v.set(x, k, z, aged(of(k <= y + 1 ? BASE : rough.rough(x / 3.0, k / 3.0, z / 3.0) > 0.1 ? CORE : WALL), x, k, z, 0.2));
                continue;
            }
            double step = row - Math.floor(row + 0.5);
            v.set(x, y, z, aged(of(FLOOR), x, y, z, 0.3));
            // outside it may run over a hollow of the cave's floor
            if (!inside) for (int k = y - 1; k >= Math.max(LO, y - 9) && !rock(x, k, z) && v.get(x, k, z) == 0; k--) v.set(x, k, z, of(k == y - 1 ? CORE : BASE));
            for (int k = y + 1; k <= y + high; k++) if (!inside || k < q.y(x, z)) clear(x, k, z);
            if (step > 0.24) v.set(x, y + 1, z, of(FLOOR, SLAB));
            int top = y + high + 1;
            if (part(v.get(x, top, z)) == NATIVE || !inside && v.get(x, top, z) == 0 && rock(x, top, z)) v.set(x, top, z, of(CORE));
            // ribs, and lamps between them
            int along = (int) at;
            if (Math.floorMod(along, 7) == 3 && best > half - 1.3 && inside) for (int k = y + 1; k < top; k++) v.set(x, k, z, k == y + high ? of(TRIM) : of(k == y + 1 ? BASE : COLUMN, k == y + 1 ? OCT : PILLAR, k == y + 1 ? FULL : 0));
            else if (Math.floorMod(along, 14) == 7 && best < 0.5 && inside && whole(x, top, z)) v.set(x, y + high, z, Fix.CRYSTAL.of(1));
        }
    }

    /** Whether the land has rock at a place of the drawing. */
    private boolean rock(int x, int y, int z) { return land.rock(worldX(x, z), y0 + y, worldZ(x, z)); }

    // ================================================================================================ walls

    /** Dresses whatever holds a terrace up: rough stone at the foot, a band of blue under its head, piers, niches with lamps, cellar doors. */
    private void walls() {
        for (int x = 1; x < W - 1; x++) for (int z = 1; z < D - 1; z++) {
            byte u = q.use(x, z);
            if (u == ROCK || u == WET) continue;
            int y = q.y(x, z), low = y;
            for (int f = 0; f < 4; f++) if (q.use(x + DX[f], z + DZ[f]) != ROCK) low = Math.min(low, q.use(x + DX[f], z + DZ[f]) == WET ? LAKE - 3 : q.y(x + DX[f], z + DZ[f]));
            if (u == STAIR) {
                int dir = 0;
                for (int f = 0; f < 4; f++) if (q.y(x + DX[f], z + DZ[f]) == y + 1 && q.walked(x + DX[f], z + DZ[f])) dir = f;
                v.set(x, y, z, stair(FLOOR, dir));
                for (int k = low; k < y; k++) if (k > low || low < y - 1) v.set(x, k, z, aged(of(k == y - 1 ? TRIM : WALL), x, k, z, 0.2));
                continue;
            }
            if (low >= y - 1) continue;
            for (int k = low - 1; k < y; k++) {
                double n = rough.rough(x / 3.4, k / 2.6, z / 3.4);
                int part = k <= low + 1 && y - low > 3 ? BASE : k == y - 2 && y - low > 4 ? INLAY : k == y - 1 ? TRIM : n < -0.32 ? CORE : WALL;
                v.set(x, k, z, part == INLAY ? of(INLAY) : aged(of(part), x, k, z, 0.25));
            }
            v.set(x, y, z, aged(of(TRIM), x, y, z, 0.2));
        }
        // runs of wall seen from below, for what is set into them
        for (int f = 0; f < 4; f++) {
            boolean alongX = (f & 1) == 1;
            for (int a = 0; a < (alongX ? D : W); a++) for (int b = 0, run = 0; b <= (alongX ? W : D); b++) {
                int x = alongX ? b : a, z = alongX ? a : b, rise = b < (alongX ? W : D) ? rise(x, z, f) : 0, was = run > 0 ? rise(alongX ? b - 1 : a, alongX ? a : b - 1, f) : 0;
                if (run > 0 && rise != was) {
                    if (run >= 5 && was >= 5) dress(alongX ? b - run : a, alongX ? a : b - run, f, run, was);
                    run = 0;
                }
                if (rise > 0) run++;
            }
        }
    }

    /** How high a wall stands over the open ground before it on one side: nothing if there is none. */
    private int rise(int x, int z, int f) {
        byte u = q.use(x, z), o = q.use(x + DX[f], z + DZ[f]);
        if (u == ROCK || u == WET || u == STAIR || o == ROCK || o == STAIR || o == WET) return 0;
        int y = q.y(x, z), low = q.y(x + DX[f], z + DZ[f]);
        return y - low >= 4 ? y - low : 0;
    }

    private void dress(int x, int z, int f, int len, int rise) {
        int low = q.y(x, z) - rise;
        // the side as one sees it from before it
        Side s = new Side(v, f, f == 1 || f == 2 ? x : x + (f == 3 ? len - 1 : 0), f == 0 ? z + len - 1 : z, len);
        Rand t = r.fork(x * 512L + z * 4L + f);
        boolean free = q.use(s.x(len / 2, 1), s.z(len / 2, 1)) != FREE;
        int gap = t.between(6, 9);
        for (int u = t.between(0, 3); u < len; u += gap) {
            // a pier, all the way up
            if (!free || !air(s.x(u, 1), low + 1, s.z(u, 1))) continue;
            for (int k = low + 1; k <= low + rise - 1; k++) s.set(u, k, 1, of(k <= low + 2 ? BASE : WALL));
            s.set(u, low + rise, 1, stair(TRIM, 3));
            int m = u + gap / 2;
            if (m + 1 >= len) continue;
            double c = t.unit();
            if (rise >= 9 && c < 0.7) {
                // tall blind arches where the wall is a cliff
                for (int k = low + 3; k < low + rise - 3; k++) for (int j = -1; j <= 1; j++) if (gap >= 6 && (k < low + rise - 4 || j == 0)) s.set(m + j, k, 0, k == low + 3 ? '_' : ':');
                if (c < 0.3) s.set(m, low + 4, 0, Fix.CANDLES.of(2));
            } else if (c < 0.4) s.piece("wall_lamp", m - 1, low + 2);
            else if (c < 0.52) s.piece("wall_door", m - 2, low + 1);
        }
    }

    /** The city's outer wall, the walk behind it, and round the sunken quarter a gallery cut into the cavern's side. */
    private void rim() {
        for (int x = 1; x < W - 1; x++) for (int z = 1; z < D - 1; z++) {
            double i = in(x, z);
            if (i <= 0 || i > 8) continue;
            double a = Math.atan2(z + 0.5 - CZ, x + 0.5 - CX) * 17;
            boolean pier = Math.abs(a - Math.rint(a)) < 0.12;
            if (i < 1.6) for (int k = LO + 6; k <= RIM; k++) if (part(v.get(x, k, z)) == NATIVE) v.set(x, k, z, aged(of(k < -2 ? BASE : k == RIM - 2 ? INLAY : k == RIM - 1 ? TRIM : pier ? TRIM : WALL), x, k, z, 0.3));
            if (x <= DIVIDE) {
                if (q.use(x, z) != TAKEN) continue;
                v.set(x, RIM, z, of(TRIM));
                double gone = wide.rough(x / 9.0 + 50, z / 9.0);
                int up = gone > 0.42 ? 0 : gone > 0.2 ? 1 : 3;
                for (int k = 1; k <= up; k++) v.set(x, RIM + k, z, aged(of(k == 3 ? TRIM : WALL), x, RIM + k, z, 0.3));
                if (up == 3 && i < 1.6 && Math.abs(a * 4 - Math.rint(a * 4)) < 0.27) v.put(x, RIM + 4, z, WALL);
                continue;
            }
            // the gallery: a walk behind an arcade
            if (i >= 6.5) continue;
            int roof = q.roof[q.g(x, z)];
            for (int k = roof + 1; k <= RIM + 9; k++) v.put(x, k, z, k == roof + 1 ? CORE : NATIVE);
            if (q.use(x, z) == TAKEN) for (int k = RIM; k <= RIM + 6; k++) v.set(x, k, z, aged(of(k < RIM + 2 ? BASE : WALL), x, k, z, 0.25));
            if (i > 5.5) {
                double c = Math.abs(a * 1.5 - Math.rint(a * 1.5)) * 2;
                v.set(x, RIM, z, of(TRIM));
                if (c < 0.3) for (int k = RIM + 1; k <= roof; k++) v.set(x, k, z, k == RIM + 1 ? of(BASE) : k == roof ? of(TRIM) : of(COLUMN, PILLAR, 0));
                else {
                    v.set(x, roof, z, of(TRIM));
                    if (unit(3, x / 5, 0, z / 5) < 0.55) v.set(x, RIM + 1, z, of(TRIM, POST, 0));
                }
            } else if (i > 3.3 && i < 4.6 && Math.abs(a * 0.75 - Math.rint(a * 0.75)) < 0.035 && whole(x, roof + 1, z)) v.set(x, roof, z, Fix.CRYSTAL.of(1));
        }
    }

    // ================================================================================================ the portal's stage, the square and the nave

    private void stage() {
        // room for the game's own piece, which is set in afterwards: it leaves out whatever is to be air
        hollow(PX, PY, PZ, PX + PW - 1, PY + PH + 2, PZ + PD - 1);
        for (int x = PX; x < PX + PW; x++) for (int z = PZ; z < PZ + PD; z++) {
            q.use[q.g(x, z)] = TAKEN;
            for (int k = LO; k < PY; k++) v.put(x, k, z, CORE);
        }
        // the wings on either side of it, their stairs, and the walk behind it over the lake
        for (int x = PX - 13; x <= DIVIDE; x++) for (int z = FZ - 40; z <= FZ + 40; z++) {
            int o = off(z);
            if (x >= PX && x < PX + PW && o <= 20 || o >= edge[side(z)][0][x]) continue;
            if (x < PX - 1) {
                // before the stage the square runs up to its foot; beside it two flights climb to the wings
                if (o < 22 || o > 30 || x < PX - 13) continue;
                int y = Math.max(0, Math.min(STAGE, (x - (PX - 13)) / 2 + 1));
                boolean rail = o == 22 || o == 30, half = (x - (PX - 13)) % 2 == 0;
                q.y[q.g(x, z)] = (short) y;
                for (int k = 1; k <= y; k++) v.put(x, k, z, rail ? WALL : k == y ? FLOOR : CORE);
                if (half && !rail) v.set(x, y, z, of(FLOOR, SLAB));
                if (rail) v.set(x, y + 1, z, x == PX - 13 || x == PX - 3 ? of(TRIM) : of(TRIM, SLAB));
                if (rail && (x == PX - 13 || x == PX - 3)) v.set(x, y + 2, z, Fix.CANDLES.of(3));
                q.use[q.g(x, z)] = STAIR;
                continue;
            }
            for (int k = 0; k < STAGE; k++) if (part(v.get(x, k, z)) == NATIVE || part(v.get(x, k, z)) == VOID) v.put(x, k, z, CORE);
            for (int k = STAGE + 1; k <= STAGE + 30; k++) if (v.get(x, k, z) != 0) clear(x, k, z);
            v.set(x, STAGE, z, x == PX - 1 || x == DIVIDE ? of(TRIM) : aged(of(Math.floorMod(o, 7) == 0 ? INLAY : FLOOR), x, STAGE, z, 0.2));
            // where the stage stands higher than the ground before it
            if (x == PX - 1) for (int k = 1; k < STAGE; k++) v.set(x, k, z, aged(of(k < 2 ? BASE : k == STAGE - 1 ? TRIM : WALL), x, k, z, 0.2));
            if ((x == DIVIDE || x == PX - 1) && o > (x == DIVIDE ? 0 : 31) && unit(4, x, 0, z / 6) < 0.62) {
                v.set(x, STAGE + 1, z, Math.floorMod(z - FZ, 5) == 0 ? of(TRIM) : of(TRIM, POST, 0));
                if (Math.floorMod(z - FZ, 5) == 0) v.set(x, STAGE + 2, z, of(TRIM, SLAB));
            }
        }
        // the cliff under that walk
        for (int z = FZ - 40; z <= FZ + 40; z++) if (Math.floorMod(z - FZ, 9) == 4) for (int k = QUAY + 1; k < STAGE; k++) if (air(DIVIDE + 1, k, z)) v.set(DIVIDE + 1, k, z, of(k < QUAY + 4 ? BASE : WALL));
        // fires on the square before the stage, and those who listen, one on either side
        for (int s = -1; s <= 1; s += 2) {
            for (int o : new int[]{8, 16}) brazier(PX - 4, 0, FZ + s * o);
            stamp(listener().turn(1), PX - 17, 0, FZ + s * 15 - 6);
            for (int x = PX - 20; x < PX; x++) for (int z = FZ + s * 15 - 9; z <= FZ + s * 15 + 9; z++) if (q.walked(x, z) && whole(x, 1, z)) q.use[q.g(x, z)] = TAKEN;
        }
        pillar(PX + 6, FZ - 31, STAGE, 4.6, 0);
        pillar(PX + 6, FZ + 31, STAGE, 4.6, 0);
    }

    /** A bowl of blue fire on a stem. */
    private void brazier(int x, int y, int z) {
        v.put(x, y + 1, z, BASE);
        v.put(x, y + 2, z, TRIM);
        for (int f = 0; f < 4; f++) v.set(x + DX[f], y + 3, z + DZ[f], stairTop(TRIM, f + 2));
        v.set(x, y + 3, z, Fix.EMBERS.of());
        v.set(x, y + 4, z, Fix.FIRE.of());
    }

    /**
     * One of those the old people set up before their doors: a robed figure that bows its head and listens, its ears like open fans, and holds a lamp out. It
     * faces south.
     */
    static Vox listener() {
        double[] robe = {4.4, 4.4, 4.1, 3.9, 3.7, 3.5, 3.4, 3.3, 3.2, 3.1, 3.3, 3.8, 3.3, 2.2};
        int c = 6, foot = 4;
        Vox v = new Vox(13, 13, 0, foot + 21);
        v.box(0, 1, 0, 12, 1, 12, BASE);
        v.box(1, 2, 1, 11, 3, 11, TRIM);
        Kit.ring(v, 1, 1, 11, 11, 0, foot, '_');
        for (int k = 0; k < robe.length; k++) for (int x = 0; x < 13; x++) for (int z = 0; z < 13; z++) {
            double dx = x - c, dz = z - c, o = Math.hypot(dx, dz * 1.18), a = Math.atan2(dz, dx);
            if (o > robe[k]) continue;
            // the folds of the robe hang straight
            boolean fold = k < 10 && o > robe[k] - 1.05 && Math.abs(a * 9 / Math.PI - Math.rint(a * 4.5 / Math.PI) * 2) < 0.42;
            v.put(x, foot + k, z, fold ? CORE : STATUE);
        }
        // the head, bowed, and a hood over it
        for (int k = 12; k <= 17; k++) for (int x = 0; x < 13; x++) for (int z = 0; z < 13; z++) {
            double e = Math.sqrt(Solid.sq((x - c) / 2.1) + Solid.sq((k - 14.6) / 2.7) + Solid.sq((z - c - 0.8) / 2.3));
            if (e < 1) v.put(x, foot + k, z, z - c >= 2 && Math.abs(x - c) < 2 && k < 16 && k > 12 ? CORE : STATUE);
        }
        for (int e = -1; e <= 1; e += 2) {
            for (int i = 2; i <= 5; i++) for (int k = 14 + (i - 2) / 2; k <= 17 + Math.min(3, i - 1) - (i == 5 ? 2 : 0); k++) v.put(c + e * i, foot + k, c, i == 3 || i == 4 && k < 18 ? INLAY : TRIM);
            // the arms come forward to the lamp
            for (int k = 0; k < 4; k++) v.put(c + e * (3 - k * 2 / 3), foot + 10 - k / 3, c + 2 + k, STATUE);
        }
        v.put(c, foot + 9, c + 5, STATUE);
        v.put(c, foot + 9, c + 4, STATUE);
        v.set(c, foot + 8, c + 5, Fix.CRYSTAL.of(1));
        for (int e = -1; e <= 1; e++) v.set(c + e * 2, foot + 1, 11, e == 0 ? Fix.CANDLES.of(3) : Fix.CANDLES.of(1));
        return v;
    }

    /**
     * One of the great pillars, from a floor to the rock over it: eight sides, bands of blue, a head that opens like a flower. {@code broken}: the row over
     * its foot where it has snapped, or nothing.
     */
    private void pillar(int x, int z, int y, double rad, int broken) {
        double cx = x + 0.5, cz = z + 0.5;
        int b = (int) Math.ceil(rad) + 6, top = q.roof[q.g(x, z)] + 3;
        for (int i = x - b; i <= x + b; i++) for (int k = z - b; k <= z + b; k++) {
            if (!q.on(i, k)) continue;
            double o = Solid.oct(i + 0.5 - cx, k + 0.5 - cz), slant = 0.35 * (i - x) - 0.2 * (k - z) + 1.6 * rough.rough(i / 2.5, k / 2.5);
            for (int j = y; j <= top; j++) {
                int up = j - y, down = top - 3 - j;
                double at = rad, flare = Math.max(0, 9 - down);
                int part = WALL;
                if (up <= 2) {
                    at = rad + (up < 2 ? 2 : 1);
                    part = BASE;
                } else if (up == 3) {
                    at = rad + 0.5;
                    part = TRIM;
                } else if (flare > 0) {
                    at = rad + 0.055 * flare * flare;
                    part = flare > 7 ? CORE : flare > 6 ? INLAY : TRIM;
                }
                int ring = Math.floorMod(up - 9, 13);
                if (part == WALL && ring < 3) {
                    at = rad + (ring == 1 ? 0.6 : 0.3);
                    part = ring == 1 ? INLAY : TRIM;
                }
                if (o > at) continue;
                if (broken > 0 && up > broken + slant && down > 5 + 2 * slant) continue;
                // flutes in the shaft
                double a = Math.atan2(k + 0.5 - cz, i + 0.5 - cx) * 8 / Math.PI;
                if (part == WALL && o > rad - 0.9 && Math.abs(a - Math.rint(a / 2) * 2) < 0.35 && up > 4) part = CORE;
                if (j > q.roof[q.g(i, k)] + 2) continue;
                v.set(i, j, k, aged(of(part), i, j, k, 0.22));
            }
            if (o <= rad + 2) q.use[q.g(i, k)] = TAKEN;
        }
        // lights on its four sides over the bands
        for (int up = 9; up < (y < 0 ? 10 : 36); up += 13) {
            if (broken > 0 && up > broken - 5) break;
            for (int f = 0; f < 4; f++) {
                // a crystal let into the stone, just over the band
                int e = (int) Math.floor(rad) + 1;
                while (e > 1 && !whole(x + DX[f] * (e - 1), y + up + 3, z + DZ[f] * (e - 1))) e--;
                stand(x + DX[f] * e, y + up + 3, z + DZ[f] * e, Fix.CRYSTAL_SIDE.of(f));
            }
        }
    }

    /** A carved stone on a chain down from the rock, and under it a crystal. */
    /**
     * The portal is what the whole city looks to, and it stands in a light of its own: lamps behind the sill and the head of its frame, where nobody sees them
     * from the square, and beyond it, over the lake, a curtain of the vines that glow.
     */
    private void shine() {
        for (int o = -9; o <= 9; o++) {
            boolean lamp = Math.floorMod(o, 3) == 0;
            v.set(FX + 2, PY + 17, FZ + o, lamp ? of(LAMP) : of(TRIM));
            if (lamp) v.set(FX + 2, PY + 24, FZ + o, of(LAMP));
        }
        for (int x = DIVIDE + 2; x <= DIVIDE + 13; x++) for (int z = FZ - 24; z <= FZ + 24; z++) {
            double thick = 0.34 * (1 - Solid.sq((x - DIVIDE - 7.5) / 8)) * (1 - Solid.sq((z - FZ) / 27.0));
            if (unit(43, x, 0, z) > thick) continue;
            int top = PY + 24;
            while (top < HI && air(x, top, z)) top++;
            if (!whole(x, top, z) || part(v.get(x, top, z)) != NATIVE || top < PY + 30) continue;
            hang(x, top, z, top - r.between(PY + 9, PY + 21));
        }
    }

    /** A vine of some length from a ceiling down. */
    private void hang(int x, int top, int z, int len) {
        int k = top - 1;
        for (; k > top - len && air(x, k, z) && air(x, k - 1, z); k--) v.set(x, k, z, Fix.VINE.of());
        if (air(x, k, z)) v.set(x, k, z, Fix.VINE_TIP.of());
    }

    /** One of the lights that hang before it. */
    private void pendant(int x, int y, int z) {
        int top = y;
        while (top < HI && air(x, top, z)) top++;
        if (!whole(x, top, z) || !air(x, y - 1, z)) return;
        for (int k = y; k < top; k++) v.set(x, k, z, k == y ? of(LAMP) : k == y + 1 ? of(TRIM, SLAB) : Fix.CHAIN.of());
        v.set(x, y - 1, z, Fix.CRYSTAL.of(1));
    }

    /** A crown of lights on a chain: {@code reach} blocks from its middle to its ends. */
    private void crown(int x, int y, int z, int reach) {
        int top = y;
        while (top < HI && air(x, top, z)) top++;
        if (!whole(x, top, z)) return;
        for (int k = y; k < top; k++) v.set(x, k, z, k == y ? of(ORN) : Fix.CHAIN.of());
        for (int f = 0; f < 4; f++) {
            for (int e = 1; e <= reach; e++) v.set(x + DX[f] * e, y, z + DZ[f] * e, e == reach ? of(TRIM) : of(TRIM, SLAB_TOP));
            v.set(x + DX[f] * reach, y - 1, z + DZ[f] * reach, Fix.CRYSTAL.of(1));
            if (reach > 2) for (int e = 1; e < reach; e++) {
                int i = x + DX[f] * (reach - e) + DX[f + 1 & 3] * e, k = z + DZ[f] * (reach - e) + DZ[f + 1 & 3] * e;
                v.set(i, y, k, e == reach / 2 ? of(TRIM) : of(TRIM, SLAB_TOP));
                if (e == reach / 2) v.set(i, y - 1, k, Fix.CRYSTAL.of(1));
            }
        }
        v.set(x, y - 1, z, Fix.CRYSTAL.of(1));
    }

    private void nave() {
        // still water on either side of the way, with a kerb, and slabs across it
        for (int x = 12; x <= 53; x++) for (int s = -1; s <= 1; s += 2) for (int o = 4; o <= 9; o++) {
            int z = FZ + s * o;
            if (q.use(x, z) == TAKEN || q.use(x, z) == ROCK) continue;
            if (o == 4 || o == 9 || x == 12 || x == 53) v.set(x, 0, z, of(TRIM));
            else if (Math.floorMod(x - 12, 14) == 7 || Math.floorMod(x - 12, 14) == 8) {
                v.set(x, 0, z, of(FLOOR));
                v.put(x, -1, z, WATER);
                v.put(x, -2, z, WATER);
            } else {
                clear(x, 0, z);
                v.put(x, -1, z, WATER);
                v.put(x, -2, z, WATER);
                q.use[q.g(x, z)] = WET;
                q.y[q.g(x, z)] = -1;
            }
            v.put(x, -3, z, Math.floorMod(x - 12, 7) == 3 && (o == 6 || o == 7) ? LAMP : FLOOR);
        }
        // the pillars of the nave, those round the square; two have fallen
        int lost = r.between(0, 3), lost2 = r.between(4, 9), n = 0;
        for (int x : new int[]{20, 36, 52}) for (int s = -1; s <= 1; s += 2, n++) pillar(x, FZ + s * 17, 0, 3.7, n == lost ? r.between(13, 22) : 0);
        for (int[] p : new int[][]{{66, 29}, {88, 31}}) for (int s = -1; s <= 1; s += 2, n++) pillar(p[0], FZ + s * p[1], 0, 3.7, n == lost2 ? r.between(12, 20) : 0);
        // lights down the middle, hung from the rock, and in two long rows along the way
        crown(28, 15, FZ, 2);
        crown(44, 14, FZ, 2);
        crown(77, 17, FZ, 4);
        for (int x = 15; x <= 51; x += 6) for (int s = -1; s <= 1; s += 2) if (unit(6, x, 0, s) < 0.88) {
            v.put(x, 1, FZ + s * 4, TRIM);
            v.set(x, 2, FZ + s * 4, Fix.CRYSTAL.of());
        }
        gate();
        // those that people hung up before the portal, each on its own chain
        for (int o : new int[]{4, 8, 12, 15}) for (int s = -1; s <= 1; s += 2) if (unit(7, o, 0, s) < 0.9) pendant(PX + 8 + o % 2, r.between(14, 22), FZ + s * o);
        shine();
        // the square: a low ring to sit on round a dark mirror of water
        double mx = 77.5, mz = FZ + 0.5;
        for (int x = 66; x <= 89; x++) for (int z = FZ - 11; z <= FZ + 11; z++) {
            double e = Math.hypot(x + 0.5 - mx, z + 0.5 - mz);
            if (e < 5.2) {
                clear(x, 0, z);
                v.put(x, -1, z, WATER);
                v.put(x, -2, z, Math.abs(e - 3.2) < 0.55 && (x + z & 1) == 0 ? LAMP : e < 3 ? INLAY : FLOOR);
                q.use[q.g(x, z)] = WET;
                q.y[q.g(x, z)] = -1;
            } else if (e < 6.4) {
                v.set(x, 0, z, of(TRIM));
                if (Math.abs(x + 0.5 - mx) > 1.6 && Math.abs(z + 0.5 - mz) > 1.6) v.set(x, 1, z, of(TRIM, SLAB));
            }
        }
        for (int k = 0; k < 8; k++) {
            double a = (k + 0.5) * Math.PI / 4;
            int x = (int) Math.floor(mx + Math.cos(a) * 11), z = (int) Math.floor(mz + Math.sin(a) * 14);
            post(x, 0, z, 3);
        }
    }

    /** A lamp on a post of stone. */
    private void post(int x, int y, int z, int tall) {
        if (!air(x, y + 1, z)) return;
        v.put(x, y + 1, z, BASE);
        for (int k = 2; k <= tall; k++) v.set(x, y + k, z, of(TRIM, POST, 0));
        v.put(x, y + tall + 1, z, ORN);
        v.set(x, y + tall + 2, z, unit(24, x, y, z) < 0.7 ? Fix.CRYSTAL.of() : Fix.LANTERN.of());
    }

    /** The great gate at the nave's far end: two towers that lean in, and between them a way that closes in steps over one's head. */
    private void gate() {
        int x0 = 7, x1 = 14;
        for (int x = x0 - 3; x <= x1 + 1; x++) for (int z = FZ - 21; z <= FZ + 21; z++) {
            int o = off(z);
            double lean = 0;
            for (int k = 1; k <= 27; k++) {
                boolean tower = o >= 5 && o <= 20 - k / 7 && x >= x0 - 2 + k / 9 && x <= x1 + 1 - k / 9;
                double way = k < 9 ? 3.5 : 3.5 - (k - 8) * 0.75;
                boolean lintel = o < 5 && k <= 21 && x >= x0 + 1 && x <= x1 - 1 && o > way;
                if (!tower && !lintel || tower && o < 5) continue;
                boolean face = !tower ? x == x0 + 1 || x == x1 - 1 : x == x0 - 2 + k / 9 || x == x1 + 1 - k / 9 || o == 5 || o == 20 - k / 7;
                int part = k <= 2 ? BASE : k == 27 || k == 21 && lintel ? TRIM : k % 9 == 8 ? INLAY : face ? WALL : CORE;
                if (k > q.roof[q.g(x, z)]) continue;
                v.set(x, k, z, aged(of(part), x, k, z, 0.25));
                q.use[q.g(x, z)] = TAKEN;
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            Side f = new Side(v, 0, x1 + 1, FZ + s * 12 + 7, 15);
            f.piece("deep_twin", 5, 12);
            f.piece("wall_lamp", 6, 4);
        }
        v.put(x1 - 1, 18, FZ, ORN);
        for (int s = -1; s <= 1; s++) v.put(x1 - 1, 19, FZ + s, GLYPH);
        // the front it turns to the caves: lamps in its towers, lights under its vault and one on either side of the way
        v.put(x0 + 1, 18, FZ, ORN);
        for (int s = -1; s <= 1; s++) v.put(x0 + 1, 19, FZ + s, GLYPH);
        for (int s = -1; s <= 1; s += 2) {
            Side f = new Side(v, 2, x0 - 2, FZ + s * 12 - 7, 15);
            f.piece("deep_twin", 5, 12);
            for (int u : new int[]{2, 6, 10}) f.piece("wall_lamp", u, 4);
            int x = x0 - 4, z = FZ + s * 6;
            for (int y = 6; y > -8; y--) if (rock(x, y, z) && !rock(x, y + 1, z) && !rock(x, y + 2, z) && !rock(x, y + 3, z)) {
                v.put(x, y + 1, z, BASE);
                v.put(x, y + 2, z, TRIM);
                v.set(x, y + 3, z, Fix.CRYSTAL.of());
                break;
            }
        }
        for (int x = x0 + 2; x < x1; x += 2) for (int k = 8; k < 20; k++) if (whole(x, k + 1, FZ) && air(x, k, FZ)) {
            v.set(x, k, FZ, Fix.CRYSTAL.of(1));
            break;
        }
    }

    // ================================================================================================ the lake behind the portal

    private void lake() {
        // pillars that stand in it, an island between them, and what is left of the bridge that led there
        int mx = 170, mz = FZ, k0 = 0;
        for (int[] p : new int[][]{{160, 22}, {180, 18}}) for (int s = -1; s <= 1; s += 2) pillar(p[0], FZ + s * p[1], LAKE - 4, 3.4, k0++ == 1 ? 30 : 0);
        for (int x = mx - 13; x <= mx + 13; x++) for (int z = mz - 13; z <= mz + 13; z++) {
            double e = Math.hypot(x - mx, z - mz) + 1.5 * rough.rough(x / 4.0, z / 4.0);
            if (e > 11 || q.use(x, z) != WET) continue;
            int up = e < 7 ? QUAY : e < 9.5 ? LAKE + 1 : LAKE;
            for (int k = LAKE - 3; k <= up; k++) v.set(x, k, z, k == up ? aged(of(e < 7 ? FLOOR : CORE), x, k, z, 0.4) : of(CORE));
            for (int k = up + 1; k <= QUAY; k++) clear(x, k, z);
            q.y[q.g(x, z)] = (short) up;
            q.use[q.g(x, z)] = e < 7 ? COURT : TAKEN;
        }
        for (int x = 148; x < mx - 6; x++) for (int o = -2; o <= 2; o++) {
            double gone = rough.rough(x / 4.0, o * 0.6 + 9);
            boolean pier = Math.floorMod(x - 148, 5) == 0;
            if (Math.abs(o) == 2 && pier) for (int k = LAKE - 3; k < QUAY; k++) v.put(x, k, mz + o, BASE);
            if (gone > 0.25 && x > 151 && x < mx - 8) continue;
            v.set(x, QUAY, mz + o, aged(of(Math.abs(o) == 2 ? TRIM : FLOOR), x, QUAY, mz + o, 0.4));
            if (q.use(x, mz + o) == WET) {
                q.use[q.g(x, mz + o)] = LANE;
                q.y[q.g(x, mz + o)] = QUAY;
            }
        }
    }

    /** Crystals that have grown at the water's edge since, as they do by every pool down here, and on the cliff under the portal. */
    private void crystals() {
        for (int x = DIVIDE; x < 212; x++) for (int z = FZ - 46; z <= FZ + 46; z++) {
            boolean shore = false;
            for (int f = 0; f < 4; f++) for (int k = 1; k <= 2; k++) shore |= q.use(x + DX[f] * k, z + DZ[f] * k) == WET;
            int y = q.y(x, z);
            if (shore && q.use(x, z) != WET && unit(41, x, 0, z) < 0.075) {
                for (int k = y; k < y + 3; k++) if (whole(x, k, z) && air(x, k + 1, z)) {
                    v.set(x, k + 1, z, Fix.CRYSTAL.of(unit(42, x, k, z) < 0.6 ? 0 : 2));
                    break;
                }
            }
            if (x == DIVIDE + 1) for (int k = QUAY + 2; k < STAGE - 2; k++) if (whole(x - 1, k, z) && unit(43, x, k, z) < 0.02) stand(x, k, z, Fix.CRYSTAL_SIDE.of(0));
        }
    }

    // ================================================================================================ lights

    /** Lamps along the streets, by the doors, and on the parapets of the terraces. */
    private void lamps() {
        for (Quarter.Plot p : q.plots) if (p != null && p.house.door >= 0 && unit(22, p.x0, 0, p.z0) < 0.4) {
            int f = p.house.front, u = p.house.door + (unit(23, p.x0, 0, p.z0) < 0.5 ? 2 : -2), x = p.px(f, u), z = p.pz(f, u);
            if (whole(x, q.y(x, z), z) && whole(x + DX[f + 2 & 3], q.y(x, z) + 1, z + DZ[f + 2 & 3])) stand(x, q.y(x, z) + 1, z, Fix.LANTERN.of());
        }
        for (int x = 2; x < W - 2; x++) for (int z = 2; z < D - 2; z++) {
            byte u = q.use(x, z);
            if (u != LANE && u != STREET && u != COURT) continue;
            int cell = Math.floorDiv(x, 11) * 1000 + Math.floorDiv(z, 11);
            if ((int) (unit(21, cell, 0, 0) * 121) != Math.floorMod(x, 11) * 11 + Math.floorMod(z, 11)) continue;
            int y = q.y(x, z), wall = -1;
            for (int f = 0; f < 4; f++) if (whole(x + DX[f], y + 1, z + DZ[f]) && whole(x + DX[f], y + 2, z + DZ[f])) wall = f;
            if (wall >= 0) stand(x, y + 1, z, unit(25, x, y, z) < 0.45 ? Fix.CRYSTAL.of() : unit(25, x, y, z) < 0.75 ? Fix.CANDLES.of(2) : Fix.LANTERN.of());
            else if (x > 14 && (x > 54 || off(z) > 10)) post(x, y, z, 2);
        }
    }

    // ================================================================================================ sculk

    /** Where it has taken hold: the middles of its spread, and how far each reaches. */
    private final List<double[]> hearts = new ArrayList<>();

    /** Most of the sunken quarter is sculk's, and one of the quarters by the nave; the rest of the city one can walk in peace. */
    private void hearts() {
        int s = r.chance(0.5) ? 1 : -1;
        hearts.add(new double[]{170, FZ, 36});
        hearts.add(new double[]{r.between(158, 168), FZ + s * r.between(58, 66), 46});
        hearts.add(new double[]{r.between(198, 204), FZ - s * r.between(10, 28), 40});
        hearts.add(new double[]{r.between(170, 180), FZ - s * r.between(60, 68), 34});
        hearts.add(new double[]{r.between(38, 54), FZ + (r.chance(0.5) ? 1 : -1) * r.between(64, 70), 38});
    }

    /** How far sculk has spread over a column: more than nothing where there is any. */
    double taken(int x, int z) {
        // it never got up to the gallery, nor over the walk behind the portal
        if (x > DIVIDE && in(x, z) < 7 || x <= DIVIDE && off(z) < edge[side(z)][0][Math.max(0, x)] + 2) return -1;
        double most = -1;
        for (double[] h : hearts) most = Math.max(most, 1 - Math.hypot(x - h[0], z - h[1]) / h[2]);
        return most + 0.2 * wide.rough(x / 13.0 + 7, z / 13.0);
    }

    private void sculk() {
        for (double[] h : hearts) nest((int) h[0], (int) h[1], h[2]);
        for (int x = 1; x < W - 1; x++) for (int z = 1; z < D - 1; z++) {
            double t = taken(x, z);
            if (t <= -0.05 || in(x, z) <= 1) continue;
            int y = q.y(x, z);
            for (int k = y - 4; k <= Math.min(HI - 1, y + 34); k++) {
                int c = v.get(x, k, z);
                // the lamps there have long gone out
                if ((Fix.is(c, Fix.LANTERN) || Fix.is(c, Fix.CRYSTAL) || Fix.is(c, Fix.CRYSTAL_SIDE) || Fix.is(c, Fix.CANDLES)) && t > 0.1 && unit(31, x, k, z) < 0.85) clear(x, k, z);
                if (!whole(x, k, z)) continue;
                int open = 0;
                for (int f = 0; f < 6; f++) if (bare(x + (f < 4 ? DX[f] : 0), k + (f == 4 ? 1 : f == 5 ? -1 : 0), z + (f < 4 ? DZ[f] : 0))) open |= 1 << f;
                if (open == 0) continue;
                double g = 1.5 * t + 0.6 * rough.rough(x / 6.0, k / 5.0, z / 6.0) - 0.18 - Math.max(0, k - y - 3) * 0.028 + ((open & 16) != 0 ? 0.16 : 0);
                if (g > 0.2) v.put(x, k, z, SCULK);
                else if (g > -0.06) for (int f = 0; f < 6; f++) if ((open >> f & 1) != 0) {
                    // a vein on the block's side: it lies in the open place beside it, on that place's own opposite side
                    int i = x + (f < 4 ? DX[f] : 0), j = k + (f == 4 ? 1 : f == 5 ? -1 : 0), l = z + (f < 4 ? DZ[f] : 0), had = v.get(i, j, l);
                    int on = f < 4 ? 1 << (f + 2 & 3) : f == 4 ? 32 : 16;
                    v.set(i, j, l, of(VEIN, FACES, (part(had) == VEIN ? arg(had) : 0) | on));
                }
            }
        }
        grow();
    }

    private boolean bare(int x, int y, int z) {
        int p = part(v.get(x, y, z));
        return p == VOID || p == VEIN;
    }

    /** One of its hearts: a mound that has swallowed whatever stood there, and arms that reach from it over the roofs. */
    private void nest(int x, int z, double reach) {
        int y = q.y(x, z);
        double rad = 4 + reach / 9;
        for (int i = (int) (x - rad - 3); i <= x + rad + 3; i++) for (int k = (int) (z - rad - 3); k <= z + rad + 3; k++) for (int j = y - 1; j <= y + rad + 2; j++) {
            double e = Math.sqrt(Solid.sq(i - x) + Solid.sq((j - y) * 1.35) + Solid.sq(k - z)) + 2.2 * rough.rough(i / 4.0, j / 4.0, k / 4.0);
            if (e < rad && v.in(i, j, k) && q.use(i, k) != ROCK) v.put(i, j, k, SCULK);
        }
        int arms = r.between(5, 7);
        double from = r.unit() * 6.28;
        for (int n = 0; n < arms; n++) {
            double a = from + n * 6.283 / arms + r.range(-0.3, 0.3), long1 = r.range(0.45, 0.8) * reach, up = r.range(9, 17);
            double ex = x + Math.cos(a) * long1, ez = z + Math.sin(a) * long1;
            int ey = q.on((int) ex, (int) ez) ? q.y((int) ex, (int) ez) : y;
            for (double t = 0; t <= 1; t += 0.02) {
                double bend = 1.2 * Math.sin(t * 7 + n), px = x + (ex - x) * t - Math.sin(a) * bend, pz = z + (ez - z) * t + Math.cos(a) * bend, py = y + 2 + (ey - y - 2) * t + up * 4 * t * (1 - t) * (1 - 0.35 * t);
                double thick = 1.75 - 1.15 * t;
                int b = (int) Math.ceil(thick);
                for (int i = -b; i <= b; i++) for (int j = -b; j <= b; j++) for (int k = -b; k <= b; k++) {
                    int cx = (int) Math.floor(px) + i, cy = (int) Math.floor(py) + j, cz = (int) Math.floor(pz) + k;
                    if (Math.sqrt(Solid.sq(cx + 0.5 - px) + Solid.sq(cy + 0.5 - py) + Solid.sq(cz + 0.5 - pz)) <= thick && v.in(cx, cy, cz) && in(cx, cz) > 7 && cy <= q.roof[q.g(cx, cz)]) v.put(cx, cy, cz, SCULK);
                }
            }
        }
    }

    /** How far a sensor hears, and a little more. */
    private static final double HEARS = 10;

    /** Whether somebody walks in peace within hearing of a place. */
    private boolean heard(int x, int y, int z) {
        int b = (int) HEARS;
        for (int i = -b; i <= b; i++) for (int k = -b; k <= b; k++) {
            if (!q.walked(x + i, z + k) || taken(x + i, z + k) > 0) continue;
            if (Math.sqrt(i * i + k * k + Solid.sq(q.y(x + i, z + k) + 1 - y)) < HEARS) return true;
        }
        return false;
    }

    /** What grows on it: catalysts about its hearts, sensors, and here and there a shrieker; none of them where it would hear those who keep to the calm streets. */
    private void grow() {
        List<int[]> tops = new ArrayList<>();
        for (int x = 1; x < W - 1; x++) for (int z = 1; z < D - 1; z++) {
            if (taken(x, z) < 0.12) continue;
            for (int k = q.y(x, z) - 1; k < Math.min(HI - 1, q.y(x, z) + 16); k++) if (part(v.get(x, k, z)) == SCULK && bare(x, k + 1, z) && bare(x, k + 2, z)) tops.add(new int[]{x, k, z});
        }
        for (int k = tops.size() - 1; k > 0; k--) {
            int o = r.below(k + 1);
            int[] t = tops.get(k);
            tops.set(k, tops.get(o));
            tops.set(o, t);
        }
        List<int[]> had = new ArrayList<>();
        int shriekers = 0, sensors = 0, catalysts = 0;
        for (int[] t : tops) {
            double g = taken(t[0], t[2]), u = r.unit();
            int kind = catalysts < 26 && g > 0.5 && u < 0.4 ? 2 : shriekers < 17 && g > 0.3 && u > 0.7 ? 1 : sensors < 88 ? 0 : 3;
            if (kind == 3) break;
            boolean apart = true;
            for (int[] o : had) {
                double far = gap(o, t);
                apart &= far >= (kind == 1 && o[3] == 1 ? 13 : kind == 2 && o[3] == 2 ? 6 : kind == o[3] ? 4.5 : 2.2);
            }
            if (!apart || kind != 2 && heard(t[0], t[1] + 1, t[2])) continue;
            had.add(new int[]{t[0], t[1], t[2], kind});
            if (kind == 2) {
                v.set(t[0], t[1], t[2], Fix.CATALYST.of());
                catalysts++;
            } else {
                v.set(t[0], t[1] + 1, t[2], (kind == 1 ? Fix.SHRIEKER : Fix.SENSOR).of());
                if (kind == 1) shriekers++;
                else sensors++;
            }
        }
        // a shrieker that no sensor ever wakes is only an ornament: each has two close by
        for (int[] s : List.copyOf(had)) {
            if (s[3] != 1) continue;
            int near = 0;
            for (int[] o : had) if (o[3] == 0 && gap(o, s) < 7) near++;
            for (int[] t : tops) {
                if (near >= 2) break;
                double far = gap(t, s);
                if (far > 6.5 || far < 2) continue;
                boolean apart = true;
                for (int[] o : had) apart &= gap(o, t) >= (o[3] == 0 ? 3 : 1.5);
                if (!apart || heard(t[0], t[1] + 1, t[2])) continue;
                had.add(new int[]{t[0], t[1], t[2], 0});
                v.set(t[0], t[1] + 1, t[2], Fix.SENSOR.of());
                near++;
            }
        }
    }

    private static double gap(int[] a, int[] b) { return Math.sqrt(Solid.sq(a[0] - b[0]) + Solid.sq(a[1] - b[1]) + Solid.sq(a[2] - b[2])); }

    // ================================================================================================ what else is there

    /** Blue lichen on the stones, in streaks, and vines that hang glowing from the vault over the upper city. */
    private void lichen() {
        for (int n = 0; n < 420; n++) {
            int x = r.between(4, DIVIDE + 6), z = r.between(4, D - 5);
            double w = wide.rough(x / 16.0 - 20, z / 16.0);
            if (in(x, z) < 6 || w < 0.05 || taken(x, z) > -0.1) continue;
            int top = q.roof[q.g(x, z)], y = q.y(x, z);
            while (top < HI && air(x, top, z)) top++;
            if (!whole(x, top, z) || part(v.get(x, top, z)) != NATIVE || top - y < 14) continue;
            hang(x, top, z, r.between(2, 5 + (int) (14 * w)));
        }
        for (int x = 1; x < W - 1; x++) for (int z = 1; z < D - 1; z++) {
            if (in(x, z) <= 1 || taken(x, z) > 0.05) continue;
            double w = wide.rough(x / 9.0, z / 9.0 + 30);
            if (w < 0.12) continue;
            for (int k = q.y(x, z) + 1; k <= q.roof[q.g(x, z)]; k++) {
                if (!air(x, k, z) || unit(33, x, k, z) > 0.5 * w) continue;
                int on = 0;
                for (int f = 0; f < 4; f++) if (whole(x + DX[f], k, z + DZ[f])) on |= 1 << f;
                if (on != 0) v.set(x, k, z, of(MOSS, FACES, on));
            }
        }
    }

    /** What light a thing gives there. Lanterns count for nothing: with Esoterra Core they have burnt out. */
    private static int glow(int c) {
        int p = part(c);
        if (p == LAMP) return 15;
        if (p == MOSS && kind(c) == FACES) return 4;
        if (p != FIX) return 0;
        if (Fix.is(c, Fix.CRYSTAL)) return (arg(c) & 3) < 2 ? 10 : 6;
        if (Fix.is(c, Fix.CRYSTAL_SIDE) || Fix.is(c, Fix.FIRE) || Fix.is(c, Fix.VINE_TIP)) return 10;
        if (Fix.is(c, Fix.CANDLES)) return 3 + 3 * (arg(c) & 3);
        return Fix.is(c, Fix.VINE) || Fix.is(c, Fix.CATALYST) ? 6 : 0;
    }

    /** The streets that are not the sculk's are never quite dark: so one sees from afar where one may walk. */
    private void light() {
        Light lum = new Light(v, Reaches::glow);
        int n = 0;
        int[] order = new int[W * D];
        for (int g = 0; g < order.length; g++) if (q.walked(g / D, g % D) && taken(g / D, g % D) <= -0.03) order[n++] = g;
        for (int i = n - 1; i > 0; i--) {
            int j = r.below(i + 1), t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
        for (int i = 0; i < n; i++) {
            int x = order[i] / D, z = order[i] % D, y = q.y(x, z);
            if (!air(x, y + 1, z) || !air(x, y + 2, z) || lum.at(x, y + 2, z) >= 3.4 + 1.6 * wide.at(x / 12.0, 7.5, z / 12.0)) continue;
            int[] at = brighten(x, y, z);
            if (at != null) lum.from(at[0], at[1], at[2], at[0], at[1], at[2]);
        }
    }

    /** A crystal on the nearest wall, a lamp let into it, or something that stands at its foot. */
    private int[] brighten(int x, int y, int z) {
        int first = r.below(4);
        double u = r.unit();
        for (int e = 1; e <= 5; e++) for (int n = 0; n < 4; n++) {
            int f = first + n & 3, i = x + DX[f] * e, j = z + DZ[f] * e, h = y + 3, a = i - DX[f], b = j - DZ[f];
            if (!whole(i, h, j) || !whole(i, h - 1, j) || !air(a, h, b) || !air(a, h - 1, b)) continue;
            if (u < 0.5) {
                v.set(a, h, b, Fix.CRYSTAL_SIDE.of(f + 2 & 3));
                return new int[]{a, h, b};
            }
            if (u < 0.75 && whole(i, h + 1, j)) {
                v.set(i, h, j, of(LAMP));
                return new int[]{i, h, j};
            }
            int foot = q.y(a, b) + 1;
            if (whole(a, foot - 1, b) && air(a, foot, b) && air(a, foot + 1, b)) {
                v.set(a, foot, b, u < 0.9 ? Fix.CRYSTAL.of() : Fix.CANDLES.of(3));
                return new int[]{a, foot, b};
            }
        }
        if (!air(x, y + 3, z) || !air(x, y + 4, z) || off(z) < 4 && x < DIVIDE) return null;
        for (int f = 0; f < 4; f++) if (!q.walked(x + DX[f], z + DZ[f])) return null;
        post(x, y, z, 2);
        v.set(x, y + 4, z, Fix.CRYSTAL.of());
        return new int[]{x, y + 4, z};
    }

    /** Chests, most of them where the sculk is, and stones with runes in them. */
    private void left() {
        List<int[]> near = new ArrayList<>(), calm = new ArrayList<>();
        Walk w = new Walk(v);
        w.from(17, 1, FZ);
        for (int[] c : q.corners) if (air(c[0], c[1], c[2]) && w.reached(c[0], c[2], c[1], c[1])) (taken(c[0], c[2]) > 0.15 ? near : calm).add(c);
        List<int[]> set = new ArrayList<>();
        for (int n = 0, tries = 0; n < 21 && tries < 900; tries++) {
            List<int[]> of = n < 15 ? near : calm;
            if (of.isEmpty()) break;
            int[] c = of.get(r.below(of.size()));
            boolean apart = air(c[0], c[1], c[2]);
            for (int[] o : set) apart &= Math.hypot(o[0] - c[0], o[2] - c[2]) > 15;
            if (!apart) continue;
            set.add(c);
            v.set(c[0], c[1], c[2], Fix.CHEST.of(c[3]));
            chests.add(new Chest(c[0], c[1], c[2], n == 14 ? "minecraft:chests/ancient_city_ice_box" : "minecraft:chests/ancient_city"));
            n++;
        }
        int runes = r.between(3, 5);
        for (int tries = 0; tries < 60000 && runes > 0; tries++) {
            int x = r.between(4, W - 5), z = r.between(4, D - 5), y = q.y(x, z) + 2, c = v.get(x, y, z);
            if (part(c) != WALL || kind(c) != OCT || arg(c) != FULL || tint(c) != 0 && q.at(x, z) == null) continue;
            boolean seen = false;
            for (int f = 0; f < 4; f++) seen |= air(x + DX[f], y, z + DZ[f]) && air(x + DX[f], y - 1, z + DZ[f]);
            if (!seen) continue;
            v.set(x, y, z, Fix.RUNE_REACHES.of(0));
            runes--;
        }
    }

    /** How much of what one can walk on is sculk's, 0 to 1. */
    public double share() {
        int all = 0, lost = 0;
        for (int x = 0; x < W; x++) for (int z = 0; z < D; z++) if (q.walked(x, z)) {
            all++;
            if (taken(x, z) > 0) lost++;
        }
        return lost / (double) all;
    }

    /** How far a sensor in truth hears. */
    static final double EARSHOT = 8.5;

    /** For the preview and the tests: how much of the streets one gets to, how much of those without sculk by way of these alone and unheard, and whether so to the portal. */
    record Reached(double streets, double calm, boolean portal, int chestsLost) {}

    Reached reach() {
        Walk all = new Walk(v), quiet = new Walk(v);
        for (int x = 0; x < W; x++) for (int z = 0; z < D; z++) for (int y = LO; y <= HI; y++) if (Fix.is(v.get(x, y, z), Fix.SENSOR)) quiet.shun(x, y, z, EARSHOT);
        for (Walk w : List.of(all, quiet)) w.from(17, 1, FZ);
        return new Reached(all.share(g -> q.walked(g / D, g % D), g -> q.y(g / D, g % D) + 1), quiet.share(g -> q.walked(g / D, g % D) && taken(g / D, g % D) <= 0, g -> q.y(g / D, g % D) + 1),
                quiet.reached(PX - 3, FZ, 0, 3), (int) chests.stream().filter(c -> !all.beside(c.x(), c.y(), c.z())).count());
    }
}
