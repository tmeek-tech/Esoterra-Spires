package com.esoterra.spires.city;

import java.util.Arrays;

import static com.esoterra.spires.city.Part.*;

/**
 * Lets a building stand empty for a very long time. Wood was the first to go, so none is ever drawn: floors and roofs of timber have left only the
 * sockets of their beams. Then the stone: tops break off along a slanting line, a side opens in a gash, whatever has lost what held it up comes
 * down, and what came down lies in heaps at the foot. Last the green moves in.
 */
final class Age {
    /**
     * How a building fared.
     *
     * @param harm   0 (hardly touched) to 1 (all but gone)
     * @param keep   how much of its height is left at the break, 0 to 1 (1: its top still stands)
     * @param slant  how steeply the break leans, in rows to a block
     * @param gashes sides torn open
     * @param holes  smaller breaches
     * @param green  how much grows on it, 0 to 1
     * @param bare   how much of its vaults and domes is gone, 0 to 1
     */
    record Fate(double harm, double keep, double slant, int gashes, int holes, double green, double bare) {
        Fate(double harm, double keep, double slant, int gashes, int holes, double green) { this(harm, keep, slant, gashes, holes, green, 0); }

        /** Weathered and grown over, but whole. */
        static Fate worn(double green) { return new Fate(0.15, 1, 0, 0, 0, green, 0); }
    }

    /** How green a building must be for moss and bushes to take hold on it. */
    static final double DRY = 0.3;

    final Vox v;
    private final Rand r;
    private final Noise n;
    private final Fate f;
    /** What came down in each column, in eighths of a block. */
    private final int[] fallen;
    /** Blocks beside a break. */
    private final byte[] raw;

    private Age(Vox v, Rand r, Fate f) {
        this.v = v;
        this.r = r;
        this.f = f;
        this.n = new Noise(r.next());
        this.fallen = new int[v.w * v.d];
        this.raw = new byte[v.a.length];
    }

    /** How far heaps may lie outside a building's drawing. */
    static final int MARGIN = 6;

    /** A building as time left it, and the heaps round its foot in half blocks for each of its columns and {@code margin} round them. */
    record Ruin(Vox v, byte[] heap, int margin) {}

    /** {@code house}: what the plan knows of it, if it is a house; else null. */
    static Ruin ruin(Vox v, Rand r, Fate f, House house) {
        Age a = new Age(v, r, f);
        a.vaults();
        a.shear();
        for (int i = 0; i < f.gashes; i++) a.gash();
        for (int i = 0; i < f.holes; i++) a.hole();
        a.hold();
        a.edges();
        a.rims();
        a.wear();
        byte[] h = a.heaps();
        a.floors();
        if (house != null && house.tree > 0) a.tree(house);
        a.green();
        return new Ruin(v.trim(), h, MARGIN);
    }

    // ================================================================================================ breaking

    private void drop(int x, int y, int z) {
        int k = v.i(x, y, z), c = v.a[k];
        if (c == 0) return;
        if (heavy(c)) fallen[x * v.d + z] += kind(c) == OCT ? Integer.bitCount(arg(c)) : 2;
        v.a[k] = 0;
    }

    /** Vaults and domes, where they are gone, go in wide ragged holes; {@link Part#RIB}s hold on longer than the skin between them. */
    private void vaults() {
        if (f.bare <= 0) return;
        Noise q = new Noise(r.next());
        for (int x = 0; x < v.w; x++) for (int z = 0; z < v.d; z++) for (int y = 2; y <= v.hi; y++) {
            int p = part(v.get(x, y, z));
            if (p != WEB && p != ROOF && p != RIB && p != TILE) continue;
            double g = 0.5 + 0.62 * q.rough(x / 8.0, y / 10.0, z / 8.0);
            if (g < f.bare * (p == RIB ? 0.55 : 1)) drop(x, y, z);
            else if (p == WEB) v.set(x, y, z, as(v.get(x, y, z), WALL));
        }
    }

