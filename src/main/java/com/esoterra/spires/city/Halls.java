package com.esoterra.spires.city;

import static com.esoterra.spires.city.Part.*;

/** Buildings that many people used at once: the long hall, temples, baths, the theatre. */
final class Halls {
    private Halls() {}

    // ================================================================================================ the long hall

    /**
     * The long hall: a high nave between lower aisles, its vault carried on ribs, arches that lean on it from outside, a round window in its west
     * end between two towers and a rounded choir at its east. It lies east to west.
     *
     * @param bays how many bays the nave has, 5 to 8, each seven blocks long
     */
    static Vox nave(Rand r, int bays) {
        int pad = 5, bay = 7, len = bays * bay + 1, front = 11, choir = 13;
        int w = pad + front + len + choir + pad, half = 13, d = 2 * (half + pad) + 1;
        double c = d / 2.0;
        int mid = d / 2, nave = 6, aisle = half;
        int low = 13, high = 31, x0 = pad + front, x1 = x0 + len - 1;
        Vox v = new Vox(w, d, -1, 62);
        v.box(pad, -1, mid - aisle, x1, 0, mid + aisle, FLOOR);
        // the aisle walls, and the high walls of the nave
        for (int s = -1; s <= 1; s += 2) {
            int az = mid + s * aisle, nz = mid + s * nave;
            v.box(x0, 0, Math.min(az, az - s), x1, low, Math.max(az, az - s), WALL);
            v.box(x0, 0, Math.min(nz, nz + s), x1, high, Math.max(nz, nz + s), WALL);
            for (int k = 0; k < bays; k++) {
                double bx = x0 + k * bay + 4;
                // the arcade below, a blind gallery over it, tall windows above
                v.opening(Solid.arch(bx, nz + 0.5 + s * 0.5, 1, 7, 2.5, 0.4, 2, false), 1, WALL, x0, 1, Math.min(nz, nz + s), x1, 14, Math.max(nz, nz + s));
                Side in = new Side(v, s > 0 ? 3 : 1, 0, nz, w);
                v.opening(Solid.arch(bx, nz + 0.5 + s * 0.5, 20, 25, 1.6, 0.5, 2, false), 1, WALL, x0, 19, Math.min(nz, nz + s), x1, 30, Math.max(nz, nz + s));
                for (int y = 20; y < 26; y++) v.set((int) bx, y, nz, of(TRIM, POST, 0));
                v.put((int) bx, 26, nz, TRIM);
                v.opening(Solid.arch(bx, az + 0.5 - s * 0.5, 4, 8, 1.6, 0.5, 2, false), 1, WALL, x0, 3, Math.min(az, az - s), x1, 12, Math.max(az, az - s));
                for (int y = 4; y < 9; y++) v.set((int) bx, y, az, of(TRIM, POST, 0));
            }
            // piers between the bays: shafts up the nave wall, buttresses outside with an arch over the aisle
            for (int k = 0; k <= bays; k++) {
                int bx = x0 + k * bay;
                for (int y = 1; y <= 25; y++) v.put(bx, y, nz - s, y < 3 ? BASE : COLUMN);
                v.set(bx, 26, nz - s, stairTop(TRIM, s > 0 ? 1 : 3));
                int bz = az + s;
                v.box(bx - 1, 0, Math.min(bz, bz + 2 * s), bx + 1, 15, Math.max(bz, bz + 2 * s), WALL);
                v.box(bx - 1, 0, Math.min(bz, bz + 2 * s), bx + 1, 2, Math.max(bz, bz + 2 * s), BASE);
                v.box(bx, 16, Math.min(bz, bz + s), bx, 18, Math.max(bz, bz + s), WALL);
                Kit.pinnacle(v, bx, 19, bz, 2);
                double from = az + 0.5 + s * 1.5, to = nz + 0.5 + s * 1.5;
                Solid fly = (px, py, pz) -> {
                    double t = (from - pz) / (from - to), up = 17 + 9.5 * Math.sin(Math.max(0, Math.min(1, t)) * 1.35), under = 11 + 13 * Math.sin(Math.max(0, Math.min(1, t)) * 1.5);
                    return t < 0 || t > 1 ? 9 : Math.max(Math.abs(px - bx - 0.5) - 0.5, Math.max(py - up, Math.min(up - 1.6, under) - py));
                };
                v.fill(fly, TRIM, bx, 10, Math.min(az, nz) - 2, bx, 30, Math.max(az, nz) + 2);
                // the rib across the nave
                double q = nave + 0.5;
                Solid rib = (px, py, pz) -> {
                    double u = Math.abs(pz - c), h = Math.hypot(u + q * 0.35, py - 26) - q * 1.35;
                    return py < 26 ? 9 : Math.max(Math.abs(px - bx - 0.5) - 0.5, Math.max(h - 1.4, -h));
                };
                v.fill(rib, RIB, bx, 26, mid - nave - 2, bx, 40, mid + nave + 2);
            }
            // courses
            for (int x = x0; x <= x1; x++) {
                v.lay(x, 15, nz - s, stairTop(TRIM, s > 0 ? 1 : 3));
                v.lay(x, 16, nz - s, of(TRIM, SLAB));
                v.lay(x, high, nz + 2 * s, stairTop(TRIM, s > 0 ? 3 : 1));
                v.lay(x, high + 1, nz + 2 * s, of(TRIM, SLAB));
                v.lay(x, low, az + s, stairTop(TRIM, s > 0 ? 3 : 1));
                v.set(x, high + 1, nz + s, (x - x0) % 3 == 1 ? of(TRIM) : of(TRIM, POST, 0));
                v.set(x, high + 2, nz + s, of(TRIM, SLAB));
            }
        }
        // the web of the vault between the ribs
        double q = nave + 0.5;
        Solid web = (px, py, pz) -> {
            double u = Math.abs(pz - c), h = Math.hypot(u + q * 0.35, py - 26) - q * 1.35;
            return py < 26 ? 9 : Math.max(h - 1.2, 0.2 - h);
        };
        v.fill(web, WEB, x0, 26, mid - nave - 1, x1 + 1, 40, mid + nave + 1);
        // the choir: half a round room with tall windows
        double hx = x1 + 1;
        Solid out = Solid.drum(hx, c, 0, high, nave + 1.5 + 0.5), in = Solid.drum(hx, c, -1, high + 1, nave + 0.5 - 0.5);
        v.fill((x, y, z) -> Math.max(Math.max(out.at(x, y, z), -in.at(x, y, z)), hx - x), WALL, x1, 0, 0, w - 1, high, d - 1);
        v.fill((x, y, z) -> Math.max(Solid.drum(hx, c, -1, 1, nave + 2).at(x, y, z), hx - x), FLOOR, x1, -1, 0, w - 1, 0, d - 1);
        for (int k = -2; k <= 2; k++) {
            v.opening(Solid.port(hx, c, k * Math.PI / 5, 4, 12, 8, 23, 1.2, 0.5), 1, WALL, x1, 7, 0, w - 1, 28, d - 1);
            double a = (k + 0.5) * Math.PI / 5;
            if (k < 2) {
                int bx = (int) Math.floor(hx + Math.cos(a) * (nave + 2.6)), bz = (int) Math.floor(c + Math.sin(a) * (nave + 2.6));
                v.box(bx, 0, bz, bx, 24, bz, WALL);
                v.set(bx, 25, bz, of(TRIM, POST, 0));
            }
        }
        Solid shellOut = Kit.domeShape(hx, 26, c, nave + 1.6, nave * 1.35, 0.1), shellIn = Kit.domeShape(hx, 26, c, nave + 0.4, nave * 1.35 - 1, 0.1);
        v.fill((x, y, z) -> Math.max(Math.max(shellOut.at(x, y, z), -shellIn.at(x, y, z)), hx - x), WEB, x1, 26, 0, w - 1, 44, d - 1);
        west(v, r, pad, front, mid, nave, high);
        return v.settle().trim();
    }

