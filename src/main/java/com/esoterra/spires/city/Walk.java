package com.esoterra.spires.city;

import java.util.function.IntPredicate;

import static com.esoterra.spires.city.Part.*;

/** Where in a drawing one can get to on foot: up a block at a time, down no more than three, and across water. */
final class Walk {
    private final Vox v;
    private final int h;
    private final boolean[] been;
    /** Places one does not go to, if there are any. */
    private java.util.BitSet shut;
    private int[] queue = new int[1 << 14];
    /** How many places were found. */
    int found;

    Walk(Vox v) {
        this.v = v;
        this.h = v.hi - v.lo + 1;
        this.been = new boolean[v.w * v.d * h];
    }

    private int cell(int x, int y, int z) { return (x * v.d + z) * h + y - v.lo; }

    /** Keeps out of a ball round a place. */
    void shun(int x, int y, int z, double far) {
        if (shut == null) shut = new java.util.BitSet(been.length);
        int b = (int) Math.ceil(far);
        for (int i = -b; i <= b; i++) for (int j = -b; j <= b; j++) for (int k = -b; k <= b; k++)
            if (i * i + j * j + k * k <= far * far && on(x + i, y + j, z + k)) shut.set(cell(x + i, y + j, z + k));
    }

    private boolean on(int x, int y, int z) { return x >= 0 && z >= 0 && x < v.w && z < v.d && y > v.lo && y < v.hi; }

    /** Whether one's feet or head can be there. */
    private boolean open(int x, int y, int z) {
        int c = v.get(x, y, z), p = part(c);
        if (p == VOID || p == WATER) return true;
        return p == FIX && !Fix.fills(c) || p != FIX && p != NATIVE && c != 0 && !stone(c) && kind(c) != OCT;
    }

    /** Whether one can stand on it. */
    private boolean firm(int x, int y, int z) {
        int c = v.get(x, y, z), p = part(c);
        return c != 0 && p != VOID && (p == WATER || !open(x, y, z) && !(stone(c) && kind(c) == POST));
    }

    boolean stands(int x, int y, int z) { return on(x, y, z) && open(x, y, z) && open(x, y + 1, z) && firm(x, y - 1, z) && (shut == null || !shut.get(cell(x, y, z))); }

    /** Goes on from a place (that of one's feet), or from the one nearest to it straight up or down. */
    boolean from(int x, int y, int z) {
        for (int k : new int[]{0, 1, -1, 2, -2}) if (stands(x, y + k, z)) {
            spread(cell(x, y + k, z));
            return true;
        }
        return false;
    }

    private void spread(int start) {
        if (been[start]) return;
        int head = 0, tail = 0;
        been[start] = true;
        queue[tail++] = start;
        while (head < tail) {
            int c = queue[head++], y = c % h + v.lo, z = c / h % v.d, x = c / h / v.d;
            found++;
            for (int f = 0; f < 4; f++) {
                int i = x + DX[f], k = z + DZ[f];
                for (int up = 1; up >= -3; up--) {
                    if (up == 1 && !open(x, y + 2, z)) continue;
                    if (up < 0 && !open(i, y + up + 2, k)) break;
                    if (!stands(i, y + up, k)) continue;
                    int n = cell(i, y + up, k);
                    if (been[n]) break;
                    been[n] = true;
                    if (tail == queue.length) queue = java.util.Arrays.copyOf(queue, 2 * tail);
                    queue[tail++] = n;
                    break;
                }
            }
        }
    }

    /** Whether one can stand somewhere at a column between two rows. */
    boolean reached(int x, int z, int from, int to) {
        if (x < 0 || z < 0 || x >= v.w || z >= v.d) return false;
        for (int y = Math.max(from, v.lo); y <= Math.min(to, v.hi); y++) if (been[cell(x, y, z)]) return true;
        return false;
    }

    /** Whether one gets to something, that is, to a place beside it. */
    boolean beside(int x, int y, int z) {
        for (int f = 0; f < 4; f++) if (reached(x + DX[f], z + DZ[f], y - 1, y + 1)) return true;
        return false;
    }

    /** The share of some columns one gets to. */
    double share(IntPredicate which, java.util.function.IntUnaryOperator row) {
        int all = 0, on = 0;
        for (int g = 0; g < v.w * v.d; g++) if (which.test(g)) {
            all++;
            int y = row.applyAsInt(g);
            if (reached(g / v.d, g % v.d, y, y + 3)) on++;
        }
        return all == 0 ? 1 : on / (double) all;
    }
}