    /** The top gone along a line that leans, ragged where it broke. */
    private void shear() {
        if (f.keep >= 1) return;
        int top = 1;
        for (int x = 0; x < v.w; x++) for (int z = 0; z < v.d; z++) top = Math.max(top, v.top(x, z));
        double a = r.unit() * Math.PI * 2, dx = Math.cos(a) * f.slant, dz = Math.sin(a) * f.slant, cx = v.w / 2.0, cz = v.d / 2.0, at = 1 + (top - 1) * f.keep, ragged = Math.min(4.5, 1.5 + top * 0.06);
        for (int x = 0; x < v.w; x++)
            for (int z = 0; z < v.d; z++) {
                double line = at + (x - cx) * dx + (z - cz) * dz + ragged * n.rough(x / 5.5, z / 5.5) + (Rand.unit(r.fork(3).next(), x, z) - 0.5) * 1.2;
                for (int y = Math.max(1, (int) Math.ceil(line)); y <= v.hi; y++) drop(x, y, z);
            }
    }

    /** One side torn open from the top down, wide above and narrow below. */
    private void gash() {
        int top = 1;
        for (int x = 0; x < v.w; x++) for (int z = 0; z < v.d; z++) top = Math.max(top, v.top(x, z));
        double a = r.unit() * Math.PI * 2, c = Math.cos(a), s = Math.sin(a), cx = v.w / 2.0, cz = v.d / 2.0;
        double foot = top * r.range(0.1, 0.55) * (1.2 - f.harm), wide = Math.min(v.w, v.d) * r.range(0.16, 0.3), lean = r.range(-0.25, 0.25);
        for (int x = 0; x < v.w; x++)
            for (int z = 0; z < v.d; z++) {
                double out = (x + 0.5 - cx) * c + (z + 0.5 - cz) * s, off = (z + 0.5 - cz) * c - (x + 0.5 - cx) * s;
                if (out < 0.5) continue;
                for (int y = Math.max(1, (int) foot); y <= v.hi; y++) {
                    double up = (y - foot) / Math.max(6, top - foot);
                    double w = wide * Math.sqrt(Math.max(0, up)) * 1.35 + 2.2 * n.rough(x / 6.0, y / 5.0, z / 6.0);
                    if (Math.abs(off - lean * (y - foot)) < w) drop(x, y, z);
                }
            }
    }

    /** A breach somewhere in the walls. */
    private void hole() {
        for (int guard = 0; guard < 60; guard++) {
            int x = r.below(v.w), z = r.below(v.d), y = r.between(1, Math.max(2, v.top(x, z)));
            if (!stone(v.get(x, y, z))) continue;
            double q = r.range(1.6, 2.4 + 2.6 * f.harm);
            int b = (int) Math.ceil(q) + 2;
            for (int i = x - b; i <= x + b; i++) for (int k = z - b; k <= z + b; k++) for (int j = Math.max(1, y - b); j <= y + b; j++)
                if (v.in(i, j, k) && Math.sqrt(Solid.sq(i - x) + Solid.sq((j - y) * 0.8) + Solid.sq(k - z)) + 1.6 * n.rough(i / 3.5, j / 3.5, k / 3.5) < q) drop(i, j, k);
            return;
        }
    }

    // ================================================================================================ what still holds

    /** How far a part may reach out from what bears it. */
    private static int reach(int c) {
        return switch (part(c)) {
            case ROOF, RIB, TILE -> 16;
            case METAL, LAMP -> 24;
            case COLUMN, GLASS, TRACERY -> kind(c) == OCT ? 2 : 3;
            case SOIL, WATER -> 1;
            default -> 3;
        };
    }

