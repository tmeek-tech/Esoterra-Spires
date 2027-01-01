package com.esoterra.spires.city;

import static com.esoterra.spires.city.Part.*;

/** Walls, gates, towers on them, the aqueduct, bridges, and the things that stand in squares. */
final class Works {
    private Works() {}

    /** A gate in the city wall: two towers and the way between them. It faces south. */
    static Vox gate(Rand r) {
        int pad = 3, w = 35 + 2 * pad, d = 11 + 2 * pad;
        Vox v = new Vox(w, d, -1, 46);
        double cx = w / 2.0, cz = d / 2.0;
        for (int s = -1; s <= 1; s += 2) {
            double tx = cx + s * 11;
            Kit.shell(v, tx, cz, -1, 30, 6, 5.6, 2, true, WALL);
            Kit.mould(v, tx, cz, 0, 6, true, BASE, 3, 3, 3, 3, 2, 2, 1);
            for (int y : new int[]{10, 20}) Kit.mould(v, tx, cz, y, 5.8, true, TRIM, 1, 1);
            for (int k = 0; k < 8; k++) for (int y : new int[]{5, 13, 23}) v.cut(Solid.port(tx, cz, k * Math.PI / 4 + (y == 13 ? 0.4 : 0), 2, 8, y, y + 2.5, 0.6, 0.2));
            Kit.mould(v, tx, cz, 28.5, 5.6, true, TRIM, 1, 2, 3, 4);
            Kit.shell(v, tx, cz, 30, 31, 7.4, 7.4, 1.4, true, WALL);
            for (int k = 0; k < 12; k++) {
                int x = (int) Math.floor(tx + Math.cos(k * Math.PI / 6) * 6.7), z = (int) Math.floor(cz + Math.sin(k * Math.PI / 6) * 6.7);
                v.put(x, 31, z, WALL);
                v.set(x, 32, z, of(WALL, SLAB));
            }
            Kit.shell(v, tx, cz, 30, 34, 4.4, 4.4, 1.4, true, WALL);
            Kit.dome(v, tx, 34, cz, 5, 1.15, 1.4, 8, 0.2, ROOF, RIB);
            Kit.finial(v, (int) tx, 40, (int) cz, 4);
        }
        int x0 = (int) cx - 7, x1 = (int) cx + 7, z0 = pad + 1, z1 = d - pad - 2;
        v.box(x0, 0, z0, x1, 24, z1, WALL);
        v.opening(Solid.arch(cx, cz, 0, 8, 3.5, 0.2, 99, false), 1.3, WALL, x0, 0, z0 - 1, x1, 14, z1 + 1);
        for (int e = 0; e < 2; e++) {
            Side sd = e == 0 ? new Side(v, 1, x0, z1, x1 - x0 + 1) : new Side(v, 3, x1, z0, x1 - x0 + 1);
            for (int u = 0; u < sd.len; u++) {
                sd.set(u, 15, 1, 'v');
                sd.set(u, 16, 1, '_');
                sd.set(u, 24, 1, (u & 1) == 0 ? 'v' : '-');
                sd.set(u, 25, 1, '_');
                sd.set(u, 25, 0, 'T');
                sd.set(u, 26, 0, (u & 1) == 0 ? '#' : '.');
            }
            for (int u = 1; u < sd.len - 4; u += 5) sd.piece("niche", u, 17);
            sd.set(7, 13, 0, 'G');
        }
        return v.settle().trim();
    }

    /** A length of the city wall, {@code len} long, a walk on top behind its battlements. Outside lies to its south. */
    static Vox wall(int len, int tall) {
        Vox v = new Vox(len, 9, -1, tall + 4);
        v.box(0, -1, 2, len - 1, tall, 6, CORE);
        v.box(0, 0, 6, len - 1, tall, 6, WALL);
        v.box(0, 0, 2, len - 1, tall, 2, WALL);
        v.box(0, tall, 3, len - 1, tall, 5, FLOOR);
        for (int x = 0; x < len; x++) {
            v.put(x, 0, 7, BASE);
            v.put(x, 1, 7, BASE);
            v.set(x, 2, 7, stair(BASE, 3));
            v.set(x, tall - 1, 7, stairTop(TRIM, 3));
            v.set(x, tall, 7, of(TRIM, SLAB));
            v.put(x, tall + 1, 6, WALL);
            if (x % 4 < 2) v.put(x, tall + 2, 6, WALL);
            v.set(x, tall + 1, 2, x % 6 == 0 ? of(WALL) : of(WALL, SLAB));
            // relieving arches along its foot
            if (x % 9 == 4) v.opening(Solid.arch(x + 0.5, 7.5, 3, tall - 6, 2.5, 0.2, 1.4, false), 1, WALL, x - 4, 3, 6, x + 4, tall - 1, 6);
        }
        return v.settle();
    }