    /** The west front: two towers, the great door, and the round window over it. */
    private static void west(Vox v, Rand r, int pad, int front, int mid, int nave, int high) {
        int x0 = pad, x1 = pad + front - 1;
        double c = mid + 0.5;
        for (int s = -1; s <= 1; s += 2) {
            int z0 = s < 0 ? mid - nave - 9 : mid + nave + 1, z1 = z0 + 8, tall = s < 0 ? 46 : 42;
            v.walls(x0, 0, z0, x0 + 8, tall, z1, 2, WALL);
            for (int j = 0; j <= 3; j++) Kit.ring(v, x0, z0, x0 + 8, z1, 1, j, j == 3 ? 'A' : 'B');
            Side[] sides = Side.round(v, x0, z0, x0 + 8, z1);
            for (Side sd : sides) {
                sd.pier(0, 1, 4, tall - 2, WALL);
                sd.pier(8, 1, 4, tall - 2, WALL);
                sd.piece("window_tall", 2, 18);
                sd.piece("slit", 3, 7);
            }
            for (int y : new int[]{15, 28}) Kit.cornice(v, x0, z0, x0 + 8, z1, y, false);
            for (int q = 0; q < 2; q++) v.opening(Solid.arch(x0 + 4.5, z0 + 4.5, 32, tall - 5, 1.6, 0.5, 9, q == 0), 1, WALL, x0, 31, z0, x0 + 8, tall - 1, z1);
            Kit.cornice(v, x0, z0, x0 + 8, z1, tall, true);
            v.box(x0, tall, z0, x0 + 8, tall + 2, z1, TRIM);
            v.box(x0 + 2, tall, z0 + 2, x0 + 6, tall + 2, z1 - 2, 0);
            Kit.spire(v, x0 + 4.5, tall + 3, z0 + 4.5, 4.3, 14, false, ROOF, ROOF);
            for (int i = x0; i <= x0 + 8; i += 8) for (int k = z0; k <= z1; k += 8) Kit.pinnacle(v, i, tall + 3, k, 2);
            Kit.winding(v, x0 + 2, z0 + 2, x0 + 6, z1 - 2, 1, 28, s < 0 ? 0 : 2);
        }
        // the wall between them
        v.box(x0 + 1, 0, mid - nave, x0 + 2, high + 6, mid + nave, WALL);
        v.box(x0 + 3, 0, mid - nave - 1, x1, high, mid - nave - 1, WALL);
        v.box(x0 + 3, 0, mid + nave + 1, x1, high, mid + nave + 1, WALL);
        for (int k = 0; k < 3; k++) v.opening(Solid.arch(x0 + 1.5, c, 1, 7, 2 + k * 0.7, 0.3, 0.5 + (2 - k) * 0.5, true), 1, WALL, x0, 1, mid - nave, x0 + 2, 14, mid + nave);
        v.opening(Solid.arch(x0 + 1.5, c, 1, 7, 2, 0.3, 3, true), 0.8, WALL, x0, 1, mid - nave, x0 + 2, 14, mid + nave);
        rose(v, x0 + 1, 21.5, c, 5.4);
        for (int z = mid - nave; z <= mid + nave; z++) {
            v.set(x0, 14, z, stairTop(TRIM, 0));
            v.set(x0, 15, z, of(TRIM, SLAB));
            v.set(x0, 30, z, stairTop(TRIM, 0));
            v.set(x0, 31, z, of(TRIM, SLAB));
        }
        // the gable over the round window
        for (int z = mid - nave; z <= mid + nave; z++) {
            int top = high + 12 - Math.abs(z - mid);
            for (int y = high + 1; y <= top; y++) for (int x = x0 + 1; x <= x0 + 2; x++) v.put(x, y, z, WALL);
            v.set(x0 + 1, top + 1, z, z == mid ? of(TRIM, POST, 0) : stair(TRIM, z < mid ? 1 : 3));
            v.set(x0 + 2, top + 1, z, z == mid ? of(TRIM, POST, 0) : stair(TRIM, z < mid ? 1 : 3));
        }
        v.opening(Solid.arch(x0 + 1.5, c, high + 3, high + 5, 1, 0.3, 3, true), 0.8, WALL, x0, high + 2, mid - 3, x0 + 2, high + 9, mid + 3);
    }