    /**
     * Takes down whatever hangs in the air: stone stands on stone, reaches out a few blocks at most, or lies as a beam or an arch between two
     * places that both stand.
     */
    private void hold() {
        int H = v.h, D = v.d, W = v.w, N = v.a.length;
        int[] cost = new int[N];
        Arrays.fill(cost, 99);
        int[] q = new int[N * 2 + 16];
        int[][] near = {{D * H, 1, 0}, {-D * H, -1, 0}, {H, 0, 1}, {-H, 0, -1}};
        int head = N, tail = N;
        for (int x = 0; x < W; x++)
            for (int z = 0; z < D; z++)
                for (int y = v.lo; y <= Math.min(1, v.hi); y++) {
                    int k = v.i(x, y, z);
                    if (!heavy(v.a[k])) continue;
                    cost[k] = 0;
                    q[tail++] = k;
                }
        for (int round = 0; round < 6; round++) {
            while (head < tail) {
                int k = q[head++], y = k % H, xz = k / H, x = xz / D, z = xz % D, c = cost[k];
                if (y + 1 < H && heavy(v.a[k + 1]) && c < cost[k + 1] && c <= reach(v.a[k + 1])) {
                    cost[k + 1] = c;
                    q[--head] = k + 1;
                }
                if (c >= 24) continue;
                for (int[] m : near) {
                    int nx = x + m[1], nz = z + m[2];
                    if (nx < 0 || nz < 0 || nx >= W || nz >= D) continue;
                    int o = k + m[0];
                    if (heavy(v.a[o]) && c + 1 < cost[o] && c + 1 <= reach(v.a[o]) && tail < q.length) {
                        cost[o] = c + 1;
                        q[tail++] = o;
                    }
                }
                if (y > 0 && heavy(v.a[k - 1]) && c + 1 < cost[k - 1] && c + 1 <= reach(v.a[k - 1]) && tail < q.length) {
                    cost[k - 1] = c + 1;
                    q[tail++] = k - 1;
                }
            }
            // runs that lie between two standing ends
            head = N;
            tail = N;
            for (int axis = 0; axis < 2; axis++) {
                int step = axis == 0 ? D * H : H, len = axis == 0 ? W : D, lines = axis == 0 ? D : W;
                for (int l = 0; l < lines; l++)
                    for (int y = 0; y < H; y++) {
                        int base = (axis == 0 ? l * H : l * D * H) + y, from = -1;
                        for (int i = 0; i < len; i++) {
                            int k = base + i * step;
                            if (!heavy(v.a[k])) {
                                from = -1;
                                continue;
                            }
                            if (cost[k] < 99) {
                                if (from >= 0 && i - from > 1 && i - from <= 16)
                                    for (int j = from + 1; j < i; j++) {
                                        int o = base + j * step;
                                        cost[o] = Math.min(cost[o], 2);
                                        if (tail < q.length) q[tail++] = o;
                                    }
                                from = i;
                            }
                        }
                    }
            }
            if (head == tail) break;
        }
        for (int x = 0; x < W; x++) for (int z = 0; z < D; z++) for (int y = v.lo; y <= v.hi; y++) {
            int k = v.i(x, y, z);
            if (heavy(v.a[k]) && cost[k] == 99) drop(x, y, z);
        }
    }

    // ================================================================================================ edges

    private boolean solid(int x, int y, int z) { return stone(v.get(x, y, z)); }

    /** What has weight: stone, and the soil and water in gardens and basins. */
    private static boolean heavy(int c) { return stone(c) || part(c) == SOIL || part(c) == WATER; }

    /** Breaks that weathered: here and there the topmost stone of a broken wall slopes down from its taller neighbour. */
    private void edges() {
        // what lies beside something that fell
        for (int x = 0; x < v.w; x++)
            for (int z = 0; z < v.d; z++) {
                if (fallen[x * v.d + z] == 0) continue;
                int t = v.top(x, z);
                if (t > 1) for (int y = Math.max(v.lo, t - 2); y <= t; y++) raw[v.i(x, y, z)] = 1;
            }
        long s = r.next();
        for (int x = 0; x < v.w; x++)
            for (int z = 0; z < v.d; z++) {
                int t = v.top(x, z);
                if (t < 2 || raw[v.i(x, t, z)] == 0) continue;
                int c = v.get(x, t, z);
                if (kind(c) != OCT || arg(c) != FULL || part(c) == METAL || part(c) == STATUE) continue;
                double u = Rand.unit(s, x, z);
                int up = -1, best = 0;
                for (int q = 0; q < 4; q++) {
                    int o = v.top(x + DX[q], z + DZ[q]);
                    if (o > t && o - t > best) {
                        best = o - t;
                        up = q;
                    }
                }
                if (up >= 0 && u < 0.45) v.set(x, t, z, c & ~255 | arg(stair(WALL, up)));
                else if (u > 0.78) v.set(x, t, z, c & ~255 | SLAB);
            }
    }