    /** A tower on the city wall. */
    static Vox watch(Rand r, boolean round) {
        int pad = 9, size = 2 * pad + 1, tall = r.between(19, 25);
        double c = pad + 0.5;
        Vox v = new Vox(size, size, -1, tall + 18);
        Kit.shell(v, c, c, -1, tall, 5.6, 5.4, 2, round, WALL);
        Kit.mould(v, c, c, 0, 5.6, round, BASE, 3, 3, 3, 2, 2, 1);
        Kit.mould(v, c, c, tall - 8, 5.5, round, TRIM, 1, 1);
        for (int k = 0; k < 8; k++) for (int y : new int[]{6, tall - 6}) v.cut(Solid.port(c, c, k * Math.PI / 4, 2, 8, y, y + 2.5, 0.6, 0.2));
        v.opening(Solid.port(c, c, -Math.PI / 2, 2, 8, 0, 3, 1.2, 0.2), 1, WALL, 0, 0, 0, size - 1, 6, size - 1);
        Kit.mould(v, c, c, tall - 1.5, 5.4, round, TRIM, 1, 2, 3);
        Kit.shell(v, c, c, tall, tall + 1, 7, 7, 1.4, round, WALL);
        for (int k = 0; k < 12; k++) {
            int x = (int) Math.floor(c + Math.cos(k * Math.PI / 6) * 6.3), z = (int) Math.floor(c + Math.sin(k * Math.PI / 6) * 6.3);
            v.put(x, tall + 1, z, WALL);
        }
        if (r.chance(0.6)) {
            Kit.shell(v, c, c, tall, tall + 3, 4.2, 4.2, 1.4, round, WALL);
            Kit.spire(v, c, tall + 3, c, 4.8, 11, round, ROOF, ROOF);
            Kit.finial(v, (int) c, tall + 13, (int) c, 3);
        }
        return v.settle().trim();
    }

    /**
     * One bay of the aqueduct, eleven blocks from pier to pier, along x: arches over arches up to the channel at {@code tall}. The piers go down
     * {@code deep} rows under the ground.
     */
    static Vox aqueduct(int tall, int deep, boolean water) {
        int bay = 11, w = bay, d = 9;
        Vox v = new Vox(w, d, -deep, tall + 3);
        double cx = w / 2.0;
        int upper = tall - 9;
        v.box(0, -deep, 2, w - 1, tall, 6, WALL);
        v.box(0, -deep, 3, w - 1, tall, 5, CORE);
        // the low arches, as high as they come, and the small ones over them
        double half = 3.5;
        int spring = upper - 6;
        v.opening(Solid.arch(cx, 4.5, -deep, spring, half, 0, 9, false), 1.05, WALL, 0, -deep, 0, w - 1, upper, d - 1);
        for (int k = 0; k < 2; k++) v.opening(Solid.arch(k == 0 ? 2.75 : w - 2.75, 4.5, upper + 2, upper + 5, 1.75, 0, 9, false), 0.9, WALL, 0, upper + 2, 0, w - 1, tall - 1, d - 1);
        for (int x = 0; x < w; x++) for (int s = 0; s < 2; s++) {
            int z = s == 0 ? 1 : 7, in = s == 0 ? 1 : 3;
            v.set(x, upper, z, stairTop(TRIM, in));
            v.set(x, upper + 1, z, of(TRIM, SLAB));
            v.set(x, tall - 1, z, stairTop(TRIM, in));
            v.set(x, tall, z, of(TRIM, SLAB));
            v.put(x, tall + 1, s == 0 ? 2 : 6, TRIM);
        }
        // piers that widen toward their feet
        for (int x : new int[]{0, 1, w - 1}) for (int y = -deep; y < Math.min(spring - 2, upper); y++) {
            v.put(x, y, 1, y < 3 ? BASE : WALL);
            v.put(x, y, 7, y < 3 ? BASE : WALL);
        }
        v.box(0, tall, 3, w - 1, tall, 5, PAVE);
        if (water) v.box(0, tall + 1, 3, w - 1, tall + 1, 5, WATER);
        return v.settle();
    }

