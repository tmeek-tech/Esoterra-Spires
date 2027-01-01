package com.esoterra.spires.city;

import java.util.function.IntUnaryOperator;

import static com.esoterra.spires.city.Part.*;

/** How the light of all that glows in a drawing spreads through it, as the game will have it: a step less with every block. */
final class Light {
    private final Vox v;
    private final int h;
    private final byte[] lum;
    private final int[] queue = new int[1 << 16];
    private final IntUnaryOperator glow;

    /** @param glow what light a thing gives, 0 to 15 */
    Light(Vox v, IntUnaryOperator glow) {
        this.v = v;
        this.glow = glow;
        this.h = v.hi - v.lo + 1;
        this.lum = new byte[v.w * v.d * h];
        from(0, v.lo, 0, v.w - 1, v.hi, v.d - 1);
    }

    private int cell(int x, int y, int z) { return (x * v.d + z) * h + y - v.lo; }

    int at(int x, int y, int z) { return v.in(x, y, z) ? lum[cell(x, y, z)] : 0; }

    /** Lets all that glows in a box shine, if it does not yet. */
    void from(int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = Math.max(0, x0); x <= Math.min(v.w - 1, x1); x++) for (int z = Math.max(0, z0); z <= Math.min(v.d - 1, z1); z++) for (int y = Math.max(v.lo, y0); y <= Math.min(v.hi, y1); y++) {
            int g = glow.applyAsInt(v.get(x, y, z));
            if (g > 0) shine(x, y, z, g);
        }
    }

    /** Whether light goes through a place. */
    private static boolean lets(int c) {
        int p = part(c);
        if (c == 0 || p == NATIVE || p == GRAVEL || p == SCULK) return false;
        if (p == FIX) return !Fix.fills(c);
        return !stone(c) || kind(c) != OCT || arg(c) != FULL;
    }

    /** Spreads the light of a source, and lets it end where there is as much already. */
    private void shine(int x, int y, int z, int light) {
        int head = 0, tail = 0, at = cell(x, y, z), W = v.w, D = v.d;
        if (lum[at] >= light) return;
        lum[at] = (byte) light;
        queue[tail++] = at;
        while (head < tail) {
            int c = queue[head++], l = lum[c] - 1;
            if (l < 1) continue;
            int cy = c % h, cz = c / h % D, cx = c / h / D;
            for (int f = 0; f < 6; f++) {
                int nx = cx + (f < 4 ? DX[f] : 0), nz = cz + (f < 4 ? DZ[f] : 0), ny = cy + (f == 4 ? 1 : f == 5 ? -1 : 0);
                if (nx < 0 || nz < 0 || ny < 0 || nx >= W || nz >= D || ny >= h) continue;
                int n = (nx * D + nz) * h + ny;
                if (lum[n] >= l || !lets(v.get(nx, ny + v.lo, nz)) || tail >= queue.length) continue;
                lum[n] = (byte) l;
                queue[tail++] = n;
            }
        }
    }
}
