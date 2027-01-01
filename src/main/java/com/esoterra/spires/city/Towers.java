package com.esoterra.spires.city;

import static com.esoterra.spires.city.Part.*;

/** The tall buildings of a skyline, each as it stood when it was new. Row 0 lies flush with the ground. */
final class Towers {
    private Towers() {}

    /** Room left round a tower for what stands out from it. */
    static final int PAD = 4;

    // ================================================================================================ the bell tower

    /**
     * A square tower with clasped corners, a window to each storey and an open belfry under a spire, a dome or a crown of pinnacles.
     *
     * @param s its side, 9 to 15
     * @param tall the rows up to its belfry's floor
     */
    static Vox belfry(Rand r, int s, int tall) {
        int open = s + 2, crown = r.pick(5, 4, 2, 3), top = tall + open + 8 + 2 * s;
        Vox v = new Vox(s + 2 * PAD, s + 2 * PAD, -1, top + 6);
        int a = PAD, b = PAD + s - 1, c = PAD + s / 2;
        v.walls(a, 0, a, b, tall, b, 2, WALL);
        v.box(a, -1, a, b, 0, b, FLOOR);
        // the clasped corners, up to the belfry
        for (int cx : new int[]{a - 1, b - 1}) for (int cz : new int[]{a - 1, b - 1}) v.box(cx, 0, cz, cx + 2, tall, cz + 2, WALL);
        // the foot
        for (int y = 0; y <= 2; y++) Kit.ring(v, a, a, b, b, 1, y, 'B');
        Kit.ring(v, a, a, b, b, 2, 0, 'B');
        Kit.ring(v, a, a, b, b, 2, 1, 'B');
        Kit.ring(v, a, a, b, b, 2, 2, 'A');
        Kit.ring(v, a, a, b, b, 1, 3, 'A');
        for (int cx : new int[]{a - 1, b - 1}) for (int cz : new int[]{a - 1, b - 1}) v.box(cx, 3, cz, cx + 2, 3, cz + 2, WALL);
        Side[] sides = Side.round(v, a, a, b, b);
        // storeys, each with its course and its window; more open the higher
        int n = Math.max(2, Math.round((tall - 8) / 11f)), step = (tall - 8) / n, room = s - 4;
        for (int k = 0; k <= n; k++) {
            int y = 8 + k * step;
            if (k < n) {
                Kit.ring(v, a, a, b, b, 1, y, 'v');
                Kit.ring(v, a, a, b, b, 1, y + 1, '_');
                for (int cx : new int[]{a - 1, b - 1}) for (int cz : new int[]{a - 1, b - 1}) {
                    Kit.ring(v, cx, cz, cx + 2, cz + 2, 1, y, 'v');
                    Kit.ring(v, cx, cz, cx + 2, cz + 2, 1, y + 1, '_');
                    v.box(cx, y, cz, cx + 2, y + 1, cz + 2, WALL);
                }
                v.box(a + 2, y, a + 2, b - 2, y + 1, b - 2, 0);
                Kit.sockets(v, a + 2, a + 2, b - 2, b - 2, y, (k & 1) == 0);
            }
            if (k == n) break;
            String w = room >= 7 ? (k == 0 ? "slit" : k * 2 < n ? "window_tall" : step >= 12 ? "twin_ring" : "twin") : k == 0 ? "slit" : step >= 10 ? "window_tall" : "window";
            Pieces.Face f = Pieces.face(w);
            for (Side sd : sides) sd.piece(f, (s - f.w()) / 2, y + 2 + Math.max(0, (step - 2 - f.h()) / 2));
        }
        // the way in
        Pieces.Face door = Pieces.face("door_tall");
        sides[1].piece(door, (s - door.w()) / 2, 1);
        Kit.winding(v, a + 2, a + 2, b - 2, b - 2, 1, tall, r.below(4));
        // the belfry's floor, and its open arches
        int y0 = tall + 1;
        heavyCourse(v, a, b, tall - 2);
        v.walls(a, y0, a, b, y0 + open, b, 2, WALL);
        for (int cx : new int[]{a, b - 1}) for (int cz : new int[]{a, b - 1}) v.box(cx, y0, cz, cx + 1, y0 + open, cz + 1, TRIM);
        double mid = c + 0.5;
        int lights = room >= 9 ? 3 : room >= 7 ? 2 : 1;
        double half = lights == 1 ? room / 2.0 : (room - (lights - 1)) / 2.0 / lights;
        for (int q = 0; q < 2; q++) for (int k = 0; k < lights; k++) {
            double off = (k - (lights - 1) / 2.0) * (2 * half + 1);
            Solid o = q == 0 ? Solid.arch(mid, mid + off, y0 + 1, y0 + open - 2 - half, half, 0.15, 40, true) : Solid.arch(mid + off, mid, y0 + 1, y0 + open - 2 - half, half, 0.15, 40, false);
            v.opening(o, 1.0, WALL, a - 1, y0, a - 1, b + 1, y0 + open, b + 1);
        }
        for (Side sd : sides) for (int u = 2; u < s - 2; u++) if (sd.get(u, y0 + 1, 0) == 0) {
            sd.set(u, y0, 0, 'T');
            sd.set(u, y0 + 1, 0, 'i');
        }
        // a light hangs in the middle of it from two crossed ties, for those who came home late; in some it burns yet
        for (int k = a + 2; k <= b - 2; k++) {
            v.set(k, y0 + open - 1, c, of(METAL, SLAB_TOP));
            v.set(c, y0 + open - 1, k, of(METAL, SLAB_TOP));
        }
        int hung = y0 + open / 2;
        for (int y = hung + 1; y < y0 + open - 1; y++) v.set(c, y, c, of(METAL, POST, 0));
        Kit.light(v, c, hung, c, true, r.chance(0.6));
        int y1 = y0 + open + 1;
        y1 += Kit.cornice(v, a, a, b, b, y1 - 1, true) - 1;
        v.box(a, y1 - 2, a, b, y1 - 1, b, TRIM);
        for (int cx : new int[]{a, b}) for (int cz : new int[]{a, b}) Kit.pinnacle(v, cx, y1, cz, crown >= 2 ? 4 : 2);
        switch (crown) {
            case 0 -> {
                Kit.spire(v, mid, y1, mid, s / 2.0 - 0.6, s * 1.9, false, ROOF, RIB);
                Kit.finial(v, c, (int) (y1 + s * 1.9) - 1, c, 4);
            }
            case 1 -> {
                double rr = s / 2.0 - 0.8;
                Kit.shell(v, mid, mid, y1, y1 + 4, rr, rr, 1.4, false, TRIM);
                for (int k = 0; k < 8; k++) v.cut(Solid.port(mid, mid, k * Math.PI / 4, rr - 2, rr + 2, y1 + 1, y1 + 2, 0.6, 0));
                Kit.mould(v, mid, mid, y1 + 4, rr, false, TRIM, 1);
                Kit.dome(v, mid, y1 + 4.5, mid, rr, 1.25, 1.3, 8, 0.2, ROOF, RIB);
                Kit.finial(v, c, (int) (y1 + 4.5 + rr * 1.36), c, 4);
            }
            case 2 -> Kit.parapet(v, a, a, b, b, y1, "posts");
            default -> {
                // an upright ring of bronze on a stepped foot
                for (int k = 0; k < 3; k++) v.box(a + 1 + k, y1 + k, a + 1 + k, b - 1 - k, y1 + k, b - 1 - k, TRIM);
                double q = s * 0.42 + 0.6;
                v.fill(Solid.ring(mid, y1 + 2.6 + q, mid, q, 0.8, r.below(2) * 2), METAL);
            }
        }
        return v.settle().trim();
    }

