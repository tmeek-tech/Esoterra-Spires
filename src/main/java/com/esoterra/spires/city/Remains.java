package com.esoterra.spires.city;

import static com.esoterra.spires.city.Part.*;

/**
 * What is left of those who lived outside a city's walls. They had gone long before the city fell silent, so most of it is a line of stones in the grass,
 * a few stumps of columns, a floor the turf has nearly closed over; here and there a corner still stands to a window's head, and a few shells to a second
 * floor's. Each is drawn as it lies now and in two layers: what stands, from a level floor, and what lies, every stone of it on whatever ground there is.
 */
final class Remains {
    private Remains() {}

    enum Sort {
        /** Lines on the ground and low stones: one steps over them. */
        TRACE,
        /** A wall, an arch, a row of columns. */
        WALL,
        /** A building one can walk into. */
        SHELL,
        /** What stands beside a road. */
        WAYSIDE,
        /** Parts of the outer wall ({@link Outskirts}). */
        WORK
    }

    enum Shape {
        OUTLINE(Sort.TRACE, 3, 3), STUMPS(Sort.TRACE, 2, 3), FALLEN(Sort.TRACE, 2, 3), RUBBLE(Sort.TRACE, 2, 4), PAVING(Sort.TRACE, 2, 3), STEPS(Sort.TRACE, 1, 3), WELL(Sort.TRACE, 1, 2),
        LINE(Sort.TRACE, 2, 4), PLINTH(Sort.TRACE, 1, 2),
        CORNER(Sort.WALL, 3, 3), ARCH(Sort.WALL, 2, 2), DOORWAY(Sort.WALL, 2, 3), COLUMNS(Sort.WALL, 2, 3), ROOM(Sort.WALL, 2, 3), SHRINE(Sort.WALL, 1, 2),
        TOWER(Sort.SHELL, 3, 3), HALL(Sort.SHELL, 2, 3), RING(Sort.SHELL, 2, 3),
        MILESTONE(Sort.WAYSIDE, 3, 2), TOMBHOUSE(Sort.WAYSIDE, 1, 2),
        BASTION(Sort.WORK, 0, 6), OUTGATE(Sort.WORK, 0, 6);

        final Sort sort;
        /** How often it is found among those of its sort. */
        final double often;
        /** How many rows the ground under it may rise. */
        final int rise;

        Shape(Sort sort, double often, int rise) {
            this.sort = sort;
            this.often = often;
            this.rise = rise;
        }
    }

    private static final Shape[] SHAPES = Shape.values();

    /** A ruin's two layers. Row 0 is the ground's own top block in both: of the floor in the one, in the other of each column by itself. */
    record Two(Vox stands, Vox lies) {}

    static Shape shape(int a) { return SHAPES[a]; }

    /** One of a sort, by how often each is found. */
    static Shape some(Sort sort, Rand r) {
        double t = 0;
        for (Shape s : SHAPES) if (s.sort == sort) t += s.often;
        double u = r.unit() * t;
        Shape last = null;
        for (Shape s : SHAPES) {
            if (s.sort != sort || s.often <= 0) continue;
            last = s;
            if ((u -= s.often) < 0) return s;
        }
        return last;
    }

    /** How large one of a shape is to be, in that shape's own two measures. */
    static int[] measures(Shape s, Rand r) {
        return switch (s) {
            case OUTLINE -> new int[]{r.between(5, 10), r.between(5, 8)};
            case STUMPS -> new int[]{r.between(2, 4), 0};
            case FALLEN -> new int[]{r.between(3, 6), 0};
            case RUBBLE -> new int[]{r.between(2, 3), 0};
            case PAVING -> new int[]{r.between(6, 10), r.between(5, 9)};
            case STEPS -> new int[]{r.between(2, 3), r.between(2, 3)};
            case LINE -> new int[]{r.between(6, 12), 0};
            case CORNER -> new int[]{r.between(4, 7), r.between(4, 7)};
            case DOORWAY -> new int[]{r.between(7, 10), 0};
            case COLUMNS -> new int[]{r.between(3, 5), 0};
            case ROOM -> new int[]{r.between(4, 6), r.between(4, 6)};
            case TOWER -> new int[]{r.chance(0.5) ? 7 : 5, 0};
            case HALL -> new int[]{7, r.between(9, 11)};
            case RING -> new int[]{r.between(4, 5), 0};
            default -> new int[]{0, 0};
        };
    }

    /** The size of its drawing before it is turned. Kept beside the drawings by a test. */
    static int[] size(Shape s, int b, int c) {
        return switch (s) {
            case OUTLINE -> new int[]{b + 4, c + 4};
            case STUMPS -> new int[]{3 * (b - 1) + 5, 5};
            case FALLEN -> new int[]{b + 5, 3};
            case RUBBLE -> new int[]{2 * b + 3, 2 * b + 3};
            case PAVING -> new int[]{b + 2, c + 2};
            case STEPS -> new int[]{c + 4, b + 5};
            case WELL, PLINTH -> new int[]{5, 5};
            case LINE -> new int[]{b + 2, 4};
            case CORNER -> new int[]{b + 3, c + 3};
            case ARCH -> new int[]{9, 5};
            case DOORWAY -> new int[]{b + 2, 5};
            case COLUMNS -> new int[]{3 * (b - 1) + 5, 7};
            case ROOM -> new int[]{b + 6, c + 6};
            case SHRINE -> new int[]{11, 11};
            case TOWER -> new int[]{b + 8, b + 8};
            case HALL -> new int[]{b + 6, c + 6};
            case RING -> new int[]{2 * b + 7, 2 * b + 7};
            case MILESTONE -> new int[]{5, 3};
            case TOMBHOUSE -> new int[]{9, 9};
            case BASTION -> new int[]{15, 15};
            case OUTGATE -> new int[]{2 * (b + 7) + 5, 13};
        };
    }

