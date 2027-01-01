package com.esoterra.spires.city;

import java.util.Arrays;

/**
 * A building as it is drawn: blocks ({@link Part}) in a box {@code w} by {@code d}, x east and z south, its rows counted from {@code lo}.
 * Row 0 lies flush with the ground, row 1 is the first block over it.
 */
public final class Vox {
    public final int w, d, lo, hi, h;
    final int[] a;

    public Vox(int w, int d, int lo, int hi) {
        this.w = w;
        this.d = d;
        this.lo = lo;
        this.hi = hi;
        this.h = hi - lo + 1;
        this.a = new int[w * d * h];
    }

    public boolean in(int x, int y, int z) { return x >= 0 && z >= 0 && x < w && z < d && y >= lo && y <= hi; }

    int i(int x, int y, int z) { return (x * d + z) * h + (y - lo); }

    public int get(int x, int y, int z) { return in(x, y, z) ? a[i(x, y, z)] : 0; }

    public void set(int x, int y, int z, int code) { if (in(x, y, z)) a[i(x, y, z)] = code; }

    /** Sets a whole block of a part. */
    public void put(int x, int y, int z, int part) { set(x, y, z, Part.of(part)); }

    /** Sets a block where nothing stands yet. */
    public void lay(int x, int y, int z, int code) { if (in(x, y, z) && a[i(x, y, z)] == 0) a[i(x, y, z)] = code; }

    public void clear(int x, int y, int z) { set(x, y, z, 0); }

    public void box(int x0, int y0, int z0, int x1, int y1, int z1, int part) {
        for (int x = Math.max(0, x0); x <= Math.min(w - 1, x1); x++)
            for (int z = Math.max(0, z0); z <= Math.min(d - 1, z1); z++)
                for (int y = Math.max(lo, y0); y <= Math.min(hi, y1); y++) a[i(x, y, z)] = part == 0 ? 0 : Part.of(part);
    }

    /** The four upright sides of a box, {@code t} thick. */
    public void walls(int x0, int y0, int z0, int x1, int y1, int z1, int t, int part) {
        box(x0, y0, z0, x1, y1, z0 + t - 1, part);
        box(x0, y0, z1 - t + 1, x1, y1, z1, part);
        box(x0, y0, z0, x0 + t - 1, y1, z1, part);
        box(x1 - t + 1, y0, z0, x1, y1, z1, part);
    }

    // ------------------------------------------------------------------------------------------------ solids

    /** Which eighths of a block lie inside a solid. */
    private static int eighths(Solid s, int x, int y, int z) {
        double c = s.at(x + 0.5, y + 0.5, z + 0.5);
        if (c > 0.95) return 0;
        if (c < -0.95) return 255;
        int m = 0;
        for (int i = 0; i < 8; i++) if (s.at(x + 0.25 + 0.5 * (i & 1), y + 0.25 + 0.5 * (i >> 2), z + 0.25 + 0.5 * (i >> 1 & 1)) < 0) m |= 1 << i;
        return m;
    }