    /** A deep cornice that runs round the clasped corners too. */
    private static void heavyCourse(Vox v, int a, int b, int y) {
        for (int cx : new int[]{a - 1, b - 1}) for (int cz : new int[]{a - 1, b - 1}) {
            Kit.ring(v, cx, cz, cx + 2, cz + 2, 1, y, 'v');
            Kit.ring(v, cx, cz, cx + 2, cz + 2, 1, y + 1, 'T');
            v.box(cx, y, cz, cx + 2, y + 2, cz + 2, WALL);
        }
        Kit.ring(v, a, a, b, b, 1, y, 'v');
        Kit.ring(v, a, a, b, b, 1, y + 1, 'T');
        for (int cx : new int[]{a - 1, b - 1}) for (int cz : new int[]{a - 1, b - 1}) v.box(cx, y, cz, cx + 2, y + 2, cz + 2, WALL);
        Kit.ring(v, a, a, b, b, 1, y + 2, 'T');
        Kit.ring(v, a, a, b, b, 2, y + 2, '_');
        v.box(a + 2, y, a + 2, b - 2, y + 2, b - 2, 0);
    }

    // ================================================================================================ the eight-sided tower

    /**
     * An eight-sided tower in tiers, each narrower than the one under it and more open, with a walk round every shoulder and a lantern on top.
     *
     * @param r0 from its middle to its flats at the foot, 7 to 13
     * @param tall the rows up to the lantern
     */
    static Vox tiers(Rand r, double r0, int tall) {
        int pad = (int) Math.ceil(r0) + PAD, size = 2 * pad + 1, top = tall + (int) (r0 * 3.2) + 8;
        Vox v = new Vox(size, size, -1, top);
        double c = pad + 0.5;
        int n = tall > 70 ? 4 : 3;
        double[] share = n == 4 ? new double[]{0.36, 0.28, 0.21, 0.15} : new double[]{0.44, 0.33, 0.23};
        double rr = r0, y = 0;
        Kit.shell(v, c, c, -1, 1, r0 + 1.6, r0 + 1.6, 99, false, FLOOR);
        for (int k = 0; k < n; k++) {
            double h = Math.round(tall * share[k]), y1 = y + h, t = k == 0 ? 2.6 : 2;
            Kit.shell(v, c, c, y, y1, rr, rr - 0.25, t, false, WALL);
            if (k == 0) {
                // the foot, and ribs up the corners
                Kit.mould(v, c, c, 0, r0, false, BASE, 5, 5, 4, 4, 4, 3, 2, 1);
            }
            ribs(v, c, y, y1 - 1.5, rr, k == 0 ? 1.0 : 0.7);
            // openings: tall and few low down, an arcade higher up
            int rows = Math.max(1, (int) Math.round(h / (k == 0 ? 15 : 13)));
            double each = (h - 4) / rows;
            for (int j = 0; j < rows; j++) {
                double a = y + 2 + j * each, half = Math.max(0.9, rr * (k == 0 ? 0.16 : k == n - 1 ? 0.24 : 0.2));
                for (int q = 0; q < 8; q++) {
                    if (k == 0 && j == 0 && (q & 1) == 1) continue;
                    double sill = k == 0 && j == 0 ? 0 : a + 1.5, spring = a + each - 3 - half * 1.4;
                    if (spring < sill + 2) spring = sill + 2;
                    Solid o = Solid.port(c, c, q * Math.PI / 4, rr - 4, rr + 3, sill, spring, half, 0.35);
                    v.opening(o, 0.95, WALL, 0, (int) sill, 0, size - 1, (int) (y1 + 1), size - 1);
                }
                if (j > 0) Kit.mould(v, c, c, a, rr, false, TRIM, 1, 1);
            }
            // the shoulder: a cornice, a walk behind a parapet
            Kit.mould(v, c, c, y1 - 2, rr - 0.25, false, TRIM, 1, 2, 3, 3);
            Kit.shell(v, c, c, y1 - 0.5, y1, rr + 1.2, rr + 1.2, k == n - 1 ? 99 : 5, false, FLOOR);
            if (k < n - 1) balustrade(v, c, (int) y1, rr + 1.2);
            y = y1;
            rr -= k == 0 ? 2 : 1.5;
        }
        lantern(v, c, (int) y, rr + 1.2, r.chance(0.3), r.chance(0.6));
        steps(v, c, tall, r0);
        return v.settle().trim();
    }