    /** A round window through a wall that faces west, a wheel of stone in it: a ring within a ring, and eight spokes. */
    static void rose(Vox v, int x, double y, double z, double rad) {
        Solid hole = (px, py, pz) -> Math.max(Math.hypot(py - y, pz - z) - rad, Math.abs(px - x - 1) - 2);
        v.opening(hole, 1.05, WALL, x - 1, (int) (y - rad) - 2, (int) (z - rad) - 2, x + 2, (int) (y + rad) + 2, (int) (z + rad) + 2);
        for (int k = (int) (z - rad); k <= z + rad; k++)
            for (int j = (int) (y - rad); j <= y + rad; j++) {
                double a = j + 0.5 - y, b = k + 0.5 - z, q = Math.hypot(a, b);
                if (q > rad - 0.3 || v.get(x, j, k) != 0) continue;
                double t = Math.atan2(a, b) * 8 / (2 * Math.PI), f = Math.abs(t - Math.rint(t)) * 2 * Math.PI / 8 * q;
                if (Math.abs(q - 2) < 0.55) v.put(x, j, k, TRIM);
                else if (q > 2.3 && f < 0.5) v.set(x, j, k, of(TRIM));
                else if (q > 2.3) v.set(x, j, k, of(((int) Math.floor(t + 8) & 1) == 0 ? GLASS : TRACERY, PANE, 0));
            }
    }

