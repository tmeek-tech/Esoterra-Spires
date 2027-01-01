package com.esoterra.spires.city;

import static com.esoterra.spires.city.Part.*;

/** The one building of a city that is seen first, from farthest off. */
final class Great {
    private Great() {}

    // ================================================================================================ the spire of rings

    /**
     * The Spire of Rings: an eight-sided tower on four great buttresses, open arcades high up, and on its head the bronze rings of a sphere of the
     * heavens, three of them, one inside the other.
     *
     * @param tall the rows from the ground to the rings' foot, 80 to 120
     */
    static Vox rings(Rand r, int tall) {
        double r0 = 13.5;
        int pad = 28, size = 2 * pad + 1;
        double c = pad + 0.5, ring = 15;
        Vox v = new Vox(size, size, -1, tall + (int) (ring * 2) + 12);
        // the platform and its steps
        for (int k = 0; k < 10; k++) Kit.shell(v, c, c, k == 0 ? -1 : k * 0.5, k * 0.5 + 0.5, 26.5 - 0.62 * k, 26.5 - 0.62 * k, 99, false, k >= 8 ? FLOOR : BASE);
        int foot = 5;
        double[] share = {0.36, 0.27, 0.21, 0.16}, rad = {13.5, 10.5, 8.5, 6.5};
        double y = foot;
        int room = tall - foot;
        for (int k = 0; k < 4; k++) {
            double h = Math.round(room * share[k]), y1 = y + h, rr = rad[k], t = k == 0 ? 3 : 2;
            Kit.shell(v, c, c, y, y1, rr, rr - 0.3, t, false, WALL);
            corners(v, c, (int) y, (int) y1 - 2, rr, k < 2);
            int rows = k == 0 ? 2 : 1;
            double each = (h - 4) / rows;
            for (int j = 0; j < rows; j++) {
                double a = y + 1 + j * each, half = k == 0 ? (j == 0 ? 3 : 2) : k == 1 ? 1.9 : k == 2 ? 1.8 : 1.6;
                for (int q = 0; q < 8; q++) {
                    boolean way = k == 0 && j == 0;
                    if (way && (q & 1) == 1) {
                        // blind arches between the four doors
                        blind(v, c, q, rr, a + 4, a + each - 6, 2);
                        continue;
                    }
                    double sill = way ? foot : a + 3, spring = a + each - 2 - half * 1.5;
                    v.opening(Solid.port(c, c, q * Math.PI / 4, rr - 5, rr + 4, sill, spring, half, 0.45), 1.05, WALL, 0, (int) sill, 0, size - 1, (int) y1 + 1, size - 1);
                    // a mullion and a ring in the head of the tall windows
                    if (!way && half > 1.7) mullion(v, c, q, rr, sill, spring);
                }
                if (j > 0) Kit.mould(v, c, c, a, rr, false, TRIM, 1, 2, 1);
            }
            Kit.mould(v, c, c, y1 - 3, rr - 0.3, false, TRIM, 1, 2, 3, 4, 4, 4);
            Kit.shell(v, c, c, y1 - 0.5, y1, rr + 1.7, rr + 1.7, k == 3 ? 99 : 6, false, FLOOR);
            if (k < 3) {
                Towers.balustrade(v, c, (int) y1, rr + 1.7);
                // a pinnacle on every other corner of the shoulder
                for (int q = 0; q < 8; q++) {
                    double a = (q + 0.5) * Math.PI / 4, cr = (rr + 0.6) / Math.cos(Math.PI / 8);
                    int px = (int) Math.floor(c + Math.cos(a) * cr), pz = (int) Math.floor(c + Math.sin(a) * cr);
                    Kit.pinnacle(v, px, (int) y1, pz, k == 0 ? 5 : 3);
                }
            }
            y = y1;
        }
        buttresses(v, c, foot, (int) (foot + room * 0.36), rad[0]);
        inner(v, c, foot, tall, 5.2);
        // the head: a crown of eight horns that hold the rings
        double top = y, cy = top + ring + 1.5;
        Kit.mould(v, c, c, top, 7, false, TRIM, 0, 1);
        for (int q = 0; q < 4; q++) {
            double a = (q + 0.5) * Math.PI / 2;
            Solid horn = (px, py, pz) -> {
                double t = (py - top) / 11, bow = 6.2 + 3.4 * Math.sin(Math.max(0, Math.min(1, t)) * 1.7);
                return t < 0 || t > 1 ? 9 : Math.hypot(px - (c + Math.cos(a) * bow), pz - (c + Math.sin(a) * bow)) - (1.7 - 0.7 * t);
            };
            v.fill(horn, TRIM, 0, (int) top, 0, size - 1, (int) top + 12, size - 1);
        }
        spheres(v, c, cy, ring);
        return v.settle().trim();
    }

