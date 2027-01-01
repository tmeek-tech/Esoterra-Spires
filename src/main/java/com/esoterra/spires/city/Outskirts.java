package com.esoterra.spires.city;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What lies outside a city's walls. The town was wider once: an older wall ran round it a bowshot farther out, lower than the one that stands, and when it
 * was given up most of its stones went into the new one. Pieces of it are left, with stumps of its towers and of the gates where the roads went through;
 * between them and the city, and a little way beyond, lies what is left of the people who lived out there: in pockets, near the roads, most of it no
 * higher than a step.
 * <p>
 * All of it is laid on the land as that is. It is planned last and by chances of its own, and nothing in the city asks after it, so that a city is the
 * same with it and without.
 */
final class Outskirts {
    /** How far from a city's middle anything of it may lie, along either axis: a little less than what the city answers for. */
    static final int REACH = 336;

    /** What a column holds: nothing; an old road, its kerb, a path; stones in a line where the wall went; stones that came off it; its foot, its face and its heart; a piece of it that is no higher than a man; a ruin. */
    static final int NONE = 0, ROAD = 1, KERB = 2, PATH = 3, LINE = 4, STREWN = 5, FOOT = 6, FACE = 7, HEART = 8, LOW = 9, RUIN = 10;
    /** Which bits of {@link #at} tell that, and what the others say of the wall: the walk on its head is whole; it is on the outer side; a merlon stands there. */
    static final int WHAT = 15, WALK = 16, OUTER = 32, MERLON = 64;

    /** How far the outer wall stood from the city's own, and how near it came to it. */
    private static final double APART = 54, NEAREST = 38;
    /** How high it was. */
    private static final int TALL = 9;
    /** How far a place may lie over or under the lie of the land round it. */
    private static final double ODD = 11;
    /** Half its thickness, and that of its face. */
    private static final double THICK = 2.35, SKIN = 1.35;

    private final City c;
    private final Land land;
    private final Rand r;
    private final int x0, z0, n = 2 * REACH + 1, kind;
    private final byte[] what;
    /** For roads how much is left of them, in hundredths; for the wall the row its stones end at, in half blocks; for what came off it how high that lies, in half blocks. */
    private final short[] up;
    private final Noise rough, worn;
    /** Those of the city's own buildings that reach out over its walls. */
    private final List<Lot> own = new ArrayList<>();
    /** How many of them stand there. */
    private int lots;

    Outskirts(City c, Land land) {
        this.c = c;
        this.land = land;
        this.r = new Rand(Rand.hash(c.seed, 0x6F757473L, 0x6B697274L));
        this.x0 = c.cx - REACH;
        this.z0 = c.cz - REACH;
        this.what = new byte[n * n];
        this.up = new short[n * n];
        this.kind = land.kind(c.cx, c.cz);
        this.rough = new Noise(r.next());
        this.worn = new Noise(r.next());
        for (Lot l : c.lots) if (corners(l.x0, l.z0, l.w, l.d, true) > -16) own.add(l);
        Ring ring = new Ring(r.fork(1));
        List<Road> roads = roads(ring, r.fork(2));
        works(ring, r.fork(3));
        ring.lay(r.fork(4));
        wayside(roads, r.fork(5));
        people(ring, roads, r.fork(6));
    }

    // ================================================================================================ asking

    private boolean on(int x, int z) { return x >= x0 && z >= z0 && x < x0 + n && z < z0 + n; }

    private int g(int x, int z) { return (x - x0) * n + z - z0; }

    /** What lies in a column ({@link #WHAT}), and what else there is to say of it. */
    int at(int x, int z) { return on(x, z) ? what[g(x, z)] : NONE; }

    int up(int x, int z) { return on(x, z) ? up[g(x, z)] : 0; }

    /** Whether anything of it lies in a square. */
    boolean any(int ax, int az, int bx, int bz) {
        for (int x = Math.max(ax, x0); x <= Math.min(bx, x0 + n - 1); x++) for (int z = Math.max(az, z0), k = g(x, z); z <= Math.min(bz, z0 + n - 1); z++, k++) if (what[k] != NONE) return true;
        return false;
    }

    /** The same of what is made of stone and stands or lies thick, and not of a road or a path that grass may grow on. */
    boolean stones(int ax, int az, int bx, int bz) {
        for (int x = Math.max(ax, x0); x <= Math.min(bx, x0 + n - 1); x++)
            for (int z = Math.max(az, z0), k = g(x, z); z <= Math.min(bz, z0 + n - 1); z++, k++) if ((what[k] & WHAT) >= STREWN) return true;
        return false;
    }

    // ================================================================================================ the ground

    /** The land's height at a column: where the city has drawn it after itself as it drew it, elsewhere as it is. */
    double ground(int x, int z) { return c.outside(x + 0.5, z + 0.5) >= 32 ? land.ground(x, z) : c.land(x, z); }

    /** Whether the land lies over the water there, be it by a single step. */
    private boolean dry(double x, double z) { return c.survey.raw(x, z) > c.survey.sea - 0.5; }

    /** Whether a column is dry and of the city's own kind of land. */
    private boolean good(double x, double z) { return dry(x, z) && Site.like(land.kind((int) Math.floor(x), (int) Math.floor(z)), kind); }

    /** How far the nearest (or the farthest) of a rectangle's corners and the middles of its sides lies outside the walls. */
    private double corners(int ax, int az, int w, int d, boolean farthest) {
        double q = farthest ? -1e9 : 1e9;
        for (int i = 0; i <= 2; i++) for (int k = 0; k <= 2; k++) {
            double o = c.outside(ax + w * i / 2.0, az + d * k / 2.0);
            q = farthest ? Math.max(q, o) : Math.min(q, o);
        }
        return q;
    }

    private Age.Fate fate(double x, double z) { return new Age.Fate(Math.min(0.94, c.harm(x, z) + 0.1), 1, 0, 0, 0, c.green(x, z)); }