    /** A tall column by itself with a bronze ring on its head. */
    static Vox pillar(Rand r, int tall) {
        Vox v = new Vox(13, 13, -1, tall + 14);
        for (int k = 0; k < 3; k++) v.box(1 + k, k == 0 ? -1 : k, 1 + k, 11 - k, k, 11 - k, BASE);
        for (int k = 0; k < 3; k++) Kit.ring(v, 1 + k, 1 + k, 11 - k, 11 - k, 0, k, k == 0 ? '=' : 'A');
        v.box(4, 3, 4, 8, 6, 8, TRIM);
        Kit.shell(v, 6.5, 6.5, 7, tall, 1.9, 1.6, 9, true, COLUMN);
        Kit.mould(v, 6.5, 6.5, tall - 1, 1.6, true, TRIM, 1, 2, 3, 3);
        v.fill(Solid.ring(6.5, tall + 4.6, 6.5, 3.6, 0.75, r.below(2) * 2), METAL);
        return v.settle().trim();
    }

    /**
     * A robed figure on a plinth, its head bowed, its hands together, {@code h} rows from its feet to its hood. It faces south.
     */
    static Vox figure(Rand r, double h, boolean ring) {
        double s = h / 10;
        int half = (int) Math.ceil(3.2 * s) + 2, size = 2 * half + 1, foot = (int) Math.max(3, Math.round(h * 0.3));
        double c = half + 0.5;
        Vox v = new Vox(size, size, -1, foot + (int) h + 5);
        v.box(1, -1, 1, size - 2, 1, size - 2, BASE);
        Kit.ring(v, 1, 1, size - 2, size - 2, 0, 1, 'A');
        v.box(2, 2, 2, size - 3, foot - 1, size - 3, TRIM);
        Kit.ring(v, 2, 2, size - 3, size - 3, 0, foot, '_');
        v.put(size / 2, Math.max(2, foot - 2), size - 3, GLYPH);
        double y0 = foot + (h > 14 ? 0.5 : 0);
        Solid robe = (x, y, z) -> {
            double t = (y - y0) / h, a = Math.atan2(z - c, x - c);
            if (t < 0 || t > 0.8) return 9;
            double fold = 0.12 * s * Math.sin(a * 9) * (1 - t), rx = (2.35 - 1.25 * t + 0.6 * Math.exp(-t * 9)) * s, rz = rx * 0.82;
            return (Math.hypot((x - c) / rx, (z - c) / rz) - 1) * rz - fold;
        };
        Solid shoulders = Solid.egg(c, y0 + h * 0.72, c, 2.1 * s, 1.25 * s, 1.35 * s);
        Solid hood = Solid.egg(c, y0 + h * 0.89, c + 0.15 * s, 1.05 * s, 1.25 * s, 1.1 * s).less(Solid.egg(c, y0 + h * 0.86, c + 1.25 * s, 0.6 * s, 0.8 * s, 0.75 * s));
        Solid face = Solid.ball(c, y0 + h * 0.87, c + 0.35 * s, 0.68 * s);
        // the arms, down and forward to the hands
        Solid arms = (x, y, z) -> {
            double u = Math.abs(x - c), best = 99;
            for (double t = 0; t <= 1.001; t += 0.125) {
                double ax = (1.75 - 1.55 * t) * s, ay = y0 + h * (0.7 - 0.2 * Math.sin(t * 1.9)), az = c + (0.1 + 1.65 * t) * s;
                best = Math.min(best, Math.sqrt(Solid.sq(u - ax) + Solid.sq(y - ay) + Solid.sq(z - az)) - (0.68 - 0.12 * t) * s);
            }
            return best;
        };
        v.fill(robe.or(shoulders).or(hood).or(face).or(arms), STATUE);
        if (ring) v.fill(Solid.ring(c, y0 + h * 0.52 + 1.2 * s, c + 1.9 * s, 1.15 * s, Math.max(0.5, 0.3 * s), 2), METAL);
        return v.settle().trim();
    }