    // ================================================================================================ temples

    /** A temple of columns on steps: a walled room within a row of columns, a gable at either end. Lies east to west. */
    static Vox temple(Rand r, int nx, int nz, int tall) {
        int pad = 5, gap = 4, w = (nx - 1) * gap + 2 + 2 * pad, d = (nz - 1) * gap + 2 + 2 * pad;
        Vox v = new Vox(w, d, -1, tall + 20);
        for (int k = 0; k < 3; k++) {
            v.box(pad - 3 + k, k == 0 ? -1 : k, pad - 3 + k, w - pad + 2 - k, k + 1, d - pad + 2 - k, k == 2 ? FLOOR : BASE);
            Kit.ring(v, pad - 3 + k, pad - 3 + k, w - pad + 2 - k, d - pad + 2 - k, 0, k + 1, 'A');
        }
        int y0 = 4, top = y0 + tall;
        for (int i = 0; i < nx; i++)
            for (int k = 0; k < nz; k++) {
                if (i != 0 && i != nx - 1 && k != 0 && k != nz - 1) continue;
                column(v, pad + i * gap, pad + k * gap, y0, top - 1);
            }
        int x1 = pad + (nx - 1) * gap + 1, z1 = pad + (nz - 1) * gap + 1;
        // beam, frieze and cornice
        v.walls(pad, top, pad, x1, top + 2, z1, 2, TRIM);
        for (Side sd : Side.round(v, pad, pad, x1, z1)) for (int u = 1; u < sd.len; u += 4) {
            sd.set(u, top + 1, 0, 'O');
            sd.set(u + 1, top + 1, 0, 'O');
        }
        Kit.cornice(v, pad, pad, x1, z1, top + 3, true);
        v.walls(pad, top + 3, pad, x1, top + 4, z1, 2, TRIM);
        // the gables
        int hz = (z1 - pad) / 2;
        for (int e = 0; e < 2; e++) {
            int x = e == 0 ? pad : x1 - 1;
            for (int z = pad - 1; z <= z1 + 1; z++) {
                int up = (Math.min(z - (pad - 1), z1 + 1 - z)) / 2;
                boolean half = (Math.min(z - (pad - 1), z1 + 1 - z) & 1) == 1;
                for (int y = top + 5; y < top + 5 + up; y++) for (int k = 0; k < 2; k++) v.put(x + k, y, z, WALL);
                for (int k = 0; k < 2; k++) v.set(x + k, top + 5 + up, z, of(TRIM, half ? FULL : SLAB));
            }
            v.put(x + (e == 0 ? 0 : 1), top + 6, pad + hz, GLYPH);
        }
        // the room within
        int a = pad + gap, b = x1 - gap, cz0 = pad + gap - 1, cz1 = z1 - gap + 1;
        if (nz >= 4) {
            v.walls(a, y0, cz0, b, top + 1, cz1, 1, WALL);
            v.box(a, y0, pad + hz - 1, a, y0 + 5, pad + hz + 2, 0);
            v.set(a, y0 + 5, pad + hz - 1, stairTop(TRIM, 3));
            v.set(a, y0 + 5, pad + hz + 2, stairTop(TRIM, 1));
            v.stamp(Pieces.thing("altar"), b - 7, y0 - 1, pad + hz - 1);
        }
        return v.settle().trim();
    }