    /** Ribs up the eight corners of a tower. */
    private static void ribs(Vox v, double c, double y0, double y1, double r, double out) {
        double cr = r / Math.cos(Math.PI / 8);
        for (int k = 0; k < 8; k++) {
            // whole blocks, two of them where the rib is a strong one, the same at every corner
            double a = (k + 0.5) * Math.PI / 4, q = cr + (out > 0.8 ? 0.35 : -0.15);
            int x = (int) Math.floor(c + Math.cos(a) * q), z = (int) Math.floor(c + Math.sin(a) * q);
            int sx = Math.cos(a) > 0 ? -1 : 1, sz = Math.sin(a) > 0 ? -1 : 1;
            for (int y = (int) y0; y <= y1; y++) {
                v.put(x, y, z, TRIM);
                if (out > 0.8) {
                    if (Math.abs(Math.cos(a)) > Math.abs(Math.sin(a))) v.put(x + sx, y, z, TRIM);
                    else v.put(x, y, z + sz, TRIM);
                }
            }
        }
    }

    /** Posts and a rail round an eight-sided walk. */
    static void balustrade(Vox v, double c, int y, double r) {
        int b = (int) Math.ceil(r) + 1;
        for (int x = (int) c - b; x <= c + b; x++)
            for (int z = (int) c - b; z <= c + b; z++) {
                double o = Solid.oct(x + 0.5 - c, z + 0.5 - c);
                if (o >= r - 0.15 || o < r - 1.15) continue;
                boolean post = Math.abs(Math.abs(x + 0.5 - c) - Math.abs(z + 0.5 - c)) < 0.6 || x + 0.5 == c || z + 0.5 == c;
                v.lay(x, y, z, post ? of(TRIM) : of(TRIM, POST, 0));
                if (post) v.lay(x, y + 1, z, of(TRIM, SLAB));
            }
    }