    /**
     * Sets something down with its middle at a place; null where that would not do: in the city's way or in another's, too near the walls, on a slope, in the
     * water, in a land of another kind.
     *
     * @param apart how many blocks it keeps from whatever is there
     */
    private Lot put(Lot.Kind k, int a, int b, int d, String thing, double x, double z, int turn, int apart, Age.Fate f, int tint) {
        Vox t = thing == null ? null : Pieces.thing(thing);
        int[] s = t != null ? new int[]{t.w, t.d} : City.size(k, a, b, d);
        int w = (turn & 1) == 0 ? s[0] : s[1], h = (turn & 1) == 0 ? s[1] : s[0], ax = (int) Math.floor(x - w / 2.0 + 0.5), az = (int) Math.floor(z - h / 2.0 + 0.5);
        int far = REACH - Age.MARGIN - 1;
        if (ax < c.cx - far || az < c.cz - far || ax + w > c.cx + far || az + h > c.cz + far) return null;
        for (int i = ax - apart; i < ax + w + apart; i++)
            for (int j = az - apart; j < az + h + apart; j++) {
                int u = at(i, j) & WHAT;
                if (u == RUIN || u == ROAD || u == KERB || u >= FOOT) return null;
            }
        if (corners(ax, az, w, h, false) < 12) return null;
        for (Lot l : own) if (ax < l.x0 + l.w + 3 && ax + w > l.x0 - 3 && az < l.z0 + l.d + 3 && az + h > l.z0 - 3) return null;
        int rise = k == Lot.Kind.REMAIN ? Remains.shape(a).rise : 2;
        double lo = 1e9, hi = -1e9, sum = 0;
        for (int i = 0; i <= 2; i++)
            for (int j = 0; j <= 2; j++) {
                int px = ax + (w - 1) * i / 2, pz = az + (h - 1) * j / 2;
                if (((i | j) & 1) == 0 && !good(px + 0.5, pz + 0.5)) return null;
                double y = ground(px, pz);
                lo = Math.min(lo, y);
                hi = Math.max(hi, y);
                sum += y / 9;
            }
        // nobody lived on the head of a lone rock or at the bottom of a pit
        if (hi - lo > rise + 0.5 || Math.abs(sum - c.survey.ground(x, z)) > ODD) return null;
        // nor round a rock or over a hole that lies between the places asked about so far
        if (w > 7 || h > 7) for (int i = 1; i < w - 1; i += 3)
            for (int j = 1; j < h - 1; j += 3) {
                double y = ground(ax + i, az + j);
                if (y < lo - 2 || y > hi + 2) return null;
            }
        Lot l = c.addAt(k, ax, az, w, h, (int) Math.round(sum + (hi - sum) * 0.3), turn & 3, f, a, b, d, thing);
        l.tint = tint;
        l.outer = true;
        lots++;
        // a tower lets the wall run up to it
        boolean round = k == Lot.Kind.REMAIN && Remains.shape(a) == Remains.Shape.BASTION;
        int in = k == Lot.Kind.REMAIN && Remains.shape(a) == Remains.Shape.OUTGATE ? 2 : 0;
        for (int i = ax + in; i < ax + w - in; i++) for (int j = az + in; j < az + h - in; j++) {
            if (round && Solid.oct(i + 0.5 - ax - w / 2.0, j + 0.5 - az - h / 2.0) > 4.2 || !on(i, j)) continue;
            what[g(i, j)] = RUIN;
        }
        return l;
    }

    private Lot remain(Remains.Shape s, int[] m, double x, double z, int turn, int apart, int tint) { return put(Lot.Kind.REMAIN, s.ordinal(), m[0], m[1], null, x, z, turn, apart, fate(x, z), tint); }

    /** The quarter turn that has a front look from a place to another: 0 for the south, clockwise. */
    private static int facing(double dx, double dz) { return (Math.abs(dx) > Math.abs(dz) ? dx > 0 ? 0 : 2 : dz > 0 ? 1 : 3) - 1 & 3; }

    // ================================================================================================ the outer wall

    /** A length of the wall that is left, from one place along it to another: how high it stands, and which of its ends are broken. */
    private record Piece(double from, double len, double tall, boolean high, double fallA, double fallB, double breach, double wide) {}

    /** The line the outer wall ran along: straight from one corner to the next, with a corner every fifty blocks or so and a gate wherever a road goes out. */
    private final class Ring {
        /** Its corners in order, and how far along it each lies. {@code gate}: the side whose road goes out there, or -1; {@code stiff}: one beside a gate, that keeps the wall straight there. */
        final double[] x, z, s;
        final int[] gate;
        final boolean[] stiff;
        final int m;
        final double long_;
        /** Along it, block by block: how high the ground lies, smoothed, and how far it is to the nearest place where no wall can stand. */
        final double[] base, clear;
        /** How far from the middle it runs on each side of the city. */
        final double[] out = new double[4];
        final List<Piece> pieces = new ArrayList<>();
        /** How far to either side of a corner something stands already. */
        final double[] left, right;