    /** One of a shape as it lies now, its front to the south where it has one. */
    static Two draw(Rand r, Shape s, int b, int c) {
        int[] n = size(s, b, c);
        Pen p = new Pen(r, n[0], n[1]);
        switch (s) {
            case OUTLINE -> outline(p, b, c);
            case STUMPS -> stumps(p, b);
            case FALLEN -> fallen(p, b);
            case RUBBLE -> rubble(p, b);
            case PAVING -> paving(p, b, c);
            case STEPS -> steps(p, b, c);
            case WELL -> well(p);
            case LINE -> line(p, b);
            case PLINTH -> plinth(p);
            case CORNER -> corner(p, b, c);
            case ARCH -> arch(p);
            case DOORWAY -> doorway(p, b);
            case COLUMNS -> columns(p, b);
            case ROOM -> room(p, b, c);
            case SHRINE -> shrine(p);
            case TOWER -> tower(p, b);
            case HALL -> hall(p, b, c);
            case RING -> ring(p, b);
            case MILESTONE -> milestone(p);
            case TOMBHOUSE -> tombhouse(p);
            case BASTION -> bastion(p);
            case OUTGATE -> outgate(p, b);
        }
        return new Two(p.up.settle(), p.low);
    }

    // ================================================================================================ the pen

    /** Draws in both layers at once. */
    private static final class Pen {
        final Rand r;
        final int w, d;
        /** What stands, and what lies. */
        final Vox up, low;

        Pen(Rand r, int w, int d) {
            this.r = r;
            this.w = w;
            this.d = d;
            this.up = new Vox(w, d, -1, 18);
            this.low = new Vox(w, d, -1, 3);
        }

        /** A column of a wall that stands {@code h} rows high: half a row more is half a block on its head. */
        void wall(int x, int z, double h) {
            if (h < 0.3 || !up.in(x, 0, z)) return;
            int rows = (int) Math.floor(h + 0.3);
            up.put(x, 0, z, BASE);
            for (int y = 1; y <= rows; y++) up.put(x, y, z, WALL);
            if (h - rows > 0.15) up.set(x, rows + 1, z, of(WALL, SLAB));
        }

        /** The same where the ground is not level: it stands on its own column's ground, and no higher than two rows. */
        void stub(int x, int z, double h) {
            if (!low.in(x, 0, z)) return;
            low.put(x, 0, z, BASE);
            int rows = Math.min(2, (int) Math.floor(h + 0.3));
            for (int y = 1; y <= rows; y++) low.put(x, y, z, WALL);
            if (h - rows > 0.15) low.set(x, rows + 1, z, of(WALL, SLAB));
        }

        /** The head of a broken wall, {@code n} blocks of it between two heights: a line that rises and falls, and no two stones quite level. */
        double[] heads(int n, double lo, double hi) {
            double[] at = new double[n / 3 + 3], h = new double[n];
            for (int k = 0; k < at.length; k++) at[k] = r.range(lo, hi);
            double off = r.unit() * 3;
            for (int k = 0; k < n; k++) {
                double u = (k + off) / 3, f = u - Math.floor(u);
                f = f * f * (3 - 2 * f);
                int i = (int) u;
                h[k] = at[i] + (at[i + 1] - at[i]) * f + r.range(-0.4, 0.4);
            }
            return h;
        }

        /** One stone that came down and was left where it lay: sunk to its head, whole, or half a one. */
        void stone(int x, int z) {
            if (x < 0 || z < 0 || x >= w || z >= d || up.get(x, 1, z) != 0 || low.get(x, 1, z) != 0) return;
            double u = r.unit(), m = r.unit();
            int part = m < 0.62 ? RUBBLE : m < 0.9 ? WALL : TRIM;
            if (u < 0.2) low.put(x, 0, z, part);
            else if (u < 0.5) low.set(x, 1, z, of(part, SLAB));
            else if (u < 0.74) low.set(x, 1, z, Part.stair(part, r.below(4)));
            else low.put(x, 1, z, part);
        }

        /** So many of them, about a place. */
        void strew(double x, double z, double far, int n) {
            for (int k = 0; k < n; k++) {
                double a = r.unit() * 2 * Math.PI, q = Math.sqrt(r.unit()) * far;
                stone((int) Math.floor(x + Math.cos(a) * q), (int) Math.floor(z + Math.sin(a) * q));
            }
        }

        /** Those that came off the walls: close beside them, and the more the higher a wall still stands. */
        void fallen(double share) {
            for (int x = 0; x < w; x++)
                for (int z = 0; z < d; z++) {
                    double p = 0;
                    for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) p = Math.max(p, up.top(x + i, z + k) * (Math.max(Math.abs(i), Math.abs(k)) < 2 ? 0.075 : 0.03));
                    if (r.unit() < Math.min(0.55, p * share)) stone(x, z);
                }
        }

        /** What is left of a pavement in the grass: worn away from its edges inward, and {@code gone} of the rest. */
        void pave(int x0, int z0, int x1, int z1, double gone, int part) {
            Noise n = new Noise(r.next());
            for (int x = x0; x <= x1; x++)
                for (int z = z0; z <= z1; z++) {
                    int e = Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
                    double q = 0.5 + 0.62 * n.rough(x / 4.0, z / 4.0), u = r.unit();
                    if (q < gone + (e == 0 ? 0.3 : e == 1 ? 0.1 : 0) || u < 0.07 || !low.in(x, 0, z)) continue;
                    if (up.get(x, 0, z) == 0 && low.get(x, 0, z) == 0) low.put(x, 0, z, part);
                }
        }

        /** A column's stump or shaft, {@code h} drums of it on a flush stone. */
        void shaft(Vox v, int x, int z, int h, boolean head) {
            v.put(x, 0, z, BASE);
            for (int y = 1; y <= h; y++) v.set(x, y, z, of(COLUMN, PILLAR, 0));
            if (head) v.put(x, h + 1, z, ORN);
        }