    /**
     * A roof of bronze ends at the wall it rests on, in a course of stone. Green metal right over a wall would run down it, and not only with the rain:
     * Distant Horizons gives a wall the colour of what lies on its head ({@link #brink}).
     */
    private void rims() {
        for (int x = 0; x < v.w; x++) for (int z = 0; z < v.d; z++) {
            int t = v.top(x, z), y = t;
            while (y > 1 && part(v.get(x, y, z)) == ROOF) y--;
            if (y == t || t - y > 4) continue;
            int run = 0;
            while (run < 3 && stone(v.get(x, y - run, z)) && part(v.get(x, y - run, z)) != WEB && part(v.get(x, y - run, z)) != RIB) run++;
            if (run == 3) for (int j = y + 1; j <= t; j++) v.set(x, j, z, as(v.get(x, j, z), TRIM));
        }
    }

    // ================================================================================================ weather

    /** Facing that has come away from the core, cracks near the breaks, moss where water lies and runs. */
    private void wear() {
        Noise bare = new Noise(r.next()), damp = new Noise(r.next()), crack = new Noise(r.next());
        for (int x = 0; x < v.w; x++)
            for (int z = 0; z < v.d; z++) {
                int t = v.top(x, z);
                for (int y = v.lo; y <= t; y++) {
                    int k = v.i(x, y, z), c = v.a[k];
                    int p = part(c);
                    if (!stone(c) || p == METAL || p == GLYPH || p == LAMP || p == ROOF || p == GLASS) continue;
                    double brk = fallen[x * v.d + z] > 0 ? Math.max(0, 1 - (t - y) / 7.0) : 0;
                    double low = Math.max(0, 1 - Math.max(0, y) / 6.0);
                    if (p == WALL && bare.rough(x / 8.0, y / 7.0, z / 8.0) > 0.62 - 0.55 * f.harm - 0.35 * brk) c = as(c, CORE);
                    boolean lit = v.get(x, y + 1, z) == 0;
                    double wet = damp.rough(x / 7.0, y / 9.0, z / 7.0) + 0.45 * low + (lit ? 0.18 : 0) - (y > 18 ? 0.12 : 0);
                    if (wet > 0.72 - 0.3 * f.green) c = worn(c, MOSSY);
                    else if (crack.rough(x / 4.0, y / 4.0, z / 4.0) > 0.7 - 0.25 * f.harm - 0.3 * brk) c = worn(c, CRACKED);
                    v.a[k] = c;
                }
            }
    }

    // ================================================================================================ what fell