    /** A ring of columns under a small dome or spire, and a light among them. */
    static void lantern(Vox v, double c, int y, double r, boolean spire, boolean burns) {
        int tall = (int) Math.round(r * 1.5) + 2;
        double cr = r - 0.8;
        for (int k = 0; k < 8; k++) {
            double a = (k + 0.5) * Math.PI / 4;
            int x = (int) Math.floor(c + Math.cos(a) * cr), z = (int) Math.floor(c + Math.sin(a) * cr);
            v.put(x, y, z, BASE);
            for (int j = 1; j < tall; j++) v.set(x, y + j, z, of(COLUMN, PILLAR, 0));
        }
        Kit.shell(v, c, c, y + tall, y + tall + 1, r, r, 1.7, false, TRIM);
        Kit.mould(v, c, c, y + tall + 1, r, false, TRIM, 1);
        if (spire) {
            Kit.spire(v, c, y + tall + 1.5, c, r - 0.3, r * 3.2, false, ROOF, RIB);
            Kit.finial(v, (int) c, (int) (y + tall + 1.5 + r * 3.2) - 1, (int) c, 4);
        } else {
            Kit.dome(v, c, y + tall + 1.5, c, r - 0.2, 1.1, 1.3, 8, 0.15, ROOF, RIB);
            Kit.finial(v, (int) c, (int) (y + tall + 1.5 + r * 1.2), (int) c, 4);
        }
        // the light it was built for: on a foot in the middle, or hung from the roof where there is no floor
        int m = (int) c, up = y + Math.max(2, tall / 2 - 1);
        if (v.get(m, y - 1, m) != 0) for (int j = y; j < up; j++) v.set(m, j, m, j == y ? of(BASE) : of(METAL, POST, 0));
        else for (int j = up + 1; j < v.h && v.get(m, j, m) == 0; j++) v.set(m, j, m, of(METAL, POST, 0));
        Kit.light(v, m, up, m, r > 3.4, burns);
    }

    /** Steps that wind up the inside of a round or eight-sided shaft, half a block at a time, {@code r0} narrowing as the tiers do. */
    private static void steps(Vox v, double c, int tall, double r0) {
        double rr = Math.max(2.4, r0 - 4.6), pitch = Math.max(7, rr * 2.3);
        double a = 0;
        double len = 2 * Math.PI * (rr - 0.6), da = 0.5 / Math.max(6, len) * Math.PI;
        for (double y = 1; y < tall - 1; y += pitch * da / (2 * Math.PI)) {
            for (double q = rr - 1.4; q <= rr + 0.9; q += 0.5) {
                int x = (int) Math.floor(c + Math.cos(a) * q), z = (int) Math.floor(c + Math.sin(a) * q), yy = (int) Math.floor(y);
                if (v.get(x, yy, z) == 0 && Part.part(v.get(x, yy - 1, z)) != FLOOR) v.set(x, yy, z, of(WALL, y - yy < 0.5 ? SLAB : FULL));
            }
            a += da;
        }
    }

