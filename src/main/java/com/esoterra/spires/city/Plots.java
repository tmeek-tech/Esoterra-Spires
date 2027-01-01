package com.esoterra.spires.city;

import java.util.ArrayList;
import java.util.List;

/**
 * How the ground between the streets filled up. Nobody measured it out: houses began wherever there was room and grew until they met a street or
 * their neighbours' walls, so they stand wall to wall, no two alike, with a court here and there that nobody had closed yet.
 */
final class Plots {
    /** One house's ground, its walls counted in. */
    static final class Plot {
        int x0, z0, x1, z1;
        /** The longest it would grow along x and along z. */
        int mostX, mostZ;
        final boolean grand;
        /** The way a great house looks; -1 for the others, which are not asked yet. */
        final int face;

        Plot(int x0, int z0, int x1, int z1, int mostX, int mostZ, boolean grand, int face) {
            this.x0 = x0;
            this.z0 = z0;
            this.x1 = x1;
            this.z1 = z1;
            this.mostX = mostX;
            this.mostZ = mostZ;
            this.grand = grand;
            this.face = face;
        }

        int w() { return x1 - x0 + 1; }

        int d() { return z1 - z0 + 1; }

        int least() { return Math.min(w(), d()); }
    }

    /** Ground nobody can build on; ground that is free. A house's ground holds its number and one. */
    static final short SHUT = -1, FREE = 0;

    private final City c;
    private final Rand r;
    /** What each column belongs to. */
    final short[] own;
    final List<Plot> plots = new ArrayList<>();

    Plots(City c, Rand r, short[] own) {
        this.c = c;
        this.r = r;
        this.own = own;
    }

    private boolean free(int x, int z) { return c.on(x, z) && own[c.g(x, z)] == FREE; }

    private boolean free(int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (!free(x, z)) return false;
        return true;
    }

    private void take(Plot p) {
        plots.add(p);
        mark(p, (short) plots.size());
    }

    private void mark(Plot p, short v) { for (int x = p.x0; x <= p.x1; x++) for (int z = p.z0; z <= p.z1; z++) own[c.g(x, z)] = v; }

    // ================================================================================================ great houses

    /** Sets great houses down along the better streets, each with its front on one. */
    void grand(int want) {
        int made = 0;
        for (int tries = 0; tries < want * 260 && made < want; tries++) {
            double a = r.unit() * 2 * Math.PI, q = Math.pow(r.unit(), 0.7) * 0.86;
            double e = c.edge(a);
            int x = (int) (c.cx + Math.cos(a) * e * q), z = (int) (c.cz + Math.sin(a) * e * q), face = r.below(4);
            if (!free(x, z)) continue;
            // to the street it looks onto
            int step = 0;
            while (step < 16 && free(x, z)) {
                x += Part.DX[face];
                z += Part.DZ[face];
                step++;
            }
            byte u = c.use(x, z);
            if (u != City.AVENUE && u != City.STREET && u != City.SQUARE) continue;
            x -= Part.DX[face];
            z -= Part.DZ[face];
            int w = r.between(17, 28), d = r.between(15, 25);
            boolean alongX = (face & 1) == 1;
            int x0 = alongX ? x - w / 2 : face == 0 ? x - d + 1 : x, z0 = alongX ? face == 1 ? z - d + 1 : z : z - w / 2;
            int x1 = x0 + (alongX ? w : d) - 1, z1 = z0 + (alongX ? d : w) - 1;
            if (!free(x0, z0, x1, z1)) continue;
            int on = 0;
            for (int k = 0; k < w; k++) {
                int fx = alongX ? x0 + k : face == 0 ? x1 + 1 : x0 - 1, fz = alongX ? face == 1 ? z1 + 1 : z0 - 1 : z0 + k;
                if (City.trodden(c.use(fx, fz))) on++;
            }
            if (on * 3 < w * 2) continue;
            boolean apart = true;
            for (Plot p : plots) apart &= Math.hypot(p.x0 + p.x1 - x0 - x1, p.z0 + p.z1 - z0 - z1) / 2 > 34;
            if (!apart) continue;
            take(new Plot(x0, z0, x1, z1, 0, 0, true, face));
            made++;
        }
    }

    // ================================================================================================ the houses

    /** Lets houses spring up wherever ground is free and grow until nothing is left between them. */
    void fill() {
        sow(1, 0);
        grow(60, false);
        grow(4, true);
        // what they left between them: small houses, in all but a few of the holes
        sow(0.62, 5);
        grow(40, false);
        grow(4, true);
        for (int k = 0; k < plots.size(); k++) {
            Plot p = plots.get(k);
            if (p.grand || p.least() >= 4 && Math.max(p.w(), p.d()) >= 5) continue;
            mark(p, FREE);
            plots.set(k, null);
        }
    }