        Ring(Rand r) {
            int dirs = 90;
            double[] e = new double[dirs];
            for (int i = 0; i < dirs; i++) for (int k = -3; k <= 3; k++) e[i] = Math.max(e[i], c.edge((i + k) * 2 * Math.PI / dirs));
            for (int pass = 0; pass < 4; pass++) {
                double[] was = e.clone();
                for (int i = 0; i < dirs; i++) e[i] = (was[(i + dirs - 1) % dirs] + 2 * was[i] + was[(i + 1) % dirs]) / 4;
            }
            boolean[] road = new boolean[4];
            for (int[] g : c.gates) road[g[2]] = true;
            for (int q = 0; q < 4; q++) out[q] = Math.min(REACH - 22, Math.max(at(e, q * Math.PI / 2), c.edge(q * Math.PI / 2)) + APART);
            List<double[]> l = new ArrayList<>();
            double beside = 26;
            for (int q = 0; q < 4; q++) {
                int o = q + 1 & 3;
                double ax = Part.DX[q], az = Part.DZ[q], a0 = q * Math.PI / 2, a1 = a0 + Math.PI / 2;
                if (road[q]) {
                    l.add(new double[]{ax * out[q] + az * beside, az * out[q] - ax * beside, -1, 1});
                    l.add(new double[]{ax * out[q], az * out[q], q, 1});
                    l.add(new double[]{ax * out[q] - az * beside, az * out[q] + ax * beside, -1, 1});
                    a0 += Math.atan2(beside, out[q]);
                } else l.add(new double[]{ax * out[q], az * out[q], -1, 0});
                if (road[o]) a1 -= Math.atan2(beside, out[o]);
                int k = Math.max(2, (int) Math.round((a1 - a0) * (out[q] + out[o]) / 2 / 54));
                for (int i = 1; i < k; i++) {
                    double a = a0 + (a1 - a0) * (i + r.range(-0.16, 0.16)) / k, d = at(e, a) + APART + r.range(-6, 7);
                    l.add(new double[]{Math.cos(a) * d, Math.sin(a) * d, -1, 0});
                }
            }
            this.m = l.size();
            // nowhere does it come too near the city, nor farther out than the city answers for
            for (int pass = 0; pass < 5; pass++)
                for (int i = 0; i < m; i++) {
                    double[] a = l.get(i), b = l.get((i + 1) % m);
                    double least = 1e9;
                    for (int k = 0; k <= 12; k++) least = Math.min(least, c.outside(c.cx + a[0] + (b[0] - a[0]) * k / 12, c.cz + a[1] + (b[1] - a[1]) * k / 12));
                    for (double[] p : new double[][]{a, b}) {
                        if (p[3] != 0) continue;
                        double d = Math.hypot(p[0], p[1]), by = least < NEAREST ? 1 + (NEAREST - least) / d : 1, far = Math.max(Math.abs(p[0]), Math.abs(p[1])) * by;
                        if (far > REACH - 22) by *= (REACH - 22) / far;
                        p[0] *= by;
                        p[1] *= by;
                    }
                }
            this.x = new double[m + 1];
            this.z = new double[m + 1];
            this.s = new double[m + 1];
            this.gate = new int[m];
            this.stiff = new boolean[m];
            this.left = new double[m];
            this.right = new double[m];
            for (int i = 0; i <= m; i++) {
                double[] p = l.get(i % m);
                x[i] = c.cx + 0.5 + p[0];
                z[i] = c.cz + 0.5 + p[1];
                if (i > 0) s[i] = s[i - 1] + Math.hypot(x[i] - x[i - 1], z[i] - z[i - 1]);
                if (i == m) break;
                gate[i] = (int) p[2];
                stiff[i] = p[3] != 0;
            }
            this.long_ = s[m];
            int len = (int) Math.ceil(long_);
            double[] h = new double[len];
            boolean[] bad = new boolean[len];
            for (int i = 0; i < len; i++) {
                double[] p = place(i);
                double lo = 1e9, hi = -1e9;
                for (int k = -1; k <= 1; k++) {
                    double qx = p[0] + p[2] * 5 * k, qz = p[1] + p[3] * 5 * k, y = c.land((int) Math.floor(qx), (int) Math.floor(qz));
                    lo = Math.min(lo, y);
                    hi = Math.max(hi, y);
                    if (k == 0) h[i] = y;
                    bad[i] |= !dry(qx, qz) || c.water != null && qx > c.water.x0() - 3 && qx < c.water.x1() + 4 && qz > c.water.z0() - 3 && qz < c.water.z1() + 4;
                }
                bad[i] |= hi - lo > 6 || (i & 3) == 0 && !Site.like(land.kind((int) Math.floor(p[0]), (int) Math.floor(p[1])), kind);
            }
            this.base = new double[len];
            for (int i = 0; i < len; i++) {
                double t = 0, w = 0;
                for (int k = -12; k <= 12; k++) {
                    double q = 13 - Math.abs(k);
                    t += q * h[Math.floorMod(i + k, len)];
                    w += q;
                }
                base[i] = t / w;
                double[] p = place(i);
                if (Math.abs(base[i] - h[i]) > 3.5 || Math.abs(h[(i + 5) % len] - h[Math.floorMod(i - 5, len)]) > 7 || Math.abs(h[i] - c.survey.ground(p[0], p[1])) > ODD) bad[i] = true;
            }
            this.clear = new double[len];
            Arrays.fill(clear, 999);
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < len; i++) clear[i] = bad[i] ? 0 : Math.min(clear[i], clear[Math.floorMod(i - 1, len)] + 1);
                for (int i = len - 1; i >= 0; i--) clear[i] = bad[i] ? 0 : Math.min(clear[i], clear[(i + 1) % len] + 1);
            }
        }

        private static double at(double[] e, double a) {
            double u = a / (2 * Math.PI) * e.length;
            int i = (int) Math.floor(u);
            double f = u - i;
            return e[Math.floorMod(i, e.length)] * (1 - f) + e[Math.floorMod(i + 1, e.length)] * f;
        }

        /** A place along it: x, z, and which way is out. */
        double[] place(double at) {
            double t = at - Math.floor(at / long_) * long_;
            int i = 0;
            while (i < m - 1 && s[i + 1] <= t) i++;
            double l = Math.max(0.01, s[i + 1] - s[i]), f = (t - s[i]) / l, dx = (x[i + 1] - x[i]) / l, dz = (z[i + 1] - z[i]) / l;
            return new double[]{x[i] + (x[i + 1] - x[i]) * f, z[i] + (z[i + 1] - z[i]) * f, dz, -dx};
        }

        int i(double at) { return Math.min(base.length - 1, (int) (at - Math.floor(at / long_) * long_)); }

        /** Whether the wall can have stood along a length of it. */
        boolean stands(double from, double to) {
            for (double k = from; k <= to; k += 2) if (clear[i(k)] < 1) return false;
            return true;
        }

        // -------------------------------------------------------------------------------------------- what is left of it

        /** How much of a piece still stands at a place along it, 0 to 1; less than nothing past its ends. */
        private double left(Piece p, double in) {
            double a = p.fallA <= 0 ? in >= 0 ? 1 : -1 : in / p.fallA, b = p.fallB <= 0 ? in <= p.len ? 1 : -1 : (p.len - in) / p.fallB, t = Math.min(1, Math.min(a, b));
            if (t <= 0) return t;
            t = t * t * (3 - 2 * t);
            if (p.wide > 0) t *= 1 - 0.85 * Math.exp(-Solid.sq((in - p.breach) / p.wide));
            return t;
        }

        void piece(Rand r, double from, double len, double tall, boolean high, boolean openA, boolean openB) {
            if (len < 6) return;
            boolean breach = len > 30 && r.chance(0.7);
            pieces.add(new Piece(from, len, tall, high, openA ? r.range(3.5, high ? 11 : 6) : 0, openB ? r.range(3.5, high ? 11 : 6) : 0, len * r.range(0.35, 0.65), breach ? r.range(2.5, 5) : 0));
        }

        /** Somewhere at least it stands as high as it was: if chance would have it otherwise, the longest piece of it does. */
        void whole() {
            int k = -1;
            for (int i = 0; i < pieces.size(); i++) {
                Piece p = pieces.get(i);
                if (p.high && p.tall >= TALL && p.len > 16) return;
                if (k < 0 || p.len + (p.high ? 50 : 0) > pieces.get(k).len + (pieces.get(k).high ? 50 : 0)) k = i;
            }
            if (k < 0) return;
            Piece p = pieces.get(k);
            pieces.set(k, new Piece(p.from, p.len, TALL, true, p.fallA, p.fallB, p.breach, 0));
        }

        /** Lays what is left of it into the columns: the wall itself, and the stones that came off it. */
        void lay(Rand r) {
            // between two towers, here and there, a length of it that stands alone
            int last = -1;
            for (int i = 0; i <= 2 * m; i++) {
                int k = i % m;
                if (stiff[k] && gate[k] < 0) continue;
                if (last >= 0) {
                    double from = s[last] + right[last], to = s[k] - left[k] + (k <= last ? long_ : 0), free = to - from;
                    if (free > 26 && r.chance(0.46)) {
                        double len = r.range(10, Math.min(28, free - 14)), at = from + r.range(6, free - len - 6);
                        boolean high = r.chance(0.5);
                        piece(r, at, len, high ? r.range(4.5, TALL) : r.range(1.4, 3.4), high, true, true);
                    }
                    if (i >= m) break;
                }
                last = k;
            }
            float[] off = new float[n * n], along = new float[n * n];
            Arrays.fill(off, 99);
            int b = 10;
            for (int i = 0; i < m; i++) {
                double l = Math.max(0.01, s[i + 1] - s[i]), dx = (x[i + 1] - x[i]) / l, dz = (z[i + 1] - z[i]) / l;
                for (int px = Math.max(x0, (int) Math.min(x[i], x[i + 1]) - b); px <= Math.min(x0 + n - 1, (int) Math.max(x[i], x[i + 1]) + b); px++)
                    for (int pz = Math.max(z0, (int) Math.min(z[i], z[i + 1]) - b); pz <= Math.min(z0 + n - 1, (int) Math.max(z[i], z[i + 1]) + b); pz++) {
                        double u = px + 0.5 - x[i], v = pz + 0.5 - z[i], t = Math.max(0, Math.min(l, u * dx + v * dz)), side = u * dz - v * dx, d = Math.hypot(u - dx * t, v - dz * t);
                        int k = g(px, pz);
                        if (d >= Math.abs(off[k])) continue;
                        off[k] = (float) (side < 0 ? -d : d);
                        along[k] = (float) (s[i] + t);
                    }
            }
            for (int px = x0; px < x0 + n; px++)
                for (int pz = z0; pz < z0 + n; pz++) {
                    int k = g(px, pz);
                    if (Math.abs(off[k]) < b && what[k] == NONE) column(px, pz, k, off[k], along[k]);
                }
        }

        private void column(int px, int pz, int k, double o, double at) {
            double a = Math.abs(o), best = -1, in = 0;
            Piece p = null;
            for (Piece q : pieces) {
                double t = at - q.from + 8;
                t = t - Math.floor(t / long_) * long_ - 8;
                if (t > q.len + 8) continue;
                double f = left(q, t);
                if (p == null || f * q.tall > best * p.tall) {
                    p = q;
                    best = f;
                    in = t;
                }
            }
            int i = i(at);
            double firm = Math.min(1, clear[i] / 6);
            if (p == null || best <= -0.9) {
                // nothing of it but the stones it stood on, and those not everywhere
                if (a < 1.7 && firm > 0.5 && worn.rough(at / 34, 7.7) > -0.02 && worn.rough(px / 4.0, pz / 4.0) > -0.12) set(k, LINE, 0);
                return;
            }
            double f = Math.max(0, best) * firm, rows = p.tall * f;
            boolean whole = p.high && p.tall >= TALL - 0.5 && f > 0.96 && worn.rough(at / 15, 21.3) > -0.22;
            if (!whole) rows += 1.1 * worn.rough(px / 3.2, pz / 3.2) + 0.7 * worn.rough(at / 5, 3.1) - 0.3 * a - 0.2;
            else rows = TALL;
            if (a <= THICK && rows >= 0.7) {
                boolean face = a > SKIN;
                if (p.high) set(k, (face ? FACE : HEART) | (whole ? WALK : 0) | (o > 0 ? OUTER : 0) | (whole && o > 0 && face && Math.floorMod((int) Math.floor(at), 4) < 2 ? MERLON : 0), (int) Math.round(2 * Math.round(base[i]) + 2 * rows));
                else set(k, LOW | (o > 0 ? OUTER : 0), (int) Math.round(2 * rows));
                return;
            }
            if (a <= 1.8 && best > 0 && worn.rough(px / 3.0, pz / 3.0) > -0.3) {
                set(k, LINE, 0);
                return;
            }
            // its foot, and the piers that prop it up from outside
            if (p.high && o > 0 && a <= THICK + 1 && rows >= 3.5) {
                boolean pier = Math.floorMod((int) Math.floor(at - p.from), 11) < 2 && in > 3 && in < p.len - 3;
                set(k, (pier ? FACE : FOOT) | OUTER, pier ? (int) Math.round(2 * Math.round(base[i]) + 2 * Math.min(rows - 2, 5.5)) : 0);
                return;
            }
            // what came down from there lies nearest to where the most of it is gone
            double lost = Math.max(0, Math.min(1, (p.high ? TALL - 1.5 - Math.max(0, rows) : 2.4 - rows) / (p.high ? TALL : 4))), near = a <= THICK ? 1 : Math.exp(-(a - THICK) / 2.4);
            double by = in < 0 ? Math.max(0, 1 + in / 7) : in > p.len ? Math.max(0, 1 - (in - p.len) / 7) : 1;
            double heap = lost * near * by * firm * (p.high ? 5.4 : 2.6) + 1.5 * rough.rough(px / 3.4, pz / 3.4) - 1.1;
            int half = (int) Math.round(heap);
            if (half <= 0 && Rand.unit(c.seed ^ 0x5374, px, pz) < 0.13 * near * by * firm) half = 1 + (int) (2 * Rand.unit(c.seed ^ 0x5375, px, pz));
            if (half > 0) set(k, STREWN, Math.min(6, half));
        }
    }

    private void set(int k, int code, int row) {
        what[k] = (byte) code;
        up[k] = (short) row;
    }

    /** The gates of the outer wall, its towers, and the wall on either side of them: what was built best has lasted longest. */
    private void works(Ring ring, Rand r) {
        for (int i = 0; i < ring.m; i++) {
            double x = ring.x[i], z = ring.z[i], s = ring.s[i], h = Math.min(0.94, c.harm(x, z) + 0.1), g = c.green(x, z);
            int q = ring.gate[i];
            if (q >= 0) {
                boolean great = q == c.axis;
                int half = great ? 4 : 3, flank = half + 6;
                if (!ring.stands(s - flank - 2, s + flank + 2)) continue;
                // the road goes on under it
                byte[] kept = lift(x, z, half + 11);
                Age.Fate f = great ? new Age.Fate(h * 0.7, r.range(0.86, 1), r.range(0.1, 0.3), 0, 4, g) : new Age.Fate(h, r.range(0.4, 0.86), r.range(0.3, 0.8), r.below(2), 4, g);
                Lot l = put(Lot.Kind.REMAIN, Remains.Shape.OUTGATE.ordinal(), half, 0, null, x, z, q - 1 & 3, 0, f, 0);
                drop(kept, x, z, half + 11, half);
                if (l == null) continue;
                for (int e = -1; e <= 1; e += 2) {
                    double len = r.range(12, 34);
                    boolean high = great || r.chance(0.8);
                    ring.piece(r, e > 0 ? s + flank : s - flank - len, len, high ? great || r.chance(0.5) ? TALL : r.range(5, 8) : r.range(2, 3.6), high, e < 0, e > 0);
                    if (e > 0) ring.right[i] = flank + len;
                    else ring.left[i] = flank + len;
                }
                continue;
            }
            if (ring.stiff[i] || !ring.stands(s - 7, s + 7)) continue;
            double u = r.unit();
            if (u > 0.74) continue;
            boolean high = u < 0.52;
            double a = Math.atan2(z - c.cz, x - c.cx);
            int turn = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? Math.cos(a) > 0 ? 3 : 1 : Math.sin(a) > 0 ? 0 : 2;
            Age.Fate f = high ? new Age.Fate(h, Math.min(1, r.range(0.62, 1.12)), r.range(0.15, 0.7), r.chance(0.4) ? 1 : 0, 2, g) : new Age.Fate(h, r.range(0.12, 0.34), r.range(0.1, 0.5), 0, 0, g);
            if (put(Lot.Kind.REMAIN, Remains.Shape.BASTION.ordinal(), 0, 0, null, x, z, turn, 0, f, 0) == null) continue;
            double tall = high ? r.chance(0.55) ? TALL : r.range(5, 8.5) : r.range(1.2, 3.2), la = r.range(high ? 9 : 7, high ? 30 : 18), lb = r.range(high ? 9 : 7, high ? 30 : 18);
            ring.piece(r, s - la, la + lb, tall, high, true, true);
            ring.left[i] = la;
            ring.right[i] = lb;
        }
        ring.whole();
    }

    /** Takes up what lies round a place for as long as something is set down there, and puts it back in the passage through that. */
    private byte[] lift(double x, double z, int by) {
        int s = 2 * by + 1, ax = (int) Math.floor(x) - by, az = (int) Math.floor(z) - by;
        byte[] l = new byte[s * s];
        for (int i = 0; i < s; i++) for (int k = 0; k < s; k++) if (on(ax + i, az + k)) {
            l[i * s + k] = what[g(ax + i, az + k)];
            what[g(ax + i, az + k)] = NONE;
        }
        return l;
    }

    private void drop(byte[] l, double x, double z, int by, int half) {
        int s = 2 * by + 1, ax = (int) Math.floor(x) - by, az = (int) Math.floor(z) - by;
        boolean alongX = Math.abs(x - c.cx) > Math.abs(z - c.cz);
        for (int i = 0; i < s; i++) for (int k = 0; k < s; k++) {
            if (!on(ax + i, az + k) || l[i * s + k] == NONE) continue;
            int o = g(ax + i, az + k);
            if (what[o] == NONE || Math.abs(alongX ? k - by : i - by) <= half) what[o] = l[i * s + k];
        }
    }

    // ================================================================================================ the roads

    /** A road from one of the city's gates out into the land, block by block: x, z, half its breadth, how much is left of it, which way it runs. */
    private record Road(int q, boolean great, int gate, List<double[]> at) {}

    private List<Road> roads(Ring ring, Rand r) {
        List<Road> l = new ArrayList<>();
        float[] aside = new float[n * n];
        Arrays.fill(aside, 99);
        for (int[] g : c.gates) {
            int q = g[2];
            boolean great = q == c.axis;
            Rand o = r.fork(q);
            Noise sway = new Noise(o.next());
            double a0 = q * Math.PI / 2, x = g[0] + 0.5, z = g[1] + 0.5, to = Math.hypot(g[0] - c.cx, g[1] - c.cz);
            int gate = (int) Math.round(ring.out[q] - to), end = gate + 12 + o.between(24, 36), wrong = 0;
            List<double[]> at = new ArrayList<>();
            for (int k = 1; k <= end; k++) {
                double a = a0 + (k <= gate + 11 ? 0 : 1.1 * sway.at(k / 26.0, 3.7 * q) * Math.min(1, (k - gate - 11) / 12.0));
                x += Math.cos(a);
                z += Math.sin(a);
                if (k < 6) continue;
                if (Math.max(Math.abs(x - c.cx), Math.abs(z - c.cz)) > REACH - 6) break;
                wrong = good(x, z) ? 0 : wrong + 1;
                if (wrong > 4) break;
                double t = (k - 6.0) / (end - 6);
                at.add(new double[]{x, z, great ? 4.3 - 1.5 * t : 2.9 - 1.1 * t, 0.98 - 0.78 * Math.pow(t, 0.8), Math.cos(a), Math.sin(a), k});
            }
            for (double[] p : at) {
                int b = (int) Math.ceil(p[2] + 1);
                for (int i = (int) Math.floor(p[0]) - b; i <= (int) Math.floor(p[0]) + b; i++)
                    for (int k = (int) Math.floor(p[1]) - b; k <= (int) Math.floor(p[1]) + b; k++) {
                        double d = Math.hypot(i + 0.5 - p[0], k + 0.5 - p[1]);
                        if (!on(i, k) || d > p[2] + 1 || d >= aside[g(i, k)] || c.outside(i + 0.5, k + 0.5) < 3.4) continue;
                        aside[g(i, k)] = (float) d;
                        set(g(i, k), d > p[2] ? KERB : ROAD, (int) Math.round(100 * p[3] - (d > p[2] ? 6 : 12 * d / p[2])));
                    }
            }
            if (at.size() > 10) l.add(new Road(q, great, gate, at));
        }
        return l;
    }

    private static final String[] LEFT = {"stele", "tomb", "urn", "plinth", "glyph_stone", "bench"};

    /** What stands beside the roads: the dead lay outside the walls, where whoever came and went had to pass them. */
    private void wayside(List<Road> roads, Rand r) {
        for (Road o : roads) {
            // two figures before the great gate, for whoever came up to it
            if (o.great) for (double[] p : o.at) {
                if (p[6] != o.gate + 13) continue;
                int half = r.between(15, 19), wide = City.size(Lot.Kind.FIGURE, half, 0, 0)[0];
                for (int s = -1; s <= 1; s += 2) {
                    double d = s * (p[2] + 2 + wide / 2.0), x = p[0] - p[5] * d, z = p[1] + p[4] * d;
                    put(Lot.Kind.FIGURE, half, r.chance(0.4) ? 1 : 0, 0, null, x, z, o.q - 1 & 3, 0, new Age.Fate(0.4, s > 0 == r.chance(0.5) ? r.range(0.85, 1) : r.range(0.4, 0.8), r.range(0.1, 0.5), 0, r.below(2), c.green(x, z)), 0);
                }
            }
            int side = r.chance(0.5) ? 1 : -1, houses = 0;
            for (int k = r.between(6, 12); k < o.at.size() - 2; k += r.between(7, 15)) {
                double[] p = o.at.get(k);
                if (Math.abs(p[6] - o.gate) < 11) continue;
                if (r.chance(0.72)) side = -side;
                double u = r.unit(), nx = -p[5] * side, nz = p[4] * side;
                int toward = facing(-nx, -nz), along = Math.abs(p[4]) > Math.abs(p[5]) ? 0 : 1;
                for (int tries = 0; tries < 3; tries++) {
                    double by = p[2] + 1.6 + r.range(0, 2.2);
                    boolean made;
                    if (u < 0.17 && houses < 2) {
                        double x = p[0] + nx * (by + 4.5), z = p[1] + nz * (by + 4.5);
                        made = put(Lot.Kind.REMAIN, Remains.Shape.TOMBHOUSE.ordinal(), 0, 0, null, x, z, toward, 0, new Age.Fate(Math.min(0.9, c.harm(x, z)), r.chance(0.35) ? 1 : r.range(0.45, 0.9), r.range(0.1, 0.5), 0, r.below(3), c.green(x, z)), r.chance(0.6) ? 0 : tint(r, x, z)) != null;
                        if (made) houses++;
                    } else if (u < 0.36) made = remain(Remains.Shape.MILESTONE, new int[2], p[0] + nx * (by + 1.5), p[1] + nz * (by + 1.5), toward, 0, 0) != null;
                    else if (u < 0.46) made = remain(Remains.Shape.FALLEN, Remains.measures(Remains.Shape.FALLEN, r), p[0] + nx * (by + 1.5), p[1] + nz * (by + 1.5), along + 2 * r.below(2), 0, 0) != null;
                    else if (u < 0.54) made = remain(Remains.Shape.PLINTH, new int[2], p[0] + nx * (by + 2), p[1] + nz * (by + 2), toward, 0, 0) != null;
                    else {
                        String name = LEFT[r.pick(6, 5, 2, 1.5, 1, 1)];
                        int turn = name.equals("tomb") || name.equals("bench") ? along : toward;
                        double x = p[0] + nx * (by + 1.5), z = p[1] + nz * (by + 1.5);
                        made = put(Lot.Kind.THING, 0, 0, 0, name, x, z, turn, 0, r.chance(0.45) ? Age.Fate.worn(c.green(x, z)) : new Age.Fate(0.6, r.range(0.4, 1), 0.3, 0, 0, c.green(x, z)), 0) != null;
                        // and another beside it, as they lie in families
                        if (made && r.chance(0.4)) put(Lot.Kind.THING, 0, 0, 0, LEFT[r.below(2)], x + p[4] * 5, z + p[5] * 5, turn, 0, new Age.Fate(0.6, r.range(0.4, 1), 0.3, 0, 0, c.green(x, z)), 0);
                    }
                    if (made) break;
                }
            }
        }
    }

    // ================================================================================================ the people

    /** Which of the land's stones somebody built with there: 1 to 8, or 0 for what was taken from the great buildings. */
    private int tint(Rand r, double x, double z) { return r.chance(0.2) ? 0 : c.tint(0x4F75 + r.below(1 << 16), x, z); }

    /** Where people lived: a pocket by every road, others between those, near the wall and a little way beyond it, and here and there something by itself. */
    private void people(Ring ring, List<Road> roads, Rand r) {
        // where sand runs out over the walls it would bury whatever lies nearer
        double near = c.veil.buries() ? 33 : 19;
        List<double[]> made = new ArrayList<>();
        for (Road o : roads)
            for (int s = -1, one = r.chance(0.5) ? 1 : -1; s <= 1; s += 2) {
                if (s != one && !r.chance(0.5)) continue;
                int k = Math.min(o.at.size() - 1, r.between((int) near + 4, Math.max((int) near + 6, o.gate - 14)) - 6);
                double[] p = o.at.get(k);
                double d = s * (p[2] + r.range(16, 23));
                pocket(p[0] - p[5] * d, p[1] + p[4] * d, r.between(5, 7), near, made, r);
            }
        // one beyond the great gate, and the graves of those who had no house for their dead
        for (Road o : roads) {
            if (o.at.size() < o.gate + 16) continue;
            double[] p = o.at.get(Math.min(o.at.size() - 1, o.gate + 14 + r.below(6)));
            int s = r.chance(0.5) ? 1 : -1;
            if (o.great) {
                double d = s * (p[2] + 23);
                pocket(p[0] - p[5] * d, p[1] + p[4] * d, r.between(4, 6), near, made, r);
                graves(p[0] + p[5] * d * 0.86, p[1] - p[4] * d * 0.86, r);
            } else if (r.chance(0.6)) {
                double d = s * (p[2] + r.range(15, 20));
                pocket(p[0] - p[5] * d, p[1] + p[4] * d, r.between(3, 5), near, made, r);
            }
        }
        for (int q = 0; q < 4; q++)
            for (int k = r.between(2, 3); k > 0; k--)
                for (int tries = 0; tries < 8; tries++) {
                    boolean beyond = r.chance(0.3);
                    double a = (q + r.range(0.14, 0.86)) * Math.PI / 2, d = c.edge(a) + (beyond ? r.range(70, 80) : r.range(near + 6, Math.max(near + 9, APART - 16)));
                    if (pocket(c.cx + Math.cos(a) * d, c.cz + Math.sin(a) * d, r.between(4, 7), near, made, r)) break;
                }
        fill(made, near, r);
        // and here and there something by itself, more of it near the walls than far from them
        for (int k = 0, had = 0; k < 170 && had < 28; k++) {
            double a = r.unit() * 2 * Math.PI, d = c.edge(a) + near + 3 + (89 - near) * Math.pow(r.unit(), 1.35), x = c.cx + Math.cos(a) * d, z = c.cz + Math.sin(a) * d;
            Remains.Shape s = Remains.some(r.chance(0.84) ? Remains.Sort.TRACE : Remains.Sort.WALL, r);
            if (remain(s, Remains.measures(s, r), x, z, r.below(4), 3, tint(r, x, z)) != null) had++;
        }
        paths(roads, made, near, r);
    }

    /** Where chance has left a long way round the city without anything, people lived too: the widest gap first. */
    private void fill(List<double[]> made, double near, Rand r) {
        boolean[] shut = new boolean[72];
        for (int k = 0; k < 9; k++) {
            int at = -1;
            double widest = 52;
            for (int i = 0; i < shut.length; i++) {
                if (shut[i]) continue;
                double a = (i + 0.5) * 2 * Math.PI / shut.length, d = c.edge(a) + near + 15, x = c.cx + Math.cos(a) * d, z = c.cz + Math.sin(a) * d, gap = 999;
                for (double[] o : made) gap = Math.min(gap, Math.hypot(o[0] - x, o[1] - z));
                if (gap <= widest) continue;
                widest = gap;
                at = i;
            }
            if (at < 0) return;
            boolean done = false;
            for (int tries = 0; tries < 5 && !done; tries++) {
                double a = (at + r.range(-1, 2)) * 2 * Math.PI / shut.length, d = c.edge(a) + r.range(near + 6, Math.max(near + 9, APART - 16));
                done = pocket(c.cx + Math.cos(a) * d, c.cz + Math.sin(a) * d, r.between(4, 6), near, made, r);
            }
            // where nothing can stand, not there again nor right beside it
            if (!done) for (int i = -2; i <= 2; i++) shut[Math.floorMod(at + i, shut.length)] = true;
        }
    }

    /** One of a few buildings that are left of a hamlet: a shell or a wall one sees from afar, and round it what one finds on coming nearer. */
    private boolean pocket(double x, double z, int many, double near, List<double[]> made, Rand r) {
        for (double[] o : made) if (Math.hypot(o[0] - x, o[1] - z) < 44) return false;
        double out = c.outside(x, z);
        if (out < near || Math.max(Math.abs(x - c.cx), Math.abs(z - c.cz)) > REACH - 14) return false;
        int tint = tint(r, x, z);
        Lot first = null;
        for (int tries = 0; tries < 16 && first == null; tries++) {
            Remains.Shape s = Remains.some(r.chance(tries < 9 ? 0.55 : 0.25) ? Remains.Sort.SHELL : Remains.Sort.WALL, r);
            double a = r.unit() * 2 * Math.PI, d = tries * 0.9;
            first = remain(s, Remains.measures(s, r), x + Math.cos(a) * d, z + Math.sin(a) * d, r.chance(0.6) ? facing(c.cx - x, c.cz - z) : r.below(4), 2, tint);
        }
        if (first == null) return false;
        double mx = first.x0 + first.w / 2.0, mz = first.z0 + first.d / 2.0;
        made.add(new double[]{mx, mz});
        int walls = 0;
        boolean well = false, shrine = false;
        for (int k = 1, tries = 0; k < many && tries < 90; tries++) {
            Remains.Shape s = Remains.some(walls < 2 && r.chance(0.34) ? Remains.Sort.WALL : Remains.Sort.TRACE, r);
            if (s == Remains.Shape.WELL && well || s == Remains.Shape.SHRINE && shrine) continue;
            double a = r.unit() * 2 * Math.PI, d = r.range(10, 17 + tries * 0.13), px = mx + Math.cos(a) * d, pz = mz + Math.sin(a) * d * 0.95;
            if (c.outside(px, pz) < near) continue;
            if (remain(s, Remains.measures(s, r), px, pz, r.chance(0.5) ? facing(mx - px, mz - pz) : r.below(4), 2, r.chance(0.8) ? tint : tint(r, px, pz)) == null) continue;
            k++;
            if (s.sort == Remains.Sort.WALL) walls++;
            well |= s == Remains.Shape.WELL;
            shrine |= s == Remains.Shape.SHRINE;
        }
        return true;
    }

    /** Graves in rows that were straight once. */
    private void graves(double x, double z, Rand r) {
        int turn = facing(c.cx - x, c.cz - z), made = 0;
        boolean alongX = (turn & 1) == 0;
        if (put(Lot.Kind.REMAIN, Remains.Shape.TOMBHOUSE.ordinal(), 0, 0, null, x, z, turn, 1, new Age.Fate(0.6, r.range(0.5, 0.95), 0.3, 0, 1, c.green(x, z)), 0) != null) made++;
        for (int i = -3; i <= 3; i++)
            for (int k = -2; k <= 2; k++) {
                if (r.chance(0.3)) continue;
                double u = i * 5 + r.range(-1, 1), v = k * 6 + r.range(-1, 1), px = x + (alongX ? u : v), pz = z + (alongX ? v : u);
                double p = r.unit();
                if (p < 0.2) remain(Remains.Shape.MILESTONE, new int[2], px, pz, turn, 0, 0);
                else put(Lot.Kind.THING, 0, 0, 0, p < 0.66 ? "stele" : p < 0.9 ? "tomb" : "urn", px, pz, p < 0.66 ? turn : turn + 1 & 3, 0, r.chance(0.3) ? Age.Fate.worn(c.green(px, pz)) : new Age.Fate(0.6, r.range(0.3, 1), 0.3, 0, 0, c.green(px, pz)), 0);
            }
    }

    /** Paths trodden from the pockets to the nearest road, or to one another where that is nearer. Most of each is lost. */
    private void paths(List<Road> roads, List<double[]> made, double near, Rand r) {
        for (int i = 0; i < made.size(); i++) {
            double[] a = made.get(i), to = null;
            double best = 105;
            for (Road o : roads)
                for (double[] p : o.at) {
                    double d = Math.hypot(p[0] - a[0], p[1] - a[1]);
                    if (d < best && c.outside(p[0], p[1]) > near - 8) {
                        best = d;
                        to = p;
                    }
                }
            for (int k = 0; k < i; k++) {
                double d = Math.hypot(made.get(k)[0] - a[0], made.get(k)[1] - a[1]) * 1.15;
                if (d < best) {
                    best = d;
                    to = made.get(k);
                }
            }
            if (to == null) continue;
            // round the city and not across it, swaying a little
            double a1 = Math.atan2(a[1] - c.cz, a[0] - c.cx), a2 = Math.atan2(to[1] - c.cz, to[0] - c.cx), d1 = c.outside(a[0], a[1]), d2 = c.outside(to[0], to[1]), turn = Math.IEEEremainder(a2 - a1, 2 * Math.PI);
            Noise sway = new Noise(r.next());
            int len = (int) Math.ceil(best * 1.3);
            for (int k = 0; k <= len; k++) {
                double t = k / (double) len, e = Math.min(1, Math.min(t, 1 - t) * 5), b = a1 + turn * t, d = c.edge(b) + d1 + (d2 - d1) * t + 5 * e * sway.at(k / 17.0, 0.5), px = c.cx + Math.cos(b) * d, pz = c.cz + Math.sin(b) * d;
                if (sway.at(k / 11.0, 9.5) < -0.12) continue;
                boolean wide = sway.at(k / 7.0, 19.5) > 0;
                for (int q = 0; q < (wide ? 3 : 1); q++) {
                    int x = (int) Math.floor(px) + (q == 1 ? 1 : 0), z = (int) Math.floor(pz) + (q == 2 ? 1 : 0);
                    if (on(x, z) && what[g(x, z)] == NONE && c.outside(x, z) > 11 && good(x + 0.5, z + 0.5)) set(g(x, z), PATH, 0);
                }
            }
        }
    }

    /** How many ruins stand out there, for whoever wants to know. */
    int lots() { return lots; }

    /** All of it in words, for somebody who looks for it in a finished world: a line for each ruin, then one for each column that holds something. */
    String list() {
        StringBuilder l = new StringBuilder();
        for (Lot o : c.lots) if (o.outer) l.append("ruin ").append(o.kind == Lot.Kind.REMAIN ? Remains.shape(o.a).name() : o.thing != null ? o.thing : o.kind.name()).append(' ').append(o.x0).append(' ').append(o.y)
                .append(' ').append(o.z0).append(' ').append(o.w).append(' ').append(o.d).append(' ').append(o.turn).append('\n');
        for (int x = x0; x < x0 + n; x++) for (int z = z0; z < z0 + n; z++) if (what[g(x, z)] != NONE) l.append("column ").append(x).append(' ').append(z).append(' ').append(what[g(x, z)]).append(' ').append(up[g(x, z)]).append('\n');
        return l.toString();
    }
}
