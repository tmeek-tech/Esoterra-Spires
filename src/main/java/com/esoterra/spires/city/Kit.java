package com.esoterra.spires.city;

import static com.esoterra.spires.city.Part.*;

/** What builders of every kind of building share: courses that run round a corner, mouldings, domes, stairs, vaults. */
final class Kit {
    private Kit() {}

    // ------------------------------------------------------------------------------------------------ square buildings

    /** A course round a box, {@code out} blocks out from it: {@code letter} drawn for a wall that faces the street, mitred at the corners. */
    static void ring(Vox v, int x0, int z0, int x1, int z1, int out, int y, char letter) { ring(v, x0, z0, x1, z1, out, y, Pieces.letter(letter)); }

    static void ring(Vox v, int x0, int z0, int x1, int z1, int out, int y, int south) {
        int e = turn(turn(turn(south))), s = south, w = turn(south), n = turn(turn(south));
        x0 -= out;
        z0 -= out;
        x1 += out;
        z1 += out;
        for (int x = x0 + 1; x < x1; x++) {
            v.set(x, y, z0, n);
            v.set(x, y, z1, s);
        }
        for (int z = z0 + 1; z < z1; z++) {
            v.set(x0, y, z, w);
            v.set(x1, y, z, e);
        }
        v.set(x0, y, z0, mitre(n, w));
        v.set(x1, y, z0, mitre(n, e));
        v.set(x0, y, z1, mitre(s, w));
        v.set(x1, y, z1, mitre(s, e));
    }

    /** Where two courses meet at a corner: what both of them fill. */
    static int mitre(int a, int b) { return kind(a) == OCT ? a & ~255 | a & b & 255 : a; }

    /** A cornice of two courses, or three when {@code heavy}, round a box, its foot at {@code y}. */
    static int cornice(Vox v, int x0, int z0, int x1, int z1, int y, boolean heavy) {
        if (heavy) {
            dentils(v, x0, z0, x1, z1, y);
            ring(v, x0, z0, x1, z1, 1, y + 1, 'T');
            ring(v, x0, z0, x1, z1, 2, y + 1, '-');
            ring(v, x0, z0, x1, z1, 1, y + 2, '_');
            ring(v, x0, z0, x1, z1, 2, y + 2, '_');
            return 3;
        }
        ring(v, x0, z0, x1, z1, 1, y, 'v');
        ring(v, x0, z0, x1, z1, 1, y + 1, '_');
        return 2;
    }

    /** Brackets under a cornice, every other block, the same from either end of each side. */
    static void dentils(Vox v, int x0, int z0, int x1, int z1, int y) {
        for (Side s : Side.round(v, x0, z0, x1, z1)) for (int u = 0; u < s.len; u++) s.set(u, y, 1, (u & 1) == 0 ? 'v' : '-');
    }