    /** Heaps at the foot, in half blocks: most near the wall it fell from, spread until they lie. */
    private byte[] heaps() {
        int W = v.w + 2 * MARGIN, D = v.d + 2 * MARGIN;
        double[] h = new double[W * D];
        double cx = v.w / 2.0, cz = v.d / 2.0;
        for (int x = 0; x < v.w; x++)
            for (int z = 0; z < v.d; z++) {
                double vol = Math.min(9, fallen[x * v.d + z] / 8.0) * 0.24;
                if (vol <= 0) continue;
                for (int k = 0; k < 4; k++) {
                    // most falls outward, some of it in
                    double q = r.range(-2, 5), dx = x + 0.5 - cx, dz = z + 0.5 - cz, l = Math.max(1, Math.hypot(dx, dz));
                    int i = (int) Math.floor(x + 0.5 + dx / l * q + r.range(-2, 2)) + MARGIN, j = (int) Math.floor(z + 0.5 + dz / l * q + r.range(-2, 2)) + MARGIN;
                    if (i < 1 || j < 1 || i >= W - 1 || j >= D - 1) continue;
                    h[i * D + j] += vol / 4;
                }
            }
        for (int pass = 0; pass < 14; pass++)
            for (int x = 0; x < W; x++)
                for (int z = 0; z < D; z++)
                    for (int q = 0; q < 4; q++) {
                        int i = x + DX[q], j = z + DZ[q];
                        if (i < 0 || j < 0 || i >= W || j >= D) continue;
                        double over = h[x * D + z] - h[i * D + j] - 0.7;
                        if (over <= 0) continue;
                        h[x * D + z] -= over * 0.25;
                        h[i * D + j] += over * 0.25;
                    }
        Noise rough = new Noise(r.next());
        byte[] b = new byte[h.length];
        for (int x = 0; x < W; x++) for (int z = 0; z < D; z++) {
            int e = Math.min(Math.min(x, z), Math.min(W - 1 - x, D - 1 - z));
            // thin spreads break up into patches, and nothing reaches the drawing's edge
            double q = h[x * D + z] * 2 * Math.min(1, e / 4.0) + 0.9 * rough.rough(x / 4.0, z / 4.0) - 0.75;
            b[x * D + z] = (byte) Math.max(0, Math.min(14, Math.round(h[x * D + z] < 0.05 ? 0 : q)));
        }
        return b;
    }

    // ================================================================================================ the green

    /** Whether a block has nothing but sky over it. */
    private boolean sky(int x, int y, int z) {
        for (int k = y + 1; k <= v.hi; k++) if (!open(v.get(x, k, z)) && part(v.get(x, k, z)) != IVY) return false;
        return true;
    }

    /** Paved floors under the open sky: turf, moss and gravel in drifts, with the old floor between. */
    private void floors() {
        Noise turf = new Noise(r.next());
        for (int x = 0; x < v.w; x++)
            for (int z = 0; z < v.d; z++) {
                int c = v.get(x, 0, z);
                if (part(c) != FLOOR && part(c) != PAVE && part(c) != INLAY || solid(x, 1, z)) continue;
                double a = turf.rough(x / 6.0, z / 6.0) + (sky(x, 1, z) ? 0.25 : -0.35) + 0.3 * (f.green - 0.5);
                if (a > 0.32) v.set(x, 0, z, of(SOIL));
                else if (a > 0.18) v.set(x, 0, z, of(MOSS));
                else if (a > 0.08) v.set(x, 0, z, worn(c, CRACKED));
            }
    }

    /**
     * Whether a column's top is the head of a wall or the brink of a ledge, with a drop beside it. Little grows there, and not only for want of soil:
     * Distant Horizons gives the colour of what one can walk through to the stone right under it, and the colour that is uppermost in a column to much
     * of what lies below, so that a poppy on a wall is a red wall to somebody far off.
     */
    private boolean brink(int x, int y, int z) {
        for (int q = 0; q < 4; q++) if (v.top(x + DX[q], z + DZ[q]) < y - 2) return true;
        return false;
    }

    /** Whether the wall under a column's top shows from the side further down, as it does below a cornice. No flower stands over it, for the same reason. */
    private boolean shows(int x, int y, int z) {
        for (int j = 1, open = 0; j <= 12 && y - j > 0 && solid(x, y - j, z); j++)
            for (int q = 0; q < 4; q++) if (!whole(v.get(x + DX[q], y - j, z + DZ[q])) && ++open > 2) return true;
        return false;
    }

    /** Whether something that grows may hang down to a place: not if there is stone right under it, but for the ground. */
    private boolean hangs(int x, int y, int z) { return y <= 1 || !stone(v.get(x, y - 1, z)); }