    /** Fills a solid's blocks with a part, over what stands there. */
    public void fill(Solid s, int part, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = Math.max(0, x0); x <= Math.min(w - 1, x1); x++)
            for (int z = Math.max(0, z0); z <= Math.min(d - 1, z1); z++)
                for (int y = Math.max(lo, y0); y <= Math.min(hi, y1); y++) {
                    int m = eighths(s, x, y, z);
                    if (m == 0) continue;
                    int k = i(x, y, z), was = a[k];
                    if (m == 255 || !Part.stone(was) || Part.kind(was) != Part.OCT) {
                        if (m == 255 || !Part.stone(was)) a[k] = Part.of(part, m);
                    } else {
                        int om = Part.arg(was);
                        a[k] = Part.of(Integer.bitCount(m) >= Integer.bitCount(om & ~m) ? part : Part.part(was), m | om);
                    }
                }
    }

    public void fill(Solid s, int part) { fill(s, part, 0, lo, 0, w - 1, hi, d - 1); }

    /** Takes a solid out of what stands. */
    public void cut(Solid s, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = Math.max(0, x0); x <= Math.min(w - 1, x1); x++)
            for (int z = Math.max(0, z0); z <= Math.min(d - 1, z1); z++)
                for (int y = Math.max(lo, y0); y <= Math.min(hi, y1); y++) {
                    int k = i(x, y, z);
                    if (a[k] == 0) continue;
                    int m = eighths(s, x, y, z);
                    if (m == 0) continue;
                    if (m == 255 || Part.kind(a[k]) != Part.OCT) {
                        if (Integer.bitCount(m) >= 4) a[k] = 0;
                        continue;
                    }
                    int left = Part.arg(a[k]) & ~m;
                    a[k] = left == 0 ? 0 : a[k] & ~255 | left;
                }
    }

    public void cut(Solid s) { cut(s, 0, lo, 0, w - 1, hi, d - 1); }

    /** Turns the stone of one part into another inside a solid: the ring of an arch, a band of another colour. */
    public void dress(Solid s, int from, int to, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = Math.max(0, x0); x <= Math.min(w - 1, x1); x++)
            for (int z = Math.max(0, z0); z <= Math.min(d - 1, z1); z++)
                for (int y = Math.max(lo, y0); y <= Math.min(hi, y1); y++) {
                    int k = i(x, y, z);
                    if (Part.part(a[k]) == from && s.at(x + 0.5, y + 0.5, z + 0.5) < 0) a[k] = Part.as(a[k], to);
                }
    }

    /** Cuts an opening and gives its edge a ring of dressed stone. */
    public void opening(Solid s, double ring, int from, int x0, int y0, int z0, int x1, int y1, int z1) {
        if (ring > 0) dress(s.grow(ring), from, Part.TRIM, x0, y0, z0, x1, y1, z1);
        cut(s, x0, y0, z0, x1, y1, z1);
    }

    /** Gives every stone the nearest shape there is a block for. Done once the drawing is finished, before it ages. */
    public Vox settle() {
        for (int k = 0; k < a.length; k++) {
            int c = a[k];
            if (c == 0 || Part.kind(c) != Part.OCT || Part.arg(c) == 255 || !Part.stone(c)) continue;
            int m = Part.NEAREST[Part.arg(c)];
            a[k] = m == 0 ? 0 : c & ~255 | m;
        }
        return this;
    }

    // ------------------------------------------------------------------------------------------------ putting drawings together

    /** This drawing turned {@code t} quarter turns clockwise. */
    public Vox turn(int t) {
        t &= 3;
        if (t == 0) return this;
        Vox o = new Vox(d, w, lo, hi);
        for (int x = 0; x < w; x++)
            for (int z = 0; z < d; z++) {
                int from = i(x, lo, z), to = o.i(d - 1 - z, lo, x);
                for (int y = 0; y < h; y++) {
                    int c = a[from + y];
                    if (c != 0) o.a[to + y] = Part.turn(c);
                }
            }
        return o.turn(t - 1);
    }

    /** This drawing mirrored east to west. */
    public Vox mirror() {
        Vox o = new Vox(w, d, lo, hi);
        for (int x = 0; x < w; x++)
            for (int z = 0; z < d; z++)
                for (int y = lo; y <= hi; y++) {
                    int c = get(x, y, z);
                    if (c != 0) o.set(w - 1 - x, y, z, Part.mirror(c));
                }
        return o;
    }

    /** Draws another drawing into this one, its corner at (x, y, z): what it holds goes over what stands here. */
    public void stamp(Vox o, int x, int y, int z) {
        for (int i = 0; i < o.w; i++)
            for (int k = 0; k < o.d; k++)
                for (int j = o.lo; j <= o.hi; j++) {
                    int c = o.get(i, j, k);
                    if (c != 0) set(x + i, y + j, z + k, Part.part(c) == Part.VOID ? 0 : c);
                }
    }

    /** The highest row with stone in it at a column, or lo - 1. */
    public int top(int x, int z) {
        if (x < 0 || z < 0 || x >= w || z >= d) return lo - 1;
        int b = i(x, lo, z);
        for (int y = h - 1; y >= 0; y--) if (Part.stone(a[b + y])) return lo + y;
        return lo - 1;
    }

    public int count() {
        int n = 0;
        for (int c : a) if (c != 0) n++;
        return n;
    }

    public Vox copy() {
        Vox o = new Vox(w, d, lo, hi);
        System.arraycopy(a, 0, o.a, 0, a.length);
        return o;
    }

    /** Leaves out the empty rows at the top. */
    public Vox trim() {
        int top = lo;
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) for (int y = hi; y > top; y--) if (get(x, y, z) != 0) { top = y; break; }
        if (top == hi) return this;
        Vox o = new Vox(w, d, lo, top);
        for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) System.arraycopy(a, i(x, lo, z), o.a, o.i(x, lo, z), o.h);
        return o;
    }

    @Override
    public int hashCode() { return Arrays.hashCode(a); }
}