    /** The three rings: one lies level, two stand up across each other, and a small ball hangs in the middle on a rod. */
    static void spheres(Vox v, double c, double cy, double ring) {
        v.fill(Solid.ring(c, cy, c, ring, 0.95, 1), METAL);
        v.fill(Solid.ring(c, cy, c, ring, 0.95, 0), METAL);
        v.fill(Solid.ring(c, cy, c, ring - 2.2, 0.8, 2), METAL);
        // the light they kept in the middle of them has never gone out
        v.fill(Solid.ball(c, cy, c, 2.2), LAMP);
        for (int y = (int) (cy - ring); y <= cy + ring; y++) if (v.get((int) c, y, (int) c) == 0) v.set((int) c, y, (int) c, of(METAL, POST, 0));
    }

    /** Ribs up the corners of an eight-sided body, doubled where it is strong. */
    private static void corners(Vox v, double c, int y0, int y1, double r, boolean strong) {
        double cr = r / Math.cos(Math.PI / 8);
        for (int k = 0; k < 8; k++) {
            double a = (k + 0.5) * Math.PI / 4, q = cr + (strong ? 0.5 : -0.1);
            int x = (int) Math.floor(c + Math.cos(a) * q), z = (int) Math.floor(c + Math.sin(a) * q), sx = Math.cos(a) > 0 ? -1 : 1, sz = Math.sin(a) > 0 ? -1 : 1;
            for (int y = y0; y <= y1; y++) {
                v.put(x, y, z, TRIM);
                if (strong) {
                    v.put(x + sx, y, z, TRIM);
                    v.put(x, y, z + sz, TRIM);
                }
            }
        }
    }

    private static void blind(Vox v, double c, int q, double r, double y0, double y1, double half) {
        Solid o = Solid.port(c, c, q * Math.PI / 4, r - 0.9, r + 2, y0, y1, half, 0.45);
        v.opening(o, 1.05, WALL, 0, (int) y0, 0, v.w - 1, (int) y1 + 6, v.d - 1);
    }

    /** A thin post up the middle of a window on a side that faces one of the four ways, and a latticed ring in its head. */
    private static void mullion(Vox v, double c, int q, double r, double sill, double spring) {
        if ((q & 1) == 1) return;
        int d = q / 2, x = (int) Math.floor(c + DX[d] * (r - 0.6)), z = (int) Math.floor(c + DZ[d] * (r - 0.6));
        for (int y = (int) sill; y < spring; y++) v.set(x, y, z, of(TRIM, POST, 0));
        v.put(x, (int) spring, z, TRIM);
        int s = d + 1 & 3;
        for (int k = -1; k <= 1; k += 2) v.lay(x + DX[s] * k, (int) spring, z + DZ[s] * k, stairTop(TRIM, k > 0 ? s : s + 2));
        v.set(x, (int) spring + 1, z, of(TRACERY, PANE, 0));
    }