    /** A thick round column, two blocks across, on a square foot with a spreading head. */
    static void column(Vox v, int x, int z, int y0, int y1) {
        for (int i = 0; i < 2; i++) for (int k = 0; k < 2; k++) {
            v.put(x + i, y0, z + k, BASE);
            for (int y = y0 + 1; y < y1; y++) v.set(x + i, y, z + k, of(COLUMN, PILLAR, 0));
            v.put(x + i, y1, z + k, TRIM);
        }
        Kit.ring(v, x, z, x + 1, z + 1, 1, y1, 'v');
    }

    /** A round temple: a ring of columns under a dome. */
    static Vox rotunda(Rand r, double rad, int tall) {
        int pad = (int) rad + 5, size = 2 * pad + 1;
        double c = pad + 0.5;
        Vox v = new Vox(size, size, -1, tall + (int) (rad * 1.4) + 14);
        for (int k = 0; k < 4; k++) Kit.shell(v, c, c, k == 0 ? -1 : k * 0.5, k * 0.5 + 0.5, rad + 3.4 - 0.8 * k, rad + 3.4 - 0.8 * k, 99, true, k == 3 ? FLOOR : BASE);
        int n = rad > 7 ? 12 : rad > 5 ? 10 : 8;
        for (int k = 0; k < n; k++) {
            double a = (k + 0.5) * 2 * Math.PI / n;
            int x = (int) Math.floor(c + Math.cos(a) * rad), z = (int) Math.floor(c + Math.sin(a) * rad);
            v.put(x, 2, z, BASE);
            for (int y = 3; y < tall; y++) v.set(x, y, z, of(COLUMN, PILLAR, 0));
            v.put(x, tall, z, TRIM);
        }
        Kit.shell(v, c, c, tall + 1, tall + 2, rad + 1, rad + 1, 2.2, true, TRIM);
        Kit.mould(v, c, c, tall + 2, rad + 1, true, TRIM, 1, 2);
        Kit.dome(v, c, tall + 2.5, c, rad + 0.7, 0.95, 1.5, 12, 0.05, ROOF, RIB);
        v.cut(Solid.drum(c, c, tall, tall + 30, 1.6), 0, tall + 2, 0, size - 1, v.hi, size - 1);
        v.stamp(Pieces.thing("altar"), pad - 2, 1, pad - 1);
        return v.settle().trim();
    }

    // ================================================================================================ the theatre