    private void green() {
        Noise ivy = new Noise(r.next()), moss = new Noise(r.next());
        long s = r.next();
        // moss and small growth on what lies open to the rain
        for (int x = 0; x < v.w; x++)
            for (int z = 0; z < v.d; z++) {
                boolean open = true;
                for (int y = v.hi - 1; y >= 1; y--) {
                    int c = v.get(x, y, z);
                    if (c == 0) continue;
                    if (!open) break;
                    open = false;
                    if (part(c) == METAL || part(c) == ROOF || part(c) == STATUE || kind(c) != OCT || !stone(c) && part(c) != SOIL) break;
                    boolean flat = arg(c) == FULL;
                    double m = moss.rough(x / 5.0, z / 5.0) + 0.55 * (f.green - 0.45), u = Rand.unit(s, x, y, z);
                    if (part(c) == SOIL) {
                        if (u < 0.35) v.set(x, y + 1, z, of(TUFT, PLANT, 0));
                        else if (u < 0.5 && !brink(x, y, z) && !shows(x, y, z)) v.set(x, y + 1, z, of(BLOOM, PLANT, 0));
                        break;
                    }
                    if (!flat || f.green < DRY) break;
                    boolean brink = brink(x, y, z);
                    if (brink && m < 0.43) break;
                    if (m > 0.27) {
                        v.set(x, y, z, of(MOSS));
                        if (u < 0.45) v.set(x, y + 1, z, of(TUFT, PLANT, 0));
                        else if (u < 0.55 && !brink && !shows(x, y, z)) v.set(x, y + 1, z, of(BLOOM, PLANT, 0));
                    } else if (m > -0.05) v.set(x, y + 1, z, of(MOSS, CARPET, 0));
                }
            }
        // what hangs from the undersides of arches, sills and jetties
        for (int x = 1; x < v.w - 1; x++)
            for (int z = 1; z < v.d - 1; z++)
                for (int y = 4; y < v.hi; y++) {
                    if (!solid(x, y, z) || v.get(x, y - 1, z) != 0 || arg(v.get(x, y, z)) != FULL && kind(v.get(x, y, z)) == OCT && (arg(v.get(x, y, z)) & 15) == 0) continue;
                    if (Rand.unit(s ^ 91, x, y, z) > 0.16 * f.green + 0.1 * Math.max(0, moss.rough(x / 5.0 + 9, z / 5.0))) continue;
                    int len = 1 + (int) (Rand.unit(s ^ 92, x, y, z) * 4.2 * f.green);
                    int free = 0;
                    while (free < len && y - free - 1 > 1 && v.get(x, y - free - 1, z) == 0 && hangs(x, y - free - 1, z)) free++;
                    for (int j = 1; j <= free; j++) v.set(x, y - j, z, of(TRAIL, PLANT, j == free ? 1 : 0));
                }
        // moss on damp faces
        for (int x = 1; x < v.w - 1; x++)
            for (int z = 1; z < v.d - 1; z++)
                for (int y = 1; y < Math.min(v.hi, 40); y++) {
                    int c = v.get(x, y, z);
                    if (Part.wear(c) != MOSSY || !whole(c)) continue;
                    for (int q = 0; q < 4; q++) if (v.get(x + DX[q], y, z + DZ[q]) == 0 && hangs(x + DX[q], y, z + DZ[q]) && Rand.unit(s ^ 93, x * 4 + q, y, z) < 0.55 * f.green) v.set(x + DX[q], y, z + DZ[q], of(MOSS, FACES, 1 << (q + 2 & 3)));
                }
        // ivy down the walls from wherever it found a hold
        for (int x = 1; x < v.w - 1; x++)
            for (int z = 1; z < v.d - 1; z++)
                for (int q = 0; q < 4; q++) {
                    int ax = x + DX[q], az = z + DZ[q];
                    for (int y = v.hi - 1; y > 1; y--) {
                        // the head of a sheer face: stone here, open air beside it, no wall face over it there
                        if (!whole(v.get(x, y, z)) || v.get(ax, y, az) != 0 || whole(v.get(x, y + 1, z)) && v.get(ax, y + 1, az) == 0) continue;
                        double g = ivy.rough((x + z) / 6.0, y / 14.0, (x - z) / 6.0) + 0.95 * (f.green - 0.45);
                        if (g < 0.34) continue;
                        int len = 1 + (int) ((g - 0.3) * 34 * (0.25 + 0.75 * Rand.unit(s ^ 77, x * 4 + q, y, z)));
                        for (int j = 0; j < len && y - j >= 1; j++) {
                            if (v.get(ax, y - j, az) != 0 || !whole(v.get(x, y - j, z)) || !hangs(ax, y - j, az)) break;
                            v.set(ax, y - j, az, of(IVY, FACES, 1 << (q + 2 & 3)));
                        }
                    }
                }
        // bushes that took root on broken tops
        int tries = f.green < DRY ? 0 : (int) (v.w * v.d / 90.0 * f.green * 4);
        for (int k = 0; k < tries; k++) {
            int x = r.between(2, v.w - 3), z = r.between(2, v.d - 3), y = v.top(x, z);
            if (y < 4 || !whole(v.get(x, y, z)) || !solid(x + 1, y, z) && !solid(x, y, z + 1) && !solid(x - 1, y, z) || brink(x, y, z) && !r.chance(0.15)) continue;
            bush(x, y + 1, z, r.range(1.1, 2.1));
        }
    }