    // ================================================================================================ the ramp tower

    /** A round tower that narrows as it climbs, a ramp winding round its outside from its foot to an open room of columns. */
    static Vox ramp(Rand r, double r0, int tall) {
        int pad = (int) Math.ceil(r0) + PAD + 2, size = 2 * pad + 1;
        double c = pad + 0.5, r1 = r0 * 0.52, w = 2.3;
        Vox v = new Vox(size, size, -1, tall + (int) (r1 * 3) + 14);
        int dir = r.chance(0.5) ? 1 : -1;
        double turns = Math.max(2.5, tall / 15.0);
        Kit.shell(v, c, c, 0, tall, r0, r1, 2.2, true, WALL);
        Kit.shell(v, c, c, -1, 1, r0 + w + 1, r0 + w + 1, 99, true, FLOOR);
        // the ramp: a shelf that rises evenly, thick at its root
        Solid shelf = (x, y, z) -> {
            double dx = x - c, dz = z - c, q = Math.hypot(dx, dz), a = Math.atan2(dz, dx) / 6.283185307179586 * dir;
            double level = y / tall * turns - a, f = level - Math.floor(level), under = (1 - f) * tall / turns;
            // f runs from the shelf below (0) to the shelf above (1)
            double wall = r0 + (r1 - r0) * Math.max(0, Math.min(1, y / tall)), out = q - wall;
            double thick = 1.6 + Math.max(0, w - out) * 0.5;
            if (y > tall - 1 || y < 0) return 1;
            return Math.max(Math.max(out - w, under - thick), wall - 1 - q);
        };
        v.fill(shelf, TRIM);
        // a kerb along the ramp's edge
        Solid kerb = (x, y, z) -> {
            double dx = x - c, dz = z - c, q = Math.hypot(dx, dz), a = Math.atan2(dz, dx) / 6.283185307179586 * dir;
            double level = y / tall * turns - a, rise = (level - Math.floor(level)) * tall / turns;
            double out = q - (r0 + (r1 - r0) * Math.max(0, Math.min(1, y / tall)));
            if (y > tall - 2 || y < 1) return 1;
            return Math.max(Math.max(w - 1 - out, out - w), rise - 1);
        };
        v.fill(kerb, TRIM);
        // slits that follow the ramp
        for (int k = 1; k < turns * 5; k++) {
            double y = (k + 0.2) * tall / (turns * 5), a = (y / tall * turns) * 2 * Math.PI * dir, q = r0 + (r1 - r0) * y / tall;
            if (y > tall - 8) break;
            v.cut(Solid.port(c, c, a, q - 3.5, q + 0.8, y + 1, y + 3.4, 0.6, 0.2));
        }
        v.opening(Solid.port(c, c, 0.35 * dir, r0 - 4, r0 + w + 2, 0, 3, 1.4, 0.2), 1, WALL, 0, 0, 0, size - 1, 7, size - 1);
        Kit.mould(v, c, c, tall - 1.5, r1, true, TRIM, 2, 3, 4);
        Kit.shell(v, c, c, tall - 0.5, tall, r1 + 2, r1 + 2, 99, true, FLOOR);
        lantern(v, c, tall, r1 + 1.4, r.chance(0.5), r.chance(0.6));
        return v.settle().trim();
    }

    // ================================================================================================ the garden tower