    /** A row of tall columns under a beam, {@code n} of them five blocks apart, along x. */
    static Vox colonnade(int n, int tall) {
        int w = (n - 1) * 5 + 3;
        Vox v = new Vox(w, 3, -1, tall + 4);
        for (int k = 0; k < n; k++) {
            int x = 1 + k * 5;
            v.box(x - 1, -1, 0, x + 1, 0, 2, BASE);
            v.set(x, 1, 1, of(BASE));
            for (int q = 0; q < 4; q++) v.set(x + DX[q], 1, 1 + DZ[q], stair(BASE, q + 2));
            for (int y = 2; y < tall; y++) v.set(x, y, 1, of(COLUMN, PILLAR, 0));
            v.put(x, tall, 1, ORN);
            for (int q = 0; q < 4; q++) v.set(x + DX[q], tall, 1 + DZ[q], stairTop(TRIM, q + 2));
        }
        for (int x = 0; x < w; x++) {
            v.put(x, tall + 1, 1, TRIM);
            v.set(x, tall + 2, 1, of(TRIM, SLAB));
        }
        return v.settle();
    }

    /** The rows from a lane to the floor of what spans it. */
    static int clear(int gap) { return gap > 5 ? 8 : gap > 3 ? 7 : 5; }

    /**
     * What spans a lane from one house to the next, {@code gap} blocks of open air along x and {@code len} of the lane: rooms over an arched passage,
     * {@code storeys} of them, or for none (or less: that many rows higher) an arch that keeps the two walls apart. The first and last blocks lie in
     * the houses' own walls.
     */
    static Vox span(Rand r, int gap, int len, int storeys) {
        int w = gap + 2, d = len + 2, clear = clear(gap), lift = storeys < 0 ? -storeys : 0, y = clear + lift, top = storeys > 0 ? clear + storeys * 5 : y;
        Vox v = new Vox(w, d, 0, top + 5);
        double cx = w / 2.0, cz = d / 2.0, half = gap / 2.0;
        v.box(0, 0, 1, 0, top, len, WALL);
        v.box(w - 1, 0, 1, w - 1, top, len, WALL);
        v.box(1, y - (int) Math.ceil(half) - 1, 1, w - 2, y, len, WALL);
        v.opening(Solid.arch(cx, cz, -1, y - 1 - half * 1.12, half, 0.12, 99, false), len > 1 ? 1 : 0, WALL, 0, 0, 0, w - 1, y, d - 1);
        if (storeys <= 0) {
            for (int z = 1; z <= len; z++) for (int x = 1; x < w - 1; x++) v.set(x, y + 1, z, of(TRIM, SLAB));
            return v.settle();
        }
        Side[] face = {new Side(v, 1, 0, len, w), new Side(v, 3, w - 1, 1, w)};
        for (Side sd : face) {
            sd.wall(1, w - 2, y + 1, top, 1, WALL);
            for (int u = 1; u < w - 1; u++) {
                sd.set(u, y, 1, '-');
                sd.set(u, top, 1, r.chance(0.5) ? 'v' : '-');
            }
            for (int s = 0; s < storeys; s++) {
                int b = y + s * 5;
                if (gap >= 5) sd.piece(r.chance(0.5) ? "window" : "window_square", (w - 5) / 2, b + 1);
                else if (gap >= 3) sd.piece(r.chance(0.5) ? "slit" : "window_low", (w - 3) / 2, b + 1);
                else for (int j = 2; j < 4; j++) sd.set(1 + r.below(gap), b + j, 0, ':');
            }
        }
        if (len > 2) v.box(1, y + 1, 2, w - 2, top - 1, len - 1, 0);
        for (int s = 1; s < storeys; s++) v.box(1, y + s * 5, 2, w - 2, y + s * 5, len - 1, WEB);
        // doors into the houses at either end
        if (len >= 4) for (int x : new int[]{0, w - 1}) for (int s = 0; s < storeys; s++) v.box(x, y + s * 5 + 1, (int) cz, x, y + s * 5 + 3, (int) cz, 0);
        // its roof
        if (r.chance(0.5)) {
            v.box(1, top, 1, w - 2, top, len, WEB);
            for (Side sd : face) for (int u = 1; u < w - 1; u++) sd.set(u, top + 1, 0, '_');
        } else for (int z = 1; z <= len; z++) for (int x = 1; x < w - 1; x++) {
            int up = Math.min(Math.min(z - 1, len - z), 3);
            v.set(x, top + 1 + up, z, z - 1 == len - z ? of(TILE, SLAB) : stair(TILE, z - 1 < len - z ? 1 : 3));
            if (x == 1 || x == w - 2) for (int j = 0; j < up; j++) v.lay(x, top + 1 + j, z, of(WALL));
        }
        return v.settle();
    }
}