    /** Four great buttresses on the slanting sides, each a pier with an arch that leans on the tower. */
    private static void buttresses(Vox v, double c, int y0, int y1, double r) {
        for (int q = 0; q < 4; q++) {
            double a = (q + 0.5) * Math.PI / 2, ca = Math.cos(a), sa = Math.sin(a), out = r + 8.5;
            double px = c + ca * out, pz = c + sa * out;
            int b = 4, x = (int) px, z = (int) pz, top = y1 - 9;
            v.box(x - 2, y0 - 5, z - 2, x + 2, top, z + 2, WALL);
            v.box(x - 2, y0 - 5, z - 2, x + 2, y0 + 1, z + 2, BASE);
            Kit.ring(v, x - 2, z - 2, x + 2, z + 2, 1, y0 + 1, 'A');
            for (int y = y0 + 1; y > 0; y--) if (y <= y0) Kit.ring(v, x - 2, z - 2, x + 2, z + 2, 1, y, 'B');
            for (int j = 0; j < 3; j++) Kit.ring(v, x - 2, z - 2, x + 2, z + 2, 1, y0 + 9 + j * 9, '-');
            Kit.cornice(v, x - 2, z - 2, x + 2, z + 2, top, false);
            Kit.spire(v, x + 0.5, top + 1, z + 0.5, 2.6, 9, false, TRIM, TRIM);
            Kit.finial(v, x, top + 9, z, 3);
            // the arch: from the pier's shoulder up onto the tower
            double from = out - 1.5, to = r - 1;
            Solid fly = (sx, sy, sz) -> {
                double dx = sx - c, dz = sz - c, o = dx * ca + dz * sa, off = Math.abs(dz * ca - dx * sa);
                double t = (from - o) / (from - to), up = top - 6 + 10 * Math.sin(Math.max(0, Math.min(1, t)) * 1.4), under = top - 14 + 15 * Math.sin(Math.max(0, Math.min(1, t)) * 1.5);
                return t < 0 || t > 1 ? 9 : Math.max(off - 1.2, Math.max(sy - up, Math.min(up - 2.2, under) - sy));
            };
            int far = (int) out + 3;
            v.fill(fly, TRIM, (int) c - far, top - 15, (int) c - far, (int) c + far, y1 + 6, (int) c + far);
        }
    }

    /** A stair of stone that winds up the inside from landing to landing. */
    private static void inner(Vox v, double c, int y0, int y1, double r) {
        double pitch = 13, a = 0.3, da = 0.02;
        for (double y = y0; y < y1 - 1; y += pitch * da / (2 * Math.PI)) {
            double q1 = y > y1 * 0.8 ? r - 1.2 : r;
            for (double q = q1 - 2.1; q <= q1; q += 0.4) {
                int x = (int) Math.floor(c + Math.cos(a) * q), z = (int) Math.floor(c + Math.sin(a) * q), yy = (int) Math.floor(y);
                if (v.get(x, yy, z) == 0) v.set(x, yy, z, of(WALL, y - yy < 0.5 ? SLAB : FULL));
            }
            a += da;
        }
        // the newel it winds round
        for (int y = y0; y < y1; y++) v.box((int) c - 2, y, (int) c - 2, (int) c + 2, y, (int) c + 2, 0);
        Kit.shell(v, c, c, y0, y1, 2.6, 2.6, 99, false, CORE);
    }

    // ================================================================================================ the great dome