    /** A low wall round the top of a box, on its outer edge. */
    static void parapet(Vox v, int x0, int z0, int x1, int z1, int y, String kind) {
        for (Side s : Side.round(v, x0, z0, x1, z1)) {
            for (int u = 0; u < s.len; u++) {
                boolean end = u == 0 || u == s.len - 1;
                int k = Math.min(u, s.len - 1 - u);
                switch (kind) {
                    case "posts" -> {
                        s.set(u, y, 0, end || k % 4 == 0 ? 'T' : 'i');
                        s.set(u, y + 1, 0, end ? 'T' : '_');
                        if (end) s.set(u, y + 2, 0, '_');
                    }
                    case "crenels" -> {
                        s.set(u, y, 0, '#');
                        if (end || (k & 1) == 0) s.set(u, y + 1, 0, '#');
                        if (end) s.set(u, y + 2, 0, ',');
                    }
                    default -> s.set(u, y, 0, end ? 'T' : '_');
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ round and eight-sided buildings

    /** A hollow eight-sided (or round) body, {@code t} thick, that narrows from r0 to r1. */
    static void shell(Vox v, double cx, double cz, double y0, double y1, double r0, double r1, double t, boolean round, int part) {
        int b = (int) Math.ceil(Math.max(r0, r1)) + 1, x0 = (int) cx - b, x1 = (int) cx + b, z0 = (int) cz - b, z1 = (int) cz + b;
        Solid out = round ? Solid.cone(cx, cz, y0, y1, r0, r1) : Solid.octagon(cx, cz, y0, y1, r0, r1);
        Solid s = t >= Math.max(r0, r1) ? out : out.less(round ? Solid.cone(cx, cz, y0 - 1, y1 + 1, r0 - t, r1 - t) : Solid.octagon(cx, cz, y0 - 1, y1 + 1, r0 - t, r1 - t));
        v.fill(s, part, x0, (int) Math.floor(y0), z0, x1, (int) Math.ceil(y1), z1);
    }

    /** A moulding round such a body: half-rows from the foot up, each {@code step} half-blocks out from r. */
    static void mould(Vox v, double cx, double cz, double y, double r, boolean round, int part, int... step) {
        for (int k = 0; k < step.length; k++) shell(v, cx, cz, y + 0.5 * k, y + 0.5 * k + 0.5, r + 0.5 * step[k], r + 0.5 * step[k], 1.5 + 0.5 * step[k], round, part);
    }

    /**
     * A dome: {@code r} its radius, {@code tall} how high it rises for its radius, {@code t} thick, with {@code ribs} ribs that stand out by half a
     * block. {@code point} draws it up to a point.
     */
    static void dome(Vox v, double cx, double y, double cz, double r, double tall, double t, int ribs, double point, int skin, int rib) {
        double ry = r * tall;
        Solid whole = domeShape(cx, y, cz, r, ry, point), inner = domeShape(cx, y, cz, r - t, ry - t, point);
        int b = (int) Math.ceil(r) + 1, top = (int) Math.ceil(y + ry * (1 + point * 0.4)) + 1;
        v.fill(whole.less(inner), skin, (int) cx - b, (int) y, (int) cz - b, (int) cx + b, top, (int) cz + b);
        if (ribs <= 0 || r < 5.5) return;
        Solid out = domeShape(cx, y, cz, r + 0.6, ry + 0.6, point);
        double w = r > 12 ? 0.85 : 0.5;
        Solid fins = (px, py, pz) -> {
            double dx = px - cx, dz = pz - cz, a = Math.atan2(dz, dx) * ribs / 6.283185307179586, f = a - Math.rint(a);
            double off = Math.abs(Math.sin(f * 6.283185307179586 / ribs)) * Math.hypot(dx, dz);
            return Math.max(off - w, Math.max(out.at(px, py, pz), -inner.at(px, py, pz)));
        };
        v.fill(fins, rib, (int) cx - b, (int) y, (int) cz - b, (int) cx + b, top, (int) cz + b);
        v.dress(fins.grow(0.1), skin, rib, (int) cx - b, (int) y, (int) cz - b, (int) cx + b, top, (int) cz + b);
    }

    /** The body under a dome. A pointed one is the part two wider balls share. */
    static Solid domeShape(double cx, double y0, double cz, double r, double ry, double point) {
        double shift = r * point, R = r + shift, k = ry / r;
        return (x, y, z) -> {
            if (y < y0) return y0 - y;
            double h = Math.hypot(x - cx, z - cz) + shift;
            return Math.sqrt(h * h + (y - y0) * (y - y0) / (k * k)) - R;
        };
    }

    /** A spire of eight sides (or round), from r to nothing over {@code h} rows, its foot flared out a little. */
    static void spire(Vox v, double cx, double y, double cz, double r, double h, boolean round, int skin, int rib) {
        Solid s = (px, py, pz) -> {
            double t = (py - y) / h;
            if (t < 0) return -t * h;
            double rr = r * (1 - t) + 0.9 * Math.exp(-(py - y) / 1.6) - 0.1;
            return (round ? Math.hypot(px - cx, pz - cz) : Solid.oct(px - cx, pz - cz)) - rr;
        };
        int b = (int) Math.ceil(r) + 2;
        v.fill(s, skin, (int) cx - b, (int) y, (int) cz - b, (int) cx + b, (int) (y + h) + 1, (int) cz + b);
        // hollow, as a real one is, so that a broken one shows its shell
        Solid in = (px, py, pz) -> s.at(px, py, pz) + 1.6;
        v.cut(in, (int) cx - b, (int) y, (int) cz - b, (int) cx + b, (int) (y + h - 3), (int) cz + b);
        if (rib == skin || r < 7.5) return;
        Solid edge = (px, py, pz) -> {
            double a = Math.atan2(pz - cz, px - cx) / 0.7853981633974483 - 0.5, f = a - Math.rint(a);
            return Math.max(Math.abs(f) * 0.785 * Math.hypot(px - cx, pz - cz) - 0.6, s.at(px, py, pz) - 0.3);
        };
        v.dress(edge, skin, rib, (int) cx - b, (int) y, (int) cz - b, (int) cx + b, (int) (y + h) + 1, (int) cz + b);
    }

    /** A thin bronze needle on the top of a thing: posts, with a ball low on it. */
    static void finial(Vox v, int x, int y, int z, int tall) {
        for (int k = 0; k < tall; k++) v.set(x, y + k, z, k == 1 && tall > 2 ? of(METAL) : of(METAL, POST, 0));
    }

    /** A pinnacle: a post of stone with a pointed cap, one block thick. */
    static void pinnacle(Vox v, int x, int y, int z, int tall) {
        for (int k = 0; k < tall; k++) v.put(x, y + k, z, TRIM);
        v.set(x, y + tall, z, of(TRIM, POST, 0));
        v.set(x, y + tall + 1, z, of(TRIM, POST, 0));
    }

    // ------------------------------------------------------------------------------------------------ inside

    /** The sockets the floor beams once sat in: a row of holes along the inner face of a box's walls, on two opposite sides. */
    static void sockets(Vox v, int x0, int z0, int x1, int z1, int y, boolean alongX) {
        if (alongX) for (int x = x0 + 1; x < x1; x += 2) {
            v.clear(x, y, z0 - 1);
            v.clear(x, y, z1 + 1);
        }
        else for (int z = z0 + 1; z < z1; z += 2) {
            v.clear(x0 - 1, y, z);
            v.clear(x1 + 1, y, z);
        }
    }

    /** Stone steps that climb round the inside of a square shaft from row {@code y0} to {@code y1}, its room from (x0, z0) to (x1, z1). */
    static void winding(Vox v, int x0, int z0, int x1, int z1, int y0, int y1, int start) {
        int n = x1 - x0, y = y0, side = start & 3;
        // the corner the climb starts from, and the way along each wall
        int[][] c = {{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}};
        int[] way = {0, 1, 2, 3};
        for (int guard = 0; guard < 400 && y <= y1; guard++) {
            int cx = c[side][0], cz = c[side][1], dir = way[side];
            v.set(cx, y - 1, cz, of(WALL, SLAB_TOP));
            for (int k = 1; k < n && y <= y1; k++, y++) {
                int x = cx + DX[dir] * k, z = cz + DZ[dir] * k;
                v.set(x, y, z, stair(WALL, dir));
                v.set(x, y - 1, z, stairTop(WALL, dir + 2));
            }
            side = side + 1 & 3;
        }
    }

    /** A light in the open head of a tower: one stone, or a round of them where there is room. In many it went out long ago. */
    static void light(Vox v, int x, int y, int z, boolean big, boolean burns) {
        int c = burns ? of(LAMP) : worn(of(LAMP), CRACKED), r = big ? 1 : 0;
        for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) for (int k = -r; k <= r; k++) if (Math.abs(i) + Math.abs(j) + Math.abs(k) < 3) v.set(x + i, y + j, z + k, c);
    }

    /** A barrel vault over a long room, its span across z (or across x), {@code t} thick. */
    static void vault(Vox v, int x0, int z0, int x1, int z1, int y, boolean alongX, double t, int part) {
        double mid = alongX ? (z0 + z1 + 1) / 2.0 : (x0 + x1 + 1) / 2.0, r = alongX ? (z1 - z0 + 1) / 2.0 : (x1 - x0 + 1) / 2.0;
        Solid s = (px, py, pz) -> {
            double u = (alongX ? pz : px) - mid, h = Math.hypot(u, py - y);
            return Math.max(y - py, Math.max(h - r, r - t - h));
        };
        v.fill(s, part, x0, y, z0, x1, (int) (y + r) + 1, z1);
    }
}