    /** An oval theatre: steps for seats down to a level floor, and round them an outer wall of arches over arches. */
    static Vox theatre(Rand r, double ax, double az) {
        int px = (int) ax + 4, pz = (int) az + 4, w = 2 * px + 1, d = 2 * pz + 1, tall = 23, floor = -3;
        double cx = px + 0.5, cz = pz + 0.5;
        Vox v = new Vox(w, d, floor - 1, tall + 6);
        int n = 4 * (int) Math.round((ax + az) * Math.PI / 4 / 6.4);
        for (int x = 0; x < w; x++)
            for (int z = 0; z < d; z++) {
                double dx = x + 0.5 - cx, dz = z + 0.5 - cz, q = Math.hypot(dx / ax, dz / az), inward = (1 - q) * Math.min(ax, az), a = Math.atan2(dz / az, dx / ax);
                if (inward < -0.5) continue;
                double f = a / (2 * Math.PI) * n;
                boolean aisle = Math.abs(f / (n / 8.0) - Math.rint(f / (n / 8.0))) * 2 * Math.PI / 8 * Math.hypot(dx, dz) < 1.1;
                if (inward < 2) {
                    // the outer wall
                    for (int y = -1; y <= tall; y++) v.put(x, y, z, WALL);
                } else if (inward < 6) {
                    // the walk behind it, vaulted, with a floor to each storey
                    v.put(x, 0, z, FLOOR);
                    v.put(x, 8, z, FLOOR);
                    v.put(x, 15, z, FLOOR);
                } else {
                    // the seats
                    double seat = 15 - (inward - 6) * 0.95;
                    if (seat > floor + 3) {
                        int y = (int) Math.floor(seat);
                        for (int j = floor; j <= y; j++) v.put(x, j, z, j == y ? (aisle ? PAVE : TRIM) : CORE);
                        if (aisle && seat - y >= 0.5) v.set(x, y + 1, z, of(PAVE, SLAB));
                    } else if (seat > floor + 2) for (int j = floor; j <= floor + 3; j++) v.put(x, j, z, j == floor + 3 ? TRIM : WALL);
                    else {
                        v.put(x, floor, z, SOIL);
                        for (int j = floor + 1; j <= 0; j++) v.put(x, j, z, VOID);
                    }
                }
            }
        // arches through the outer wall, storey over storey, a flat pier between each two
        for (int k = 0; k < n; k++) {
            double t = k * 2 * Math.PI / n, ex = Math.cos(t) * (ax - 1), ez = Math.sin(t) * (az - 1), nx = Math.cos(t) * az, nz = Math.sin(t) * ax, turn = Math.atan2(nz, nx);
            for (int s = 0; s < 3; s++) {
                int y = s * 7 + (s == 0 ? 1 : 2);
                v.opening(Solid.port(cx + ex, cz + ez, turn, -3, 3, y, y + 3, 1.7, 0.1), 0.95, WALL, (int) (cx + ex) - 5, y, (int) (cz + ez) - 5, (int) (cx + ex) + 5, y + 6, (int) (cz + ez) + 5);
            }
            double p = (k + 0.5) * 2 * Math.PI / n;
            int bx = (int) Math.floor(cx + Math.cos(p) * (ax + 0.4)), bz = (int) Math.floor(cz + Math.sin(p) * (az + 0.4));
            for (int y = 0; y < tall; y++) v.lay(bx, y, bz, of(y < 2 ? BASE : COLUMN, y < 2 ? OCT : PILLAR, y < 2 ? 255 : 0));
            // walls that carry the walk's floors
            for (double q = 2; q < 6; q += 0.5) {
                double m = 1 - q / Math.min(ax, az);
                int wx = (int) Math.floor(cx + Math.cos(p) * ax * m), wz = (int) Math.floor(cz + Math.sin(p) * az * m);
                for (int y = 0; y < 15; y++) if (v.get(wx, y, wz) == 0) v.put(wx, y, wz, CORE);
            }
        }
        // courses between the storeys
        for (int s = 1; s <= 3; s++) {
            int y = s * 7 + 1;
            for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
                double inward = (1 - Math.hypot((x + 0.5 - cx) / ax, (z + 0.5 - cz) / az)) * Math.min(ax, az);
                if (inward >= -1.3 && inward < 0.4) v.set(x, y, z, of(TRIM, inward < -0.5 ? SLAB_TOP : FULL));
            }
        }
        // the ways down onto the floor
        for (int q = 0; q < 2; q++) v.opening(Solid.arch(cx, cz, floor + 1, 3, 2.2, 0.1, 99, true), 1, WALL, q == 0 ? 0 : px, floor + 1, pz - 4, q == 0 ? px : w - 1, 8, pz + 4);
        return v.settle().trim();
    }

    // ================================================================================================ the baths

    /** A low square hall of pools under small domes, round one wide basin that lies open to the sky. */
    static Vox baths(Rand r, int s) {
        int pad = 4, size = s + 2 * pad, a = pad, b = pad + s - 1, c = size / 2, wall = 9;
        Vox v = new Vox(size, size, -3, 24);
        v.box(a, -1, a, b, 0, b, FLOOR);
        v.walls(a, 0, a, b, wall, b, 2, WALL);
        int in = s / 4;
        v.walls(a + in, 0, a + in, b - in, wall, b - in, 1, WALL);
        for (Side sd : Side.round(v, a, a, b, b)) {
            for (int j = 0; j <= 2; j++) for (int u = 0; u < sd.len; u++) sd.set(u, j, 1, j == 2 ? 'A' : 'B');
            for (int u : Side.spread(3, sd.len - 4, 5, 3)) sd.piece("eye", u, 4);
            sd.piece("arch5", sd.len / 2 - 3, 1);
            for (int j = 0; j <= 2; j++) for (int u = sd.len / 2 - 2; u <= sd.len / 2 + 2; u++) sd.set(u, j, 1, Pieces.OPEN);
        }
        for (Side sd : Side.round(v, a + in, a + in, b - in, b - in)) for (int u : Side.spread(1, sd.len - 2, 5, 0)) {
            for (int j = 1; j <= 6; j++) for (int k = 1; k < 4; k++) sd.set(u + k, j, 0, j == 6 ? (k == 1 ? '[' : k == 3 ? ']' : ':') : ':');
            for (int k = 0; k <= 4; k += 4) for (int j = 1; j < 6; j++) sd.set(u + k, j, 0, 'C');
        }
        Kit.cornice(v, a, a, b, b, wall, false);
        // the wide basin, and steps down into it
        v.box(a + in + 3, -3, a + in + 3, b - in - 3, -3, b - in - 3, PAVE);
        v.walls(a + in + 3, -2, a + in + 3, b - in - 3, 0, b - in - 3, 1, TRIM);
        v.box(a + in + 4, -2, a + in + 4, b - in - 4, -1, b - in - 4, WATER);
        v.box(a + in + 4, 0, a + in + 4, b - in - 4, 0, b - in - 4, VOID);
        // a dome over each corner room, a small pool under it
        double q = in / 2.0 - 0.2;
        for (int i = 0; i < 2; i++) for (int k = 0; k < 2; k++) {
            double x = i == 0 ? a + in / 2.0 + 0.5 : b + 0.5 - in / 2.0, z = k == 0 ? a + in / 2.0 + 0.5 : b + 0.5 - in / 2.0;
            Kit.shell(v, x, z, wall, wall + 2, q + 1, q + 1, 1.5, false, TRIM);
            Kit.dome(v, x, wall + 2, z, q + 0.8, 0.9, 1.3, 8, 0, ROOF, RIB);
            v.cut(Solid.drum(x, z, wall + 2, 40, 0.8));
            v.fill(Solid.drum(x, z, -1, 0, Math.max(1.5, q - 1.6)), WATER, (int) (x - q), -1, (int) (z - q), (int) (x + q), -1, (int) (z + q));
            v.fill(Solid.drum(x, z, 0, 1, Math.max(1.5, q - 1.6)), VOID, (int) (x - q), 0, (int) (z - q), (int) (x + q), 0, (int) (z + q));
        }
        return v.settle().trim();
    }
}