        /** Drums of a column that lie in a row from a place on, along x (1) or z (2). */
        void drums(int x, int z, int axis, int step, int n) {
            for (int k = 0; k < n; k++) {
                int i = axis == 1 ? x + k * step : x, j = axis == 1 ? z : z + k * step;
                if (r.chance(0.18) || i < 0 || j < 0 || i >= w || j >= d || up.get(i, 1, j) != 0) continue;
                low.set(i, r.chance(0.28) ? 0 : 1, j, of(COLUMN, PILLAR, axis));
            }
        }
    }

    /** The stones of the lower layer as the weather left them, and what grows on them. */
    static Vox weather(Vox v, Rand r, Age.Fate f) {
        Noise damp = new Noise(r.next()), bare = new Noise(r.next());
        for (int x = 0; x < v.w; x++)
            for (int z = 0; z < v.d; z++)
                for (int y = v.lo; y <= v.hi; y++) {
                    int c = v.get(x, y, z), p = part(c);
                    if (!stone(c)) continue;
                    if (p == WALL && bare.rough(x / 5.0, y / 5.0 + 9, z / 5.0) > 0.3 - 0.5 * f.harm()) c = as(c, CORE);
                    double wet = damp.rough(x / 5.0, y / 4.0, z / 5.0) + 0.35 * r.unit();
                    if (p != GLYPH) c = worn(c, wet > 0.52 - 0.45 * f.green() ? MOSSY : r.chance(0.3) ? CRACKED : SOUND);
                    v.set(x, y, z, c);
                    boolean flat = kind(c) == OCT && arg(c) == FULL;
                    if (y < v.hi && flat && v.get(x, y + 1, z) == 0 && f.green() >= Age.DRY && r.unit() < 0.3 * f.green()) v.set(x, y + 1, z, of(MOSS, CARPET, 0));
                }
        return v;
    }

    // ================================================================================================ traces

    /** Where a house stood: its walls a line of stones, in two or three places still a step high. */
    private static void outline(Pen p, int iw, int id) {
        int x1 = iw + 2, z1 = id + 2, round = 2 * (iw + id) + 4, door = p.r.below(round);
        Noise n = new Noise(p.r.next());
        for (int k = 0; k < round; k++) {
            int x = k <= iw + 1 ? 1 + k : k <= iw + id + 2 ? x1 : k <= 2 * iw + id + 3 ? x1 - (k - iw - id - 2) : 1;
            int z = k <= iw + 1 ? 1 : k <= iw + id + 2 ? k - iw : k <= 2 * iw + id + 3 ? z1 : z1 - (k - 2 * iw - id - 3);
            if (Math.floorMod(k - door, round) < 2) {
                if (p.r.chance(0.6)) p.low.put(x, 0, z, PAVE);
                continue;
            }
            double q = n.rough(k / 4.5, 0.5);
            if (q < -0.24) continue;
            if (q > 0.36) p.stub(x, z, 0.6 + (q - 0.36) * 5);
            else p.low.put(x, 0, z, p.r.chance(0.7) ? BASE : CORE);
        }
        if (iw >= 8 && p.r.chance(0.6)) {
            int x = 1 + p.r.between(4, iw - 3);
            for (int z = 2; z < z1; z++) if (n.rough(z / 3.0, 40.5) > -0.2 && z != z1 / 2) p.low.put(x, 0, z, BASE);
        }
        if (p.r.chance(0.45)) p.pave(2, 2, x1 - 1, z1 - 1, 0.55, FLOOR);
        p.strew(p.w / 2.0, p.d / 2.0, Math.min(p.w, p.d) / 2.0, p.r.between(3, 6));
    }

    /** What is left of a row of columns. */
    private static void stumps(Pen p, int n) {
        if (p.r.chance(0.55)) p.pave(0, 1, p.w - 1, 3, 0.45, PAVE);
        int fell = p.r.below(n);
        for (int k = 0; k < n; k++) {
            int x = 2 + 3 * k, h = p.r.chance(0.16) ? 0 : p.r.between(1, 2);
            p.low.clear(x, 0, 2);
            p.shaft(p.low, x, 2, h, false);
            if (h > 0 && p.r.chance(0.3)) p.low.set(x, h + 1, 2, of(TRIM, SLAB));
            if (k == fell) p.drums(x + (p.r.chance(0.5) ? 1 : 0), p.r.chance(0.5) ? 0 : 4, 1, 1, 2);
        }
        p.strew(p.w / 2.0, 2.5, 2.6, p.r.between(1, 3));
    }

    /** A column that lies where it fell, its foot still standing. */
    private static void fallen(Pen p, int len) {
        p.shaft(p.low, 1, 1, p.r.between(1, 2), false);
        for (int q = 0; q < 4; q++) if (p.r.chance(0.7)) p.low.set(1 + DX[q], 0, 1 + DZ[q], of(BASE));
        p.drums(3, 1, 1, 1, len);
        p.low.set(3 + len, p.r.chance(0.35) ? 0 : 1, p.r.chance(0.7) ? 1 : p.r.below(3), of(ORN));
        p.strew(4, 1.5, 3, 2);
    }

    /** A heap of stones, and no telling what it was. */
    private static void rubble(Pen p, int rad) {
        Noise n = new Noise(p.r.next());
        for (int x = 0; x < p.w; x++)
            for (int z = 0; z < p.d; z++) {
                double q = Math.hypot(x - rad - 1, z - rad - 1) / (rad + 0.5) + 0.35 * n.rough(x / 2.5, z / 2.5), u = p.r.unit();
                int part = u < 0.66 ? RUBBLE : u < 0.9 ? CORE : TRIM;
                if (q < 0.34) {
                    p.low.put(x, 1, z, RUBBLE);
                    p.low.set(x, 2, z, u < 0.5 ? of(part, SLAB) : u < 0.8 ? stair(part, p.r.below(4)) : 0);
                } else if (q < 0.66) p.low.set(x, 1, z, u < 0.45 ? of(part) : stair(part, p.r.below(4)));
                else if (q < 0.95 && u < 0.6) p.low.set(x, 1, z, of(part, SLAB));
                else if (q < 1.15 && u < 0.35) p.low.put(x, 0, z, part);
            }
    }

    /** A floor under the open sky. */
    private static void paving(Pen p, int w, int d) {
        p.pave(1, 1, w, d, 0.24, p.r.chance(0.5) ? PAVE : FLOOR);
        if (p.r.chance(0.4)) p.low.put(1 + w / 2, 0, 1 + d / 2, ORN);
        for (int i = 0; i < 2; i++) for (int k = 0; k < 2; k++) if (p.r.chance(0.3)) p.stub(i == 0 ? 1 : w, k == 0 ? 1 : d, p.r.range(0.6, 2.2));
        p.strew(p.w / 2.0, p.d / 2.0, Math.min(w, d) / 2.0, p.r.between(2, 5));
    }

    /** Steps up to a door that is not there any more. */
    private static void steps(Pen p, int n, int wide) {
        int z0 = p.d - 2;
        for (int x = 2; x < 2 + wide; x++) {
            for (int k = 0; k < n; k++) {
                for (int y = 0; y <= k; y++) p.up.put(x, y, z0 - k, BASE);
                p.up.set(x, k + 1, z0 - k, p.r.chance(0.16) ? of(BASE, SLAB) : stair(BASE, 3));
            }
            for (int z = z0 - n - 1; z <= z0 - n; z++) {
                for (int y = 0; y < n; y++) p.up.put(x, y, z, CORE);
                if (z == z0 - n || p.r.chance(0.7)) p.up.put(x, n, z, FLOOR);
            }
        }
        for (int s = 0; s < 2; s++) {
            int x = s == 0 ? 1 : 2 + wide;
            double[] h = p.heads(n + 2, 0.4, 1.7);
            for (int k = 0; k < n + 2; k++) p.wall(x, z0 - k, Math.min(n + 1.5, h[k] + Math.min(k, n) * 0.9));
        }
        p.fallen(1.2);
    }

    /** A well somebody filled in. */
    private static void well(Pen p) {
        for (int i = -1; i <= 1; i++)
            for (int k = -1; k <= 1; k++) {
                boolean mid = i == 0 && k == 0, edge = i != 0 && k != 0;
                p.low.put(2 + i, 0, 2 + k, BASE);
                if (mid) {
                    p.low.set(2, 1, 2, of(VOID));
                    p.low.set(2, 0, 2, of(VOID));
                    p.low.put(2, -1, 2, GRAVEL);
                } else if (!p.r.chance(0.2)) p.low.set(2 + i, 1, 2 + k, edge ? of(WALL) : p.r.chance(0.6) ? of(WALL, SLAB) : of(WALL));
            }
        for (int s = -1; s <= 1; s += 2) if (p.r.chance(0.55)) {
            p.low.put(2 + s, 1, 2, WALL);
            p.low.set(2 + s, 2, 2, of(TRIM, POST, 0));
            if (p.r.chance(0.4)) p.low.set(2 + s, 3, 2, of(TRIM, POST, 0));
        }
        for (int q = 0; q < 4; q++) if (p.r.chance(0.6)) p.low.put(2 + 2 * DX[q], 0, 2 + 2 * DZ[q], PAVE);
        p.strew(2.5, 2.5, 2.9, 2);
    }

    /** A length of some wall, that began nowhere and ends nowhere. */
    private static void line(Pen p, int len) {
        double[] h = p.heads(len, 0.1, 2.3);
        int jog = p.r.between(2, len - 2), to = p.r.chance(0.5) ? 1 : 0;
        for (int k = 0; k < len; k++) if (!p.r.chance(0.13)) p.stub(1 + k, k < jog ? 2 - to : 1 + to, h[k] * Math.min(1, 0.45 + 0.35 * Math.min(k, len - 1 - k)));
        for (int k = 0; k < len; k++) if (p.r.chance(0.1 + 0.07 * h[k])) p.stone(1 + k, p.r.chance(0.5) ? 0 : 3);
    }

    /** A carved stone by itself. What stood on it is gone, or all but its feet. */
    private static void plinth(Pen p) {
        p.pave(1, 1, 3, 3, 0.1, PAVE);
        p.low.put(2, 0, 2, BASE);
        p.low.put(2, 1, 2, p.r.chance(0.6) ? ORN : GLYPH);
        double u = p.r.unit();
        if (u < 0.35) p.low.set(2, 2, 2, of(STATUE, SLAB));
        else if (u < 0.6) p.low.set(2, 2, 2, of(STATUE));
        else if (u < 0.8) p.low.set(2, 2, 2, of(TRIM, SLAB));
        for (int q = 0; q < 4; q++) if (p.r.chance(0.5)) p.low.set(2 + DX[q], 1, 2 + DZ[q], stair(BASE, q + 2));
        p.strew(2.5, 2.5, 2.9, 2);
    }

    // ================================================================================================ walls

    /** Takes a window out of a wall along x or z, at row {@code y}: a sill, a head of one long stone, and nothing between. */
    private static void window(Vox v, int x, int z, int y, boolean alongX) {
        if (!stone(v.get(x, y + 1, z)) || !stone(v.get(alongX ? x - 1 : x, y + 1, alongX ? z : z - 1)) || !stone(v.get(alongX ? x + 1 : x, y + 1, alongX ? z : z + 1))) return;
        v.clear(x, y, z);
        v.put(x, y - 1, z, TRIM);
        for (int k = -1; k <= 1; k++) v.put(alongX ? x + k : x, y + 1, alongX ? z : z + k, TRIM);
    }

    /** The corner of a house, highest where its two walls hold each other up. */
    private static void corner(Pen p, int a, int b) {
        double top = p.r.range(3.6, 5.6);
        double[] h = p.heads(a + 1, 0, 1.1), g = p.heads(b + 1, 0, 1.1);
        for (int k = 0; k <= a; k++) p.wall(1 + k, 1, Math.min(top, top * (1 - Math.pow(k / (a + 0.6), 1.5)) + h[k]));
        for (int k = 1; k <= b; k++) p.wall(1, 1 + k, Math.min(top, top * (1 - Math.pow(k / (b + 0.6), 1.5)) + g[k]));
        for (int y = 1; y <= (int) top; y += 2) p.up.put(1, y, 1, TRIM);
        window(p.up, 3, 1, 2, true);
        if (p.r.chance(0.6)) window(p.up, 1, 3, 2, false);
        p.pave(2, 2, a, b, 0.42, FLOOR);
        if (p.r.chance(0.35)) for (int z = 2; z < b - 1; z++) if (p.r.chance(0.7)) p.stub(Math.min(a, 4), z, p.r.range(0, 1.4));
        p.fallen(1);
    }

    /** An arch from one pier to the next; in some only the half of it. */
    private static void arch(Pen p) {
        int h = p.r.between(3, 4), z = 2;
        boolean half = p.r.chance(0.42);
        for (int s = 0; s < 2; s++) {
            int x = s == 0 ? 2 : 6, in = s == 0 ? 1 : -1;
            int rows = half && s == 1 ? p.r.between(1, 2) : h + 2;
            p.up.put(x, 0, z, BASE);
            for (int y = 1; y <= rows; y++) p.up.put(x, y, z, y == 1 ? BASE : y == h ? TRIM : WALL);
            for (int k = -1; k <= 1; k += 2) p.up.set(x, 1, z + k, stair(BASE, k < 0 ? 1 : 3));
            // wall on either side of it, falling away
            p.wall(x - in, z, Math.min(rows + 0.5, p.r.range(1.4, h)));
            p.wall(x - 2 * in, z, p.r.range(0.2, 1.6));
            if (half && s == 1) continue;
            p.up.set(x + in, h + 1, z, stairTop(TRIM, s == 0 ? 2 : 0));
            p.up.put(x + in, h + 2, z, WALL);
        }
        if (half) {
            p.up.set(3, h + 2, z, of(WALL, SLAB));
            p.low.put(4 + p.r.below(2), 1, z + p.r.between(-1, 1), ORN);
            p.strew(5, z + 0.5, 2.4, 5);
        } else {
            p.up.put(4, h + 1, z, ORN);
            p.up.put(4, h + 2, z, WALL);
            for (int x = 2; x <= 6; x++) if (p.r.chance(0.55)) p.up.set(x, h + 3, z, of(TRIM, SLAB));
        }
        for (int k = 0; k < p.d; k++) for (int x = 3; x <= 5; x++) if (p.r.chance(0.6)) p.low.put(x, 0, k, PAVE);
        p.fallen(0.9);
    }

    /** A wall with the doorway still in it, and nothing behind. */
    private static void doorway(Pen p, int len) {
        int at = p.r.between(3, len - 3), z = 2;
        double[] h = p.heads(len, 1.2, 3.8);
        for (int k = 0; k < len; k++) {
            int off = Math.min(Math.abs(k - at), Math.abs(k - at - 1)), end = Math.min(k, len - 1 - k);
            double tall = Math.max(h[k], off <= 1 ? 4.6 - 0.5 * off + 0.5 * (h[k] - 2.5) : off == 2 ? 3 : 0) * Math.min(1, 0.4 + 0.3 * end);
            p.wall(1 + k, z, off == 0 ? Math.max(3.4, tall) : off == 1 ? Math.max(3.4, tall) : tall);
        }
        for (int k = 0; k < 2; k++) {
            for (int y = 1; y <= 2; y++) p.up.clear(1 + at + k, y, z);
            p.up.put(1 + at + k, 0, z, FLOOR);
        }
        for (int k = -1; k <= 2; k++) p.up.put(1 + at + k, 3, z, TRIM);
        for (int k = -1; k <= 2; k += 3) p.up.put(1 + at + k, 1, z, TRIM);
        // a step before it, and a little of the floor behind
        for (int k = 0; k < 2; k++) if (p.r.chance(0.75)) p.low.set(1 + at + k, 1, z + 1, stair(BASE, 3));
        p.pave(Math.max(1, at - 2), 0, Math.min(len, at + 4), 1, 0.4, FLOOR);
        p.fallen(1);
    }

    /** Columns in a row, one or two of them whole, with a beam across where two neighbours are. */
    private static void columns(Pen p, int n) {
        int z = 3, tall = p.r.between(4, 5), first = p.r.below(n), two = n > 1 && p.r.chance(0.6) ? first + (first + 1 < n ? 1 : -1) : -1;
        p.pave(0, 2, p.w - 1, 4, 0.3, PAVE);
        int lies = -1;
        for (int k = 0; k < n; k++) {
            int x = 2 + 3 * k;
            boolean whole = k == first || k == two;
            int h = whole ? tall : p.r.between(1, 3);
            p.shaft(p.up, x, z, h, whole);
            if (!whole && p.r.chance(0.35)) p.up.set(x, h + 1, z, of(TRIM, SLAB));
            if (!whole && lies < 0 && p.r.chance(0.75)) lies = k;
        }
        if (two >= 0) {
            int a = 2 + 3 * Math.min(first, two), b = 2 + 3 * Math.max(first, two);
            for (int x = a - 1; x <= b + 1; x++) if (x >= a && x <= b || p.r.chance(0.5)) p.up.put(x, tall + 2, z, TRIM);
            for (int x = a; x <= b; x++) if (p.r.chance(0.6)) p.up.set(x, tall + 3, z, of(TRIM, SLAB));
        }
        if (lies >= 0) {
            int s = p.r.chance(0.5) ? 1 : -1;
            p.drums(2 + 3 * lies, z + s * 2, 2, s, 2);
            p.drums(2 + 3 * lies + (p.r.chance(0.5) ? 1 : 0), z + s * 3, 1, 1, 2);
        }
        p.fallen(0.5);
    }

    /** One room, its walls to the knee and to the shoulder. */
    private static void room(Pen p, int iw, int id) {
        int x0 = 2, z0 = 2, x1 = iw + 3, z1 = id + 3, round = 2 * (iw + id) + 4, high = p.r.below(round);
        double[] h = p.heads(round, 0.7, 3);
        int side = p.r.below(4), at = p.r.between(1, (side & 1) == 0 ? id : iw);
        for (int x = x0 + 1; x < x1; x++) for (int z = z0 + 1; z < z1; z++) p.up.put(x, 0, z, FLOOR);
        for (int k = 0; k < round; k++) {
            int x = k <= iw + 1 ? x0 + k : k <= iw + id + 2 ? x1 : k <= 2 * iw + id + 3 ? x1 - (k - iw - id - 2) : x0;
            int z = k <= iw + 1 ? z0 : k <= iw + id + 2 ? z0 + k - iw - 1 : k <= 2 * iw + id + 3 ? z1 : z1 - (k - 2 * iw - id - 3);
            boolean door = side == 0 && x == x1 && z == z0 + at || side == 2 && x == x0 && z == z0 + at || side == 1 && z == z1 && x == x0 + at || side == 3 && z == z0 && x == x0 + at;
            if (door) {
                p.up.put(x, 0, z, FLOOR);
                continue;
            }
            int far = Math.min(Math.floorMod(k - high, round), Math.floorMod(high - k, round));
            p.wall(x, z, h[k] + Math.max(0, 2.4 - 0.5 * far));
        }
        window(p.up, x0 + 1 + iw / 2, z0, 2, true);
        window(p.up, x0 + 1 + iw / 2, z1, 2, true);
        window(p.up, x0, z0 + 1 + id / 2, 2, false);
        window(p.up, x1, z0 + 1 + id / 2, 2, false);
        p.fallen(1);
    }

    /** A little shrine on a stepped floor, its altar before what is left of the wall behind it. */
    private static void shrine(Pen p) {
        for (int x = 2; x <= 8; x++)
            for (int z = 2; z <= 8; z++) {
                int out = Math.max(Math.abs(x - 5), Math.abs(z - 5));
                p.up.put(x, 0, z, BASE);
                if (out < 3) p.up.put(x, 1, z, FLOOR);
                else if (p.r.chance(0.82)) {
                    int q = Math.abs(x - 5) == Math.abs(z - 5) ? -1 : Math.abs(x - 5) == 3 ? (x < 5 ? 0 : 2) : z < 5 ? 1 : 3;
                    p.up.set(x, 1, z, q < 0 ? of(BASE, SLAB) : stair(BASE, q));
                }
            }
        double[] h = p.heads(5, 1, 3.4);
        for (int k = 0; k < 5; k++) {
            int rows = (int) Math.round(h[k] + (k == 2 ? 1 : 0));
            for (int y = 2; y <= 1 + rows; y++) p.up.put(3 + k, y, 3, WALL);
            if (rows > 0 && p.r.chance(0.4)) p.up.set(3 + k, 2 + rows, 3, of(WALL, SLAB));
        }
        if (h[2] > 1) p.up.put(5, 3, 3, GLYPH);
        p.up.put(5, 2, 5, ORN);
        for (int s = -1; s <= 1; s += 2) {
            if (p.r.chance(0.8)) p.up.set(5 + s, 2, 5, stairTop(TRIM, s > 0 ? 2 : 0));
            int tall = p.r.between(1, 4);
            for (int y = 2; y <= 1 + tall; y++) p.up.set(5 + 2 * s, y, 7, of(COLUMN, PILLAR, 0));
            if (tall == 4) p.up.put(5 + 2 * s, 6, 7, ORN);
        }
        for (int x = 4; x <= 6; x++) for (int z = 9; z <= 10; z++) if (p.r.chance(0.7)) p.low.put(x, 0, z, PAVE);
        p.fallen(0.8);
    }

    // ================================================================================================ shells

    /** A small square tower, broken open on one side, its stones in a fan before the breach. */
    private static void tower(Pen p, int n) {
        int a = 4, b = a + n - 1, mid = a + n / 2, side = p.r.chance(0.5) ? 0 : 2;
        double top = p.r.range(n == 7 ? 6 : 5, n == 7 ? 9.5 : 7.5);
        for (int x = a + 1; x < b; x++) for (int z = a + 1; z < b; z++) p.up.put(x, 0, z, FLOOR);
        double[] h = p.heads(4 * n, -1.6, 0.9);
        int k = 0;
        for (int x = a; x <= b; x++)
            for (int z = a; z <= b; z++) {
                if (x > a && x < b && z > a && z < b) continue;
                // the breach goes down to the knee
                double off = (x == (side == 0 ? b : a) ? 0 : Math.abs(x - (side == 0 ? b : a)) * 1.5) + Math.abs(z - mid) * 0.9;
                p.wall(x, z, Math.min(top + h[k++], 1.1 + Math.pow(off, 1.5) * 0.95));
                if ((x == a || x == b) && (z == a || z == b)) for (int y = 1; y < p.up.top(x, z); y += 2) p.up.put(x, y, z, TRIM);
            }
        // the door across from it
        int door = side == 0 ? a : b;
        for (int y = 1; y <= 2; y++) p.up.clear(door, y, mid);
        p.up.put(door, 0, mid, FLOOR);
        if (stone(p.up.get(door, 3, mid))) for (int z = mid - 1; z <= mid + 1; z++) p.up.put(door, 3, z, TRIM);
        for (int y = 3; y <= top - 2; y += 3) {
            window(p.up, mid, a, y, true);
            window(p.up, mid, b, y, true);
        }
        // the first steps of the stair that went up along its wall
        int from = side == 0 ? a + 1 : b - 1, step = side == 0 ? 1 : -1;
        for (int i = 0; i < n - 3; i++) {
            int x = from + step * (i + 1);
            if (x <= a || x >= b || i > 2) break;
            for (int y = 1; y <= i; y++) p.up.put(x, y, a + 1, CORE);
            p.up.set(x, i + 1, a + 1, stair(CORE, side == 0 ? 0 : 2));
        }
        // where its floor was: the corbels that bore it
        if (top > 6.5) for (int z = a + 1; z < b; z += 2) if (stone(p.up.get(door, 5, z))) p.up.set(door + (side == 0 ? 1 : -1), 4, z, stairTop(TRIM, side == 0 ? 2 : 0));
        double fx = side == 0 ? b + 2 : a - 1;
        p.strew(fx, mid + 0.5, 3.4, n == 7 ? 20 : 13);
        p.fallen(1);
    }

    /** A hall with two rows of columns down its length; its far end has kept the dais. The door is in the south. */
    private static void hall(Pen p, int iw, int id) {
        int x0 = 2, z0 = 2, x1 = iw + 3, z1 = id + 3, mid = x0 + 1 + iw / 2;
        double[] w = p.heads(id + 2, 0.6, 4.2), e = p.heads(id + 2, 0.6, 4.2), n = p.heads(iw + 2, 2, 5.6), s = p.heads(iw + 2, 0.6, 3);
        for (int x = x0 + 1; x < x1; x++) for (int z = z0 + 1; z < z1; z++) p.up.put(x, 0, z, FLOOR);
        for (int k = 0; k < id + 2; k++) {
            // taller toward the far end
            double by = 1.25 - 0.7 * k / (id + 1.0);
            p.wall(x0, z0 + k, w[k] * by);
            p.wall(x1, z0 + k, e[k] * by);
        }
        for (int k = 0; k < iw + 2; k++) {
            p.wall(x0 + k, z0, n[k]);
            if (Math.abs(x0 + k - mid) > 1) p.wall(x0 + k, z1, Math.abs(x0 + k - mid) == 2 ? Math.max(2, s[k]) : s[k]);
            else p.up.put(x0 + k, 0, z1, FLOOR);
        }
        for (int z = z0 + 3; z < z1 - 1; z += 4) {
            window(p.up, x0, z, 2, false);
            window(p.up, x1, z, 2, false);
        }
        for (int z = z0 + 3; z < z1; z += 3) for (int t = -1; t <= 1; t += 2) {
            int tall = p.r.pick(2, 4, 3, 1);
            if (tall > 0) p.shaft(p.up, mid + t * 2, z, tall == 3 ? 4 : tall, tall == 3);
            else p.drums(mid + t * 2, z, 2, 1, 2);
        }
        for (int x = mid - 2; x <= mid + 2; x++) {
            p.up.put(x, 1, z0 + 1, FLOOR);
            if (p.r.chance(0.85)) p.up.set(x, 1, z0 + 2, stair(BASE, 3));
        }
        p.up.put(mid, 2, z0 + 1, ORN);
        for (int t = -1; t <= 1; t += 2) p.up.set(mid + t, 2, z0 + 1, p.r.chance(0.7) ? stairTop(TRIM, t > 0 ? 2 : 0) : of(TRIM, SLAB));
        if (n[mid - x0] > 4) p.up.put(mid, 4, z0, GLYPH);
        for (int x = mid - 1; x <= mid + 1; x++) for (int z = z1 + 1; z < p.d; z++) if (p.r.chance(0.65)) p.low.put(x, 0, z, PAVE);
        p.fallen(1);
    }

    /** A ring of columns round a stone. Here and there two of them still carry a beam. */
    private static void ring(Pen p, int rad) {
        int m = rad + 3, n = rad == 4 ? 8 : 10;
        int[][] at = new int[n][];
        boolean[] whole = new boolean[n];
        int tall = p.r.between(4, 5), first = p.r.below(n);
        for (int x = 0; x < p.w; x++) for (int z = 0; z < p.d; z++) {
            double q = Math.hypot(x - m, z - m);
            if (q < rad + 1.2 && p.r.chance(q > rad - 0.8 ? 0.72 : 0.3)) p.low.put(x, 0, z, q > rad - 0.8 ? PAVE : FLOOR);
        }
        for (int k = 0; k < n; k++) {
            double a = (k + 0.5) * 2 * Math.PI / n;
            int x = (int) Math.round(m + Math.cos(a) * rad), z = (int) Math.round(m + Math.sin(a) * rad);
            at[k] = new int[]{x, z};
            int off = Math.floorMod(k - first, n);
            whole[k] = off < 2 || off == n / 2 && p.r.chance(0.5);
            int h = whole[k] ? tall : p.r.chance(0.2) ? 0 : p.r.between(1, 3);
            p.low.clear(x, 0, z);
            p.shaft(p.up, x, z, h, whole[k]);
            if (!whole[k] && h < 2 && p.r.chance(0.6)) {
                // it lies outward from where it stood
                boolean alongX = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a));
                int s = (alongX ? Math.cos(a) : Math.sin(a)) > 0 ? 1 : -1;
                p.drums(alongX ? x + s : x, alongX ? z : z + s, alongX ? 1 : 2, s, 3);
            }
        }
        // the beam from one whole one to the next, stone by stone
        int[] a = at[first], b = at[(first + 1) % n];
        int len = Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1]));
        if ((a[0] == b[0] || a[1] == b[1]) && len <= 5) for (int k = 0; k <= len; k++) {
            int x = a[0] + Integer.signum(b[0] - a[0]) * k, z = a[1] + Integer.signum(b[1] - a[1]) * k;
            p.up.put(x, tall + 2, z, TRIM);
            if (p.r.chance(0.6)) p.up.set(x, tall + 3, z, of(TRIM, SLAB));
        }
        p.up.put(m, 0, m, BASE);
        p.up.put(m, 1, m, ORN);
        for (int q = 0; q < 4; q++) p.up.set(m + DX[q], 1, m + DZ[q], stair(BASE, q + 2));
        if (p.r.chance(0.6)) p.up.set(m, 2, m, p.r.chance(0.5) ? of(GLYPH) : of(TRIM, SLAB));
        p.fallen(0.5);
    }

    // ================================================================================================ beside the roads

    /** A stone that counted the miles, upright or not. */
    private static void milestone(Pen p) {
        double u = p.r.unit();
        if (u < 0.62) {
            int h = p.r.between(1, 2);
            p.low.put(2, 0, 1, BASE);
            for (int y = 1; y <= h; y++) p.low.put(2, y, 1, y == h ? GLYPH : TRIM);
            p.low.set(2, h + 1, 1, p.r.chance(0.6) ? of(TRIM, SLAB) : of(TRIM, POST, 0));
            for (int s = -1; s <= 1; s += 2) if (p.r.chance(0.5)) p.low.set(2 + s, 1, 1, stair(BASE, s > 0 ? 2 : 0));
        } else {
            p.low.put(1, 0, 1, BASE);
            if (p.r.chance(0.6)) p.low.set(1, 1, 1, of(TRIM, SLAB));
            p.low.set(2, p.r.chance(0.4) ? 0 : 1, 1, of(TRIM));
            p.low.set(3, p.r.chance(0.5) ? 0 : 1, 1, of(GLYPH));
        }
        p.strew(2.5, 1.5, 2, 1);
    }

    /** The house of somebody's dead: four walls, a door, a roof of steps. */
    private static void tombhouse(Pen p) {
        Vox v = p.up;
        int a = 2, b = 6, y = p.r.between(4, 5);
        v.box(1, -1, 1, 7, 0, 7, BASE);
        Kit.ring(v, 1, 1, 7, 7, 0, 1, 'A');
        v.walls(a, 1, a, b, y, b, 1, WALL);
        for (int i = 0; i < 2; i++) for (int k = 0; k < 2; k++) for (int j = 1; j <= y; j++) v.put(i == 0 ? a : b, j, k == 0 ? a : b, TRIM);
        v.box(a + 1, 0, a + 1, b - 1, 0, b - 1, FLOOR);
        // the door, and the steps the stones at its foot leave free
        v.box(4, 1, b, 4, 2, b + 1, 0);
        for (int x = 3; x <= 5; x++) v.put(x, 3, b, TRIM);
        v.put(4, 4, b, GLYPH);
        v.set(4, 1, b + 1, of(BASE, SLAB));
        // what they laid in it
        v.put(4, 1, 3, TRIM);
        v.put(4, 1, 4, TRIM);
        v.set(4, 2, 3, of(TRIM, SLAB));
        if (p.r.chance(0.6)) v.set(4, 2, 4, of(TRIM, SLAB));
        // its roof, a step at a time
        Kit.ring(v, a, a, b, b, 1, y, 'v');
        for (int k = 0; k < 3; k++) {
            v.box(a + k, y + 1 + k, a + k, b - k, y + 1 + k, b - k, k == 0 ? TRIM : WALL);
            if (k < 2) Kit.ring(v, a + k, a + k, b - k, b - k, 0, y + 1 + k, 'n');
        }
        v.box(a + 1, y + 1, a + 1, b - 1, y + 1, b - 1, 0);
        v.set(4, y + 4, 4, of(TRIM, POST, 0));
    }

    // ================================================================================================ the outer wall's works

    /** A tower on the outer wall, eight-sided, lower than those on the city's own. Its door looks north. */
    private static void bastion(Pen p) {
        Vox v = p.up;
        int tall = p.r.between(11, 13);
        double c = 7.5;
        Kit.shell(v, c, c, -1, tall, 4.8, 4.5, 1.7, false, WALL);
        Kit.mould(v, c, c, 0, 4.8, false, BASE, 3, 3, 2, 2, 1);
        Kit.mould(v, c, c, 5, 4.7, false, TRIM, 1);
        for (int k = 0; k < 8; k++) if (k != 6) v.cut(Solid.port(c, c, k * Math.PI / 4, 2, 7, 7, 9, 0.6, 0.2));
        v.opening(Solid.port(c, c, -Math.PI / 2, 1, 7, 1, 3, 1.2, 0.2), 1, WALL, 0, 0, 0, 14, 7, 7);
        v.fill(Solid.octagon(c, c, 0, 1, 3.3, 3.3), FLOOR);
        Kit.mould(v, c, c, tall - 1, 4.5, false, TRIM, 1, 2);
        Kit.shell(v, c, c, tall, tall + 1, 5.6, 5.6, 1.3, false, WALL);
        for (int k = 0; k < 8; k++) {
            int x = (int) Math.floor(c + Math.cos((k + 0.5) * Math.PI / 4) * 5), z = (int) Math.floor(c + Math.sin((k + 0.5) * Math.PI / 4) * 5);
            v.put(x, tall + 1, z, WALL);
        }
    }

    /** A gate in the outer wall: two square towers and an arch from one to the other, the way through it {@code 2 * half + 1} wide. It faces south. */
    private static void outgate(Pen p, int half) {
        Vox v = p.up;
        int mid = half + 9, tall = p.r.between(12, 14), curtain = tall - 3, z0 = 2, z1 = 10;
        for (int s = -1; s <= 1; s += 2) {
            int x0 = s < 0 ? 2 : mid + half + 1, x1 = x0 + 6;
            v.box(x0, -1, z0, x1, tall, z1, WALL);
            v.box(x0 + 2, 1, z0 + 2, x1 - 2, tall, z1 - 2, 0);
            v.box(x0 + 2, 0, z0 + 2, x1 - 2, 0, z1 - 2, FLOOR);
            Kit.ring(v, x0, z0, x1, z1, 1, 1, 'A');
            Kit.ring(v, x0, z0, x1, z1, 1, 0, 'B');
            v.walls(x0, 1, z0, x1, 2, z1, 1, BASE);
            v.walls(x0, 6, z0, x1, 6, z1, 1, TRIM);
            for (int y : new int[]{4, 9}) {
                int m = (x0 + x1) / 2;
                v.box(m, y, z1 - 1, m, y + 1, z1, 0);
                v.box(m, y, z0, m, y + 1, z0 + 1, 0);
            }
            // its door, toward the way
            int in = s < 0 ? x1 : x0;
            v.box(Math.min(in, in + s), 1, 5, Math.max(in, in + s), 2, 6, 0);
            Kit.ring(v, x0, z0, x1, z1, 1, tall, 'v');
            Kit.parapet(v, x0 - 1, z0 - 1, x1 + 1, z1 + 1, tall + 1, "crenels");
            v.box(x0 + 1, tall, z0 + 1, x1 - 1, tall, z1 - 1, FLOOR);
            v.box(x0 + 2, tall, z0 + 2, x1 - 2, tall, z1 - 2, 0);
        }
        int a = mid - half, b = mid + half;
        v.box(a, 1, z0 + 2, b, curtain, z1 - 2, WALL);
        v.opening(Solid.arch(mid + 0.5, 6.5, -1, 4.2, half + 0.5, 0.12, 99, false), 1.15, WALL, a, 0, z0 + 1, b, curtain - 1, z1 - 1);
        for (int x = a; x <= b; x++) {
            v.set(x, curtain, z1 - 1, stairTop(TRIM, 3));
            v.set(x, curtain, z0 + 1, stairTop(TRIM, 1));
            v.put(x, curtain + 1, z1 - 2, WALL);
            if (Math.abs(x - mid) % 2 == 0) v.put(x, curtain + 2, z1 - 2, WALL);
            v.set(x, curtain + 1, z0 + 2, of(WALL, SLAB));
        }
        if (stone(v.get(mid, curtain - 1, z1 - 2))) v.put(mid, curtain - 1, z1 - 2, GLYPH);
    }
}