    private void sow(double share, int small) {
        int n = c.size(), total = 0;
        int[] spot = new int[n * n];
        for (int k = 0; k < spot.length; k++) if (own[k] == FREE) spot[total++] = k;
        boolean[] near = new boolean[n * n];
        for (int k = total - 1; k >= 0; k--) {
            int o = r.below(k + 1), s = spot[o];
            spot[o] = spot[k];
            if (near[s]) continue;
            int i = s / n, j = s % n, x = c.x0() + i, z = c.z0() + j;
            double from = c.share(x, z);
            int apart = small > 0 ? small : (from < 0.45 ? r.between(9, 13) : from < 0.8 ? r.between(8, 12) : r.between(8, 11));
            for (int a = Math.max(0, i - apart); a <= Math.min(n - 1, i + apart); a++) for (int b = Math.max(0, j - apart); b <= Math.min(n - 1, j + apart); b++) near[a * n + b] = true;
            if (share < 1 && !r.chance(share)) continue;
            int long1 = small > 0 ? r.between(5, 9) : apart + r.between(-1, 5), long2 = small > 0 ? r.between(5, 9) : apart + r.between(-1, 5);
            take(new Plot(x, z, x, z, long1, long2, false, -1));
        }
    }

    /** {@code close}: only into gaps too narrow for anything else. */
    private void grow(int rounds, boolean close) {
        int[] order = new int[plots.size()];
        for (int k = 0; k < order.length; k++) order[k] = k;
        for (int round = 0; round < rounds; round++) {
            boolean grew = false;
            for (int k = order.length - 1; k > 0; k--) {
                int o = r.below(k + 1), t = order[k];
                order[k] = order[o];
                order[o] = t;
            }
            for (int id : order) {
                Plot p = plots.get(id);
                if (p == null || p.grand) continue;
                int first = r.below(4);
                for (int q = 0; q < 4; q++) grew |= widen(p, (short) (id + 1), first + q & 3, close);
            }
            if (!grew) break;
        }
    }

    private boolean widen(Plot p, short v, int way, boolean close) {
        boolean x = (way & 1) == 0;
        int len = x ? p.w() : p.d(), across = x ? p.d() : p.w(), most = (x ? p.mostX : p.mostZ) + (close ? 3 : 0);
        if (len >= most || !close && len + 1 > 2.1 * across + 3) return false;
        int x0 = way == 0 ? p.x1 + 1 : way == 2 ? p.x0 - 1 : p.x0, x1 = way == 0 ? x0 : way == 2 ? x0 : p.x1;
        int z0 = way == 1 ? p.z1 + 1 : way == 3 ? p.z0 - 1 : p.z0, z1 = way == 1 ? z0 : way == 3 ? z0 : p.z1;
        if (!free(x0, z0, x1, z1)) return false;
        if (close) {
            // a gap of one or two blocks with another house's wall on its far side
            int shut = 0, all = 0;
            for (int a = x0; a <= x1; a++) for (int b = z0; b <= z1; b++) {
                all++;
                for (int k = 1; k <= 2; k++) if (built(a + Part.DX[way] * k, b + Part.DZ[way] * k)) {
                    shut++;
                    break;
                }
            }
            if (shut * 3 < all * 2) return false;
        }
        p.x0 = Math.min(p.x0, x0);
        p.x1 = Math.max(p.x1, x1);
        p.z0 = Math.min(p.z0, z0);
        p.z1 = Math.max(p.z1, z1);
        for (int a = x0; a <= x1; a++) for (int b = z0; b <= z1; b++) own[c.g(a, b)] = v;
        return true;
    }

    private boolean built(int x, int z) { return c.on(x, z) && own[c.g(x, z)] > 0; }

    // ================================================================================================ what nobody took

    /** Sorts what is left: ground wide enough to walk on stays open, the rest is a gap between walls. */
    void rest() {
        int n = c.size();
        boolean[] open = new boolean[n * n];
        for (int i = 1; i < n - 1; i++) for (int k = 1; k < n - 1; k++) {
            boolean all = true;
            for (int a = -1; a <= 1 && all; a++) for (int b = -1; b <= 1 && all; b++) all = clear((i + a) * n + k + b);
            if (all) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) open[(i + a) * n + k + b] = true;
        }
        for (int s = 0; s < own.length; s++) if (own[s] == FREE && !open[s]) c.gap(s);
    }

    private boolean clear(int s) { return own[s] == FREE || City.trodden(c.useAt(s)); }
}