    /** A stepped tower whose every shoulder was a garden: broad below, five or six terraces, a pavilion on top. */
    static Vox terraces(Rand r, int s, int tall) {
        int pad = PAD, size = s + 2 * pad;
        Vox v = new Vox(size, size, -1, tall + 20);
        int n = Math.max(3, Math.min(6, (s - 9) / 4 + 1)), y = 0;
        v.box(pad, -1, pad, pad + s - 1, 0, pad + s - 1, FLOOR);
        for (int k = 0; k < n; k++) {
            int a = pad + 2 * k, b = pad + s - 1 - 2 * k, h = Math.round(tall * (0.34f - 0.34f * k / n) / (0.5f * (n + 1) * 0.34f)), side = b - a + 1;
            h = Math.max(7, h);
            // every tier's walls go down to the ground, as those of a real one must
            v.walls(a, 0, a, b, y + h, b, 2, k == 0 ? WALL : CORE);
            v.walls(a, y + (k == 0 ? 0 : 1), a, b, y + h, b, 2, WALL);
            if (k > 0) for (int q = 0; q < 2; q++) v.opening(Solid.arch(pad + s / 2.0, pad + s / 2.0, 0, 4, 2.5, 0.2, 60, q == 0), 0, CORE, a, 1, a, b, Math.min(y, 9), b);
            if (k == 0) for (int j = 1; j <= 3; j++) Kit.ring(v, a, a, b, b, 1, j, j == 3 ? 'A' : 'B');
            Side[] sides = Side.round(v, a, a, b, b);
            // piers between the bays, and windows between the piers
            String win = h >= 13 ? "twin_ring" : h >= 9 ? "twin" : h >= 8 ? "window" : "window_square";
            Pieces.Face f = Pieces.face(win);
            for (Side sd : sides) {
                int[] at = Side.spread(2, side - 3, f.w(), f.w() >= 7 ? 2 : 3);
                for (int u : at) if (k > 0 || h < 12) sd.piece(f, u, y + 1 + (h - f.h()) / 2);
                if (k == 0 && h >= 12) for (int u : Side.spread(2, side - 3, 7, 2)) {
                    sd.piece("arch5", u, y + 1);
                }
                for (int u = 0; u <= side - 2; u += Math.max(4, side - 2)) sd.pier(u, 2, y + 1, y + h - 1, WALL);
            }
            Kit.cornice(v, a, a, b, b, y + h - 1, false);
            // the garden: soil behind a parapet, water stairs down one side
            v.box(a, y + h, a, b, y + h, b, TRIM);
            if (k < n - 1) {
                v.box(a + 1, y + h, a + 1, b - 1, y + h, b - 1, SOIL);
                v.box(a + 2, y + h, a + 2, b - 2, y + h, b - 2, FLOOR);
                Kit.parapet(v, a, a, b, b, y + h + 1, "posts");
            }
            y += h;
        }
        int a = pad + 2 * n - 1, b = pad + s - 2 * n, c = pad + s / 2;
        lantern(v, c + 0.5, y + 1, Math.max(2.6, (b - a) / 2.0 - 0.2), false, r.chance(0.6));
        Side.round(v, pad, pad, pad + s - 1, pad + s - 1)[1].piece("door_tall", (s - 5) / 2, 1);
        return v.settle().trim();
    }

    // ================================================================================================ the gate tower