    /** The tree a house has in it, or on it. */
    private void tree(House o) {
        int p = o.pad();
        if (o.tree == 1) {
            for (int guard = 0; guard < 12; guard++) {
                int x = r.between(p + 2, v.w - p - 3), z = r.between(p + 2, v.d - p - 3);
                if (solid(x, 1, z) || !sky(x, 1, z) || solid(x + 1, 1, z) || solid(x - 1, 1, z) || solid(x, 1, z + 1) || solid(x, 1, z - 1)) continue;
                for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) if (stone(v.get(x + i, 0, z + k)) && r.chance(0.8)) v.set(x + i, 0, z + k, of(SOIL));
                v.set(x, 0, z, of(SOIL));
                // it reached for the light between the walls
                int walls = 0;
                for (int q = 0; q < 4; q++) walls = Math.max(walls, v.top(q == 0 ? p : q == 2 ? v.w - p - 1 : x, q == 1 ? p : q == 3 ? v.d - p - 1 : z));
                Grove.tree(v, r, x, 1, z, Math.max(6, Math.min(17, walls + r.between(-3, 2))), r.range(3.2, Math.min(5.4, 2.6 + Math.min(o.w, o.d) * 0.22)));
                return;
            }
            return;
        }
        for (int guard = 0; guard < 40; guard++) {
            boolean e = r.chance(0.5);
            int x = e ? r.chance(0.5) ? p : v.w - p - 1 : r.between(p, v.w - p - 1), z = e ? r.between(p, v.d - p - 1) : r.chance(0.5) ? p : v.d - p - 1, y = v.top(x, z);
            if (y < 4 || !whole(v.get(x, y, z)) || v.get(x, y + 1, z) != 0) continue;
            Grove.roots(v, r, x, y + 1, z, r.between(6, 10));
            v.set(x, y + 1, z, of(LOG));
            Grove.tree(v, r, x, y + 1, z, r.between(4, 8), r.range(2.8, 4.4));
            return;
        }
    }

    /** A low round bush: nothing but leaves, so that there is no wood anywhere in a building. */
    private void bush(int x, int y, int z, double q) {
        v.set(x, y, z, of(LEAF));
        int b = (int) Math.ceil(q);
        for (int i = -b; i <= b; i++) for (int k = -b; k <= b; k++) for (int j = 0; j <= b; j++)
            if (Math.sqrt(i * i + k * k + (j - 0.4) * (j - 0.4) * 1.6) < q + 0.35 * (r.unit() - 0.4)) if (v.get(x + i, y + j, z + k) == 0) v.set(x + i, y + j, z + k, of(LEAF));
    }
}