    /**
     * The Great Dome: a round hall under a ribbed dome on a drum ringed with columns, four half-domes leaning on it, and a pylon at each corner that
     * holds a bronze ring against the sky.
     */
    static Vox dome(Rand r, double rad) {
        int pad = (int) rad + 19, size = 2 * pad + 1;
        double c = pad + 0.5;
        Vox v = new Vox(size, size, -1, (int) (rad * 3.6) + 44);
        // the block the dome stands on
        int s = (int) rad + 8, a = pad - s, b = pad + s, wall = (int) (rad * 0.95) + 2;
        v.box(a - 3, -1, a - 3, b + 3, 1, b + 3, BASE);
        Kit.ring(v, a - 3, a - 3, b + 3, b + 3, 1, 1, 'A');
        Kit.ring(v, a - 3, a - 3, b + 3, b + 3, 1, 0, 'B');
        v.box(a - 2, 1, a - 2, b + 2, 1, b + 2, FLOOR);
        v.walls(a, 2, a, b, wall, b, 3, WALL);
        for (Side sd : Side.round(v, a, a, b, b)) {
            int n = sd.len;
            sd.wall(0, n - 1, 2, 4, 1, BASE);
            for (int u = 0; u < n; u++) sd.set(u, 5, 1, 'A');
            for (int u = 0; u < n; u++) for (int y = 2; y < 5; y++) sd.set(u, y, 1, 'B');
            // a great door in the middle, tall windows to its sides
            int mid = n / 2;
            for (int u : new int[]{0, 1, n - 2, n - 1}) for (int y = 2; y < wall; y++) sd.set(u, y, 1, 'T');
            for (int k = -2; k <= 2; k++) {
                if (k == 0) continue;
                int u = mid + k * (int) Math.round(rad * 0.36);
                for (int y = 6; y < wall; y++) sd.set(u + (k < 0 ? 3 : -3), y, 1, 'T');
                Pieces.Face f = Pieces.face(wall > 20 ? "twin_ring" : "window_tall");
                sd.piece(f, u - f.w() / 2, wall - f.h() - 4);
            }
            for (int u = mid - 6; u <= mid + 6; u++) for (int y = 2; y <= 5; y++) sd.set(u, y, 1, Pieces.OPEN);
        }
        for (int q = 0; q < 2; q++) {
            Solid door = Solid.arch(c, c, 2, wall * 0.42, 3.6, 0.25, 99, q == 0);
            v.opening(door, 1.6, WALL, a - 1, 2, a - 1, b + 1, wall, b + 1);
        }
        Kit.cornice(v, a, a, b, b, wall - 1, true);
        v.box(a, wall + 1, a, b, wall + 1, b, FLOOR);
        Kit.parapet(v, a, a, b, b, wall + 2, "posts");
        // the round hall within
        Kit.shell(v, c, c, 1, wall + 2, rad + 1.5, rad + 1.5, 2.5, true, WALL);
        Solid hall = Solid.drum(c, c, 2, wall + 3, rad - 1);
        v.cut(hall, 0, 2, 0, size - 1, wall + 3, size - 1);
        for (int q = 0; q < 8; q++) v.opening(Solid.port(c, c, q * Math.PI / 4, rad - 3, rad + 4, 2, wall * 0.55, (q & 1) == 0 ? 4 : 2.6, 0.2), 1.1, WALL, 0, 2, 0, size - 1, wall + 1, size - 1);
        // the drum: windows between columns
        double y0 = wall + 2, dh = Math.round(rad * 0.62);
        Kit.shell(v, c, c, y0, y0 + dh, rad, rad, 2, true, WALL);
        Kit.mould(v, c, c, y0, rad, true, BASE, 5, 5, 4, 3);
        int n = 16;
        for (int k = 0; k < n; k++) {
            double t = k * 2 * Math.PI / n;
            v.opening(Solid.port(c, c, t, rad - 4, rad + 3, y0 + 3, y0 + dh - 4, 1.3, 0.1), 1, WALL, 0, (int) y0, 0, size - 1, (int) (y0 + dh), size - 1);
            double u = t + Math.PI / n;
            int x = (int) Math.floor(c + Math.cos(u) * (rad + 1.6)), z = (int) Math.floor(c + Math.sin(u) * (rad + 1.6));
            v.put(x, (int) y0 + 1, z, BASE);
            v.put(x, (int) y0 + 2, z, BASE);
            for (int y = (int) y0 + 3; y < y0 + dh - 1; y++) v.set(x, y, z, of(COLUMN, PILLAR, 0));
        }
        Kit.mould(v, c, c, y0 + dh - 1.5, rad, true, TRIM, 3, 4, 5, 6);
        Kit.dome(v, c, y0 + dh, c, rad + 0.6, 0.98, 1.6, 16, 0.08, ROOF, RIB);
        // the eye of the dome, and the lantern over it
        double head = y0 + dh + (rad + 0.6) * 0.98;
        v.cut(Solid.drum(c, c, head - 5, head + 3, 3), 0, (int) head - 6, 0, size - 1, (int) head + 4, size - 1);
        Kit.shell(v, c, c, head - 2.5, head - 1, 4.4, 4.4, 1.6, false, TRIM);
        Towers.lantern(v, c, (int) head - 1, 4.4, false, true);
        // half-domes on the four sides, over the arms of the hall
        for (int q = 0; q < 4; q++) {
            double hx = c + DX[q] * (rad + 0.5), hz = c + DZ[q] * (rad + 0.5), hr = rad * 0.52;
            int dir = q;
            Solid half = Kit.domeShape(hx, y0, hz, hr, hr * 0.95, 0).less(Kit.domeShape(hx, y0, hz, hr - 1.4, hr * 0.95 - 1.4, 0));
            v.fill((x, y, z) -> Math.max(half.at(x, y, z), rad - 1.2 - Math.hypot(x - c, z - c)), ROOF, 0, (int) y0, 0, size - 1, (int) (y0 + hr) + 1, size - 1);
        }
        // a pylon at every corner
        for (int q = 0; q < 4; q++) {
            double tx = c + (q % 3 == 0 ? 1 : -1) * (s + 4), tz = c + (q < 2 ? 1 : -1) * (s + 4);
            pylon(v, tx, tz, (int) (wall + dh + rad * 0.95), 5.5, 2);
        }
        return v.settle().trim();
    }