    /** Two slender shafts joined low down and again near their heads, the sky between them. */
    static Vox twins(Rand r, int tall) {
        int s = 9, gap = 9, w = 2 * s + gap + 2 * PAD, d = s + 2 * PAD;
        Vox v = new Vox(w, d, -1, tall + 34);
        int a = PAD, b = PAD + s - 1;
        int second = tall - r.between(4, 9);
        for (int k = 0; k < 2; k++) {
            int x0 = a + k * (s + gap), h = k == 0 ? tall : second;
            v.walls(x0, 0, a, x0 + s - 1, h, b, 2, WALL);
            v.box(x0, -1, a, x0 + s - 1, 0, b, FLOOR);
            for (int j = 0; j <= 4; j++) Kit.ring(v, x0, a, x0 + s - 1, b, 1, j, j == 4 ? 'A' : 'B');
            Side[] sides = Side.round(v, x0, a, x0 + s - 1, b);
            for (int y = 14; y < h - 12; y += 12) {
                Kit.cornice(v, x0, a, x0 + s - 1, b, y, false);
                for (Side sd : sides) sd.piece("window_tall", 2, y + 3);
                Kit.sockets(v, x0 + 2, a + 2, x0 + s - 3, b - 2, y, (y / 12 & 1) == 0);
            }
            for (Side sd : sides) {
                sd.pier(0, 1, 5, h - 2, WALL);
                sd.pier(s - 1, 1, 5, h - 2, WALL);
                sd.piece("twin", 1, h - 9);
            }
            sides[1].piece("door_tall", 2, 1);
            Kit.winding(v, x0 + 2, a + 2, x0 + s - 3, b - 2, 1, h - 2, k * 2);
            int y1 = h + Kit.cornice(v, x0, a, x0 + s - 1, b, h, true);
            v.box(x0, h, a, x0 + s - 1, h + 2, b, TRIM);
            double cx = x0 + s / 2.0, cz = a + s / 2.0;
            Kit.shell(v, cx, cz, y1, y1 + 3, 3.9, 3.9, 1.4, false, TRIM);
            if (k == 0) {
                Kit.spire(v, cx, y1 + 3, cz, 4.3, 17, false, ROOF, RIB);
                Kit.finial(v, x0 + s / 2, y1 + 19, a + s / 2, 4);
            } else {
                Kit.dome(v, cx, y1 + 3, cz, 4.3, 1.25, 1.3, 8, 0.2, ROOF, RIB);
                Kit.finial(v, x0 + s / 2, y1 + 9, a + s / 2, 4);
            }
        }
        // the bridges: a deep one over the way through, a light one high up
        int x0 = a + s, x1 = x0 + gap - 1;
        double mx = (x0 + x1 + 1) / 2.0, mz = a + s / 2.0;
        v.box(x0, 1, a + 1, x1, 22, b - 1, WALL);
        v.opening(Solid.arch(mx, mz, 0, 11, gap / 2.0 - 0.2, 0.35, 20, false), 1.2, WALL, x0, 0, a, x1, 22, b);
        for (int z : new int[]{a + 1, b - 1}) for (int x = x0; x <= x1; x++) {
            v.set(x, 20, z + (z == a + 1 ? -1 : 1), z == a + 1 ? stairTop(TRIM, 1) : stairTop(TRIM, 3));
            v.set(x, 21, z + (z == a + 1 ? -1 : 1), of(TRIM, SLAB));
            v.set(x, 23, z, (x - x0 & 1) == 0 ? of(TRIM) : of(TRIM, POST, 0));
        }
        int hi = Math.min(second, tall) - 20;
        v.box(x0, hi, a + 2, x1, hi + 6, b - 2, WALL);
        v.opening(Solid.arch(mx, mz, hi - 5, hi, gap / 2.0 - 0.2, 0.2, 20, false), 1, WALL, x0, hi - 6, a, x1, hi + 6, b);
        for (int z : new int[]{a + 2, b - 2}) for (int x = x0; x <= x1; x++) v.set(x, hi + 7, z, (x - x0) % 3 == 1 ? of(TRIM) : of(TRIM, POST, 0));
        return v.settle().trim();
    }

    // ================================================================================================ the needle

    /** A tall plain needle on a stepped foot, cut with signs, its point bronze. */
    static Vox needle(Rand r, int s, int tall) {
        int pad = 5, size = s + 2 * pad;
        Vox v = new Vox(size, size, -1, tall + 8);
        double c = size / 2.0, h = s / 2.0;
        for (int k = 0; k < 4; k++) v.box(1 + k, k == 0 ? -1 : k, 1 + k, size - 2 - k, k, size - 2 - k, BASE);
        for (int k = 0; k < 4; k++) Kit.ring(v, 1 + k, 1 + k, size - 2 - k, size - 2 - k, 0, k, k == 0 ? '=' : 'A');
        v.box(pad - 1, 4, pad - 1, pad + s, 7, pad + s, TRIM);
        Kit.ring(v, pad - 1, pad - 1, pad + s, pad + s, 1, 7, '-');
        Solid body = (x, y, z) -> Math.max(Math.max(Math.abs(x - c), Math.abs(z - c)) - (h - (h * 0.34) * (y - 8) / (tall - 8)), Math.max(8 - y, y - tall));
        v.fill(body, WALL);
        Solid point = (x, y, z) -> Math.max(Math.max(Math.abs(x - c), Math.abs(z - c)) - (h * 0.66) * (1 - (y - tall) / (h * 2.4)), tall - y);
        v.fill(point, METAL, 0, tall, 0, size - 1, tall + 8, size - 1);
        for (int y = 12; y < tall - 6; y += 7) for (Side sd : Side.round(v, pad, pad, pad + s - 1, pad + s - 1)) {
            for (int o = 0; o > -3; o--) if (Part.stone(sd.get(s / 2, y, o))) {
                sd.set(s / 2, y, o, r.chance(0.7) ? 'G' : 'O');
                break;
            }
        }
        return v.settle().trim();
    }
}
