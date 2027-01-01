package com.esoterra.spires.city;

import static com.esoterra.spires.city.Part.*;

/** Trees that came up inside the houses and on the heads of their walls, and the roots with which those feel their way down over the stones. */
final class Grove {
    private Grove() {}

    /** A tree over a foothold: a bent trunk, a few limbs, a crown on each. Only air makes room for it. */
    static void tree(Vox v, Rand r, int x, int y, int z, int tall, double crown) {
        double px = x + 0.5, pz = z + 0.5, lean = r.unit() * Math.PI * 2, by = r.range(0.05, 0.28);
        int fork = Math.max(2, (int) (tall * r.range(0.5, 0.7)));
        int lx = x, lz = z;
        for (int k = 0; k < tall; k++) {
            int cx = (int) Math.floor(px), cz = (int) Math.floor(pz);
            // a step aside keeps its corner, so that the trunk hangs together
            if (cx != lx && cz != lz) v.lay(cx, y + k, lz, of(LOG));
            v.lay(cx, y + k, cz, of(LOG));
            lx = cx;
            lz = cz;
            px += Math.cos(lean) * by;
            pz += Math.sin(lean) * by;
            if (k >= fork && r.chance(0.6)) limb(v, r, cx, y + k, cz, r.unit() * Math.PI * 2, r.between(2, 3 + (int) (crown / 2)), crown * r.range(0.55, 0.8));
        }
        blob(v, r, (int) Math.floor(px), y + tall, (int) Math.floor(pz), crown);
    }

    private static void limb(Vox v, Rand r, int x, int y, int z, double a, int len, double crown) {
        double px = x + 0.5, py = y, pz = z + 0.5;
        int lx = x, ly = y, lz = z;
        for (int k = 0; k < len; k++) {
            px += Math.cos(a);
            pz += Math.sin(a);
            py += r.range(0.2, 0.7);
            int cx = (int) Math.floor(px), cy = (int) Math.floor(py), cz = (int) Math.floor(pz);
            if (cx != lx) v.lay(cx, ly, lz, of(LOG));
            if (cz != lz) v.lay(cx, ly, cz, of(LOG));
            v.lay(cx, cy, cz, of(LOG));
            lx = cx;
            ly = cy;
            lz = cz;
        }
        blob(v, r, lx, ly, lz, crown);
    }

    /** A mass of leaves, broader than it is high and ragged at its rim. */
    static void blob(Vox v, Rand r, int x, int y, int z, double q) {
        int b = (int) Math.ceil(q);
        for (int i = -b; i <= b; i++) for (int k = -b; k <= b; k++) for (int j = -b; j <= b; j++) {
            double d = Math.sqrt(i * i + k * k + (j < 0 ? 2.6 : 1.9) * j * j);
            if (d < q - 0.9 * r.unit()) v.lay(x + i, y + j, z + k, of(LEAF));
        }
    }

    /** Roots from a foothold on a wall's head, out over its edge and down both its faces to the ground. */
    static void roots(Vox v, Rand r, int x, int y, int z, int many) {
        for (int n = 0; n < many; n++) {
            int q = r.below(4), cx = x, cy = y, cz = z;
            for (int k = 0, left = r.between(12, 40); k < left; k++) {
                if (cy < 1) break;
                // down where there is air under it and stone beside it, else on along the stones
                if (v.get(cx, cy - 1, cz) == 0 && cy > 1 && beside(v, cx, cy - 1, cz)) {
                    cy--;
                    if (r.chance(0.22)) {
                        int s = r.chance(0.5) ? q + 1 & 3 : q + 3 & 3;
                        if (v.get(cx + DX[s], cy, cz + DZ[s]) == 0 && beside(v, cx + DX[s], cy, cz + DZ[s])) {
                            v.lay(cx, cy, cz, of(ROOT));
                            cx += DX[s];
                            cz += DZ[s];
                        }
                    }
                } else {
                    int s = r.chance(0.75) ? q : r.below(4), ax = cx + DX[s], az = cz + DZ[s];
                    if (v.get(ax, cy, az) != 0 || !whole(v.get(ax, cy - 1, az)) && !beside(v, ax, cy, az) && !whole(v.get(cx, cy - 1, cz))) {
                        q = r.below(4);
                        continue;
                    }
                    cx = ax;
                    cz = az;
                }
                v.lay(cx, cy, cz, of(ROOT));
                if (cy == 1) {
                    if (r.chance(0.6)) break;
                }
            }
        }
    }

    private static boolean beside(Vox v, int x, int y, int z) {
        for (int q = 0; q < 4; q++) if (whole(v.get(x + DX[q], y, z + DZ[q])) && part(v.get(x + DX[q], y, z + DZ[q])) != ROOT) return true;
        return false;
    }
}