    /** A tall square pylon that narrows as it rises and holds an upright bronze ring against the sky. */
    static void pylon(Vox v, double cx, double cz, int tall, double ring, int face) {
        int x = (int) Math.floor(cx), z = (int) Math.floor(cz);
        v.box(x - 4, -1, z - 4, x + 4, 5, z + 4, BASE);
        Kit.ring(v, x - 4, z - 4, x + 4, z + 4, 1, 1, 'A');
        Kit.ring(v, x - 4, z - 4, x + 4, z + 4, 0, 5, 'A');
        int[] at = {(int) (tall * 0.42), (int) (tall * 0.74), tall};
        int y = 5;
        for (int k = 0; k < 3; k++) {
            int h = 3 - k, top = at[k];
            v.box(x - h, y, z - h, x + h, top, z + h, WALL);
            for (int i = -h; i <= h; i += 2 * h) for (int j = -h; j <= h; j += 2 * h) for (int q = y; q <= top; q++) v.put(x + i, q, z + j, TRIM);
            Kit.ring(v, x - h, z - h, x + h, z + h, 1, top - 1, 'v');
            Kit.ring(v, x - h, z - h, x + h, z + h, 1, top, k == 2 ? 'T' : 'A');
            if (h > 1) for (Side sd : Side.round(v, x - h, z - h, x + h, z + h)) for (int j = y + 4; j < top - 4; j += 6) {
                sd.set(h, j, 0, 'O');
                for (int q = 1; q < 4 && j + q < top - 2; q++) sd.set(h, j + q, 0, Pieces.OPEN);
            }
            y = top;
        }
        v.box(x - 1, tall, z - 1, x + 1, tall + 2, z + 1, TRIM);
        v.fill(Solid.ring(x + 0.5, tall + 2 + ring, z + 0.5, ring, 0.8, face), METAL, x - (int) ring - 2, tall, z - (int) ring - 2, x + (int) ring + 2, tall + (int) (2 * ring) + 4, z + (int) ring + 2);
    }

    // ================================================================================================ the stepped temple

    /** A broad stepped mountain of masonry with a long stair up each side it faces, and a colonnaded temple with a dome on its head. */
    static Vox mount(Rand r, int side, int steps) {
        int pad = 6, size = side + 2 * pad, h = 6;
        Vox v = new Vox(size, size, -1, steps * h + 40);
        double c = size / 2.0;
        for (int k = 0; k < steps; k++) {
            int a = pad + 4 * k, b = pad + side - 1 - 4 * k, y = k * h;
            // a shell of stone round a rough core
            v.box(a, y + (k == 0 ? -1 : 0), a, b, y + h, b, CORE);
            v.walls(a, y + (k == 0 ? -1 : 0), a, b, y + h, b, 2, WALL);
            v.box(a, y + h, a, b, y + h, b, FLOOR);
            Kit.ring(v, a, a, b, b, 1, y + 1, k == 0 ? 'A' : '.');
            Kit.ring(v, a, a, b, b, 1, y + h - 1, 'v');
            Kit.ring(v, a, a, b, b, 1, y + h, '_');
            for (Side sd : Side.round(v, a, a, b, b)) {
                for (int u = 3; u < sd.len - 3; u += 6) for (int j = 1; j < h - 1; j++) for (int q = 0; q < 2; q++) sd.set(u + q, y + j, 1, 'T');
                if (k > 0) for (int u = 6; u < sd.len - 5; u += 6) for (int j = 2; j < h - 1; j++) sd.set(u, y + j, 0, j == h - 2 ? 'O' : ':');
            }
        }
        // the stairs, between low walls
        int top = steps * h, run = steps * 4 + 3, half = 5;
        for (int q = 0; q < 4; q++) {
            Side sd = Side.round(v, pad, pad, pad + side - 1, pad + side - 1)[q];
            int m = sd.len / 2;
            for (int u = m - half - 1; u <= m + half + 1; u++)
                for (int o = 4; o > -run - 2; o--) {
                    double y = (4 - o + 1) * (double) top / (run + 4);
                    int yy = Math.min(top, (int) Math.floor(y));
                    boolean kerb = Math.abs(u - m) > half;
                    if (yy >= top && o < -run + 3) break;
                    for (int j = 0; j <= yy + (kerb ? 1 : 0); j++) sd.set(u, j, o, of(kerb ? TRIM : j == yy ? PAVE : CORE));
                    if (!kerb) {
                        double part = y - Math.floor(y);
                        sd.set(u, Math.min(top, yy + 1), o, yy >= top ? 0 : part >= 0.5 ? of(PAVE, SLAB) : 0);
                    }
                    // open to the sky all the way up
                    for (int j = yy + (kerb ? 2 : yy >= top ? 1 : 2); j <= top + 1; j++) sd.set(u, j, o, Pieces.OPEN);
                }
        }
        // the temple on its head
        double rr = (side - 8 * steps) / 2.0 - 1.5;
        Kit.shell(v, c, c, top + 1, top + 2, rr + 1, rr + 1, 99, false, BASE);
        int n = 12, tall = 9;
        for (int k = 0; k < n; k++) {
            double t = (k + 0.5) * 2 * Math.PI / n;
            int x = (int) Math.floor(c + Math.cos(t) * rr), z = (int) Math.floor(c + Math.sin(t) * rr);
            v.put(x, top + 2, z, BASE);
            for (int j = 3; j < tall + 2; j++) v.set(x, top + j, z, of(COLUMN, PILLAR, 0));
        }
        Kit.shell(v, c, c, top + 2, top + tall + 2, rr - 2.5, rr - 2.5, 1.5, true, WALL);
        for (int q = 0; q < 4; q++) v.opening(Solid.port(c, c, q * Math.PI / 2, 0, rr - 1, top + 2, top + 6, 1.6, 0.3), 1, WALL, 0, top + 2, 0, size - 1, top + tall + 2, size - 1);
        Kit.shell(v, c, c, top + tall + 2, top + tall + 3, rr + 1, rr + 1, 4, true, TRIM);
        Kit.mould(v, c, c, top + tall + 3, rr + 1, true, TRIM, 1, 2);
        Kit.shell(v, c, c, top + tall + 3, top + tall + 6, rr - 1, rr - 1, 1.6, true, WALL);
        for (int k = 0; k < 8; k++) v.cut(Solid.port(c, c, k * Math.PI / 4, rr - 4, rr + 1, top + tall + 4, top + tall + 5, 0.8, 0));
        Kit.dome(v, c, top + tall + 6, c, rr - 0.6, 1.05, 1.5, 12, 0.12, ROOF, RIB);
        Kit.finial(v, (int) c, (int) (top + tall + 6 + rr * 1.12), (int) c, 5);
        // the light they climbed to
        for (int j = 3; j < 6; j++) v.set((int) c, top + j, (int) c, j == 3 ? of(BASE) : of(METAL, POST, 0));
        Kit.light(v, (int) c, top + 6, (int) c, true, true);
        return v.settle().trim();
    }
}
