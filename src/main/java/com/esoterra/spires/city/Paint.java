package com.esoterra.spires.city;

import static com.esoterra.spires.city.Part.*;

/**
 * Lays a city's ground, its wall and its buildings, a column at a time, into whatever takes blocks: the game's world, or the offline look.
 * Every choice is the plan's or a hash of the place, so a city comes out the same whichever part of it is made first.
 */
public final class Paint {
    /** Takes a block ({@link Part}); {@link Part#VOID} for nothing at all. */
    public interface Sink {
        void set(int x, int y, int z, int code);

        /** Whether nothing stands there but what gives way: air, grass, snow. True for every column that is not its own to fill. */
        boolean open(int x, int y, int z);

        /** Whether water stands there. */
        default boolean wet(int x, int y, int z) { return false; }

        /** Whether what stands there has a whole top for something to lie on: no stair, no half block. */
        default boolean firm(int x, int y, int z) { return true; }

        /** How far the land's own sand reaches over its top block in a column nobody built on, in rows: where its steps are finer than a block. */
        default double fine(int x, int z) { return 0; }
    }

    private Paint() {}

    /** The row the city's ground tops out in at a column, and whether a half block lies over that. */
    static int row(double level) { return (int) Math.floor(level + 0.25); }

    static boolean half(double level) { return level - Math.floor(level + 0.25) >= 0.25; }

    /** Lays a block as the land there lets it be: no moss on the stones of a dry land, turf where the land has little moss, and nothing that climbs in a desert. */
    private static void lay(City c, Sink out, int x, int y, int z, int code) {
        if (Part.wear(code) == MOSSY && !c.damp(x, y, z)) code = worn(code, Rand.unit(c.seed ^ 61, x, y, z) < 0.3 ? CRACKED : SOUND);
        if (part(code) == MOSS && !c.mossy(x, z)) {
            if (kind(code) != OCT) return;
            code = of(SOIL);
        }
        if ((part(code) == IVY || part(code) == TRAIL) && c.dry(x, z)) return;
        out.set(x, y, z, code);
    }

    /** The row one stands on at a column: the ground's, or what the city laid over it. */
    public static int top(City c, int x, int z) {
        return c.use(x, z) == City.POOL ? row(c.level(x, z)) - 3 : row(c.level(x, z));
    }

    // ================================================================================================ the ground

    /**
     * Lays one column of the city's ground.
     *
     * @param h the top block of the land as it is there now
     */
    public static void ground(City c, int x, int z, int h, Sink out) {
        byte u = c.use(x, z);
        double[] w = c.wall(x, z);
        if (u == City.WILD) {
            if (w != null) wall(c, x, z, h, w, out);
            else beyond(c, x, z, h, out);
            creep(c, x, z, h, w, out);
            return;
        }
        double t = c.level(x, z);
        int y = row(t);
        boolean half = half(t);
        // the land cut down or filled up to it
        for (int k = h; k > y; k--) lay(c, out, x, k, z, of(VOID));
        for (int k = Math.min(h, y - 1) + (h >= y ? 1 : 0); k < y; k++) if (k > h) lay(c, out, x, k, z, of(EARTH));
        if (u == City.POOL) {
            lay(c, out, x, y, z, of(VOID));
            lay(c, out, x, y - 1, z, of(WATER));
            lay(c, out, x, y - 2, z, of(WATER));
            lay(c, out, x, y - 3, z, worn(of(PAVE), Rand.unit(c.seed, x, z) < 0.4 ? MOSSY : SOUND));
            if (!c.dry(x, z) && Rand.unit(c.seed ^ 5, x / 2, z / 2) < 0.16 && Rand.unit(c.seed ^ 6, x, z) < 0.6) lay(c, out, x, y, z, of(LILY, PLANT, 0));
            return;
        }
        double p = c.paved(x, z);
        int top = of(SOIL);
        if (p > 0) {
            int part = PAVE;
            // the old pattern of the great squares, wherever nobody has patched it since
            if (u == City.SQUARE || u == City.TERRACE) part = (Math.floorMod(x - c.cx, 8) == 0 || Math.floorMod(z - c.cz, 8) == 0) && c.mantle.rough(x * 0.3, 7, z * 0.3) > -0.12 ? TRIM : u == City.TERRACE ? FLOOR : PAVE;
            else if (u == City.STAIR) part = FLOOR;
            top = worn(of(part), p < 0.12 ? (Rand.unit(c.seed ^ 9, x, z) < 0.6 ? MOSSY : CRACKED) : wear(c, x, 0, z, 9, 0.2));
        } else if (p > -0.07) top = Rand.unit(c.seed ^ 11, x, z) < 0.6 ? of(MOSS) : c.dry(x, z) ? of(SOIL) : of(GRAVEL);
        // and here and there it has sunk
        boolean sunk = c.veil == Veil.GREEN && p > 0 && !half && (u == City.SQUARE || u == City.TERRACE) && c.mantle.rough(x * 0.4, 3, z * 0.4) < -0.36;
        lay(c, out, x, y, z, sunk ? top & ~255 | SLAB : top);
        if (half && p > 0) lay(c, out, x, y + 1, z, top & ~255 | SLAB);
        // whatever holds the ground up where it drops away: nobody took much trouble over it, and roots and frost have been at it since
        int low = y;
        for (int q = 0; q < 4; q++) low = Math.min(low, top(c, x + DX[q], z + DZ[q]));
        boolean fine = u == City.TERRACE || u == City.STAIR;
        if (low < y - 1 || u == City.TERRACE && low < y || u == City.FLOOR && low < y) {
            for (int k = low - 1; k < y; k++) {
                double n = c.mantle.rough(x, k, z), m = Rand.unit(c.seed ^ 12, x, k, z);
                int part = fine ? n < -0.42 ? RUBBLE : k <= low + 1 ? BASE : k == y - 1 && n > -0.2 ? TRIM : n < -0.12 ? CORE : WALL
                        : n < -0.38 ? EARTH : n < -0.05 ? RUBBLE : m < 0.3 ? BASE : CORE;
                lay(c, out, x, k, z, part == EARTH ? of(EARTH) : worn(of(part), wear(c, x, k, z, 13, part == BASE ? 0.5 : 0.35)));
            }
            if (u == City.TERRACE) lay(c, out, x, y, z, worn(of(c.mantle.rough(x, y, z) < -0.3 ? CORE : TRIM), wear(c, x, y, z, 14, 0.25)));
        }
        // a rail along the terrace's edge, with gaps where it fell
        if (u == City.TERRACE && low < y - 1) {
            boolean stair = false;
            for (int q = 0; q < 4; q++) stair |= c.use(x + DX[q], z + DZ[q]) == City.STAIR;
            double gone = Rand.unit(c.seed ^ 15, Math.floorDiv(x + z, 7), Math.floorDiv(x - z, 7));
            if (!stair && gone < 0.42) {
                boolean post = Math.floorMod(x + z - c.cx - c.cz, 6) == 0;
                lay(c, out, x, y + 1, z, post ? of(TRIM) : of(TRIM, POST, 0));
                lay(c, out, x, y + 2, z, of(TRIM, SLAB));
            }
        }
        if (u != City.TERRACE && u != City.STAIR && u != City.FLOOR) foot(c, x, z, y, out);
        if (w != null) wall(c, x, z, y, w, out);
        creep(c, x, z, y, w, out);
    }

    /** How a stone wears: in patches, moss where it is damp and cracks where the frost got in, not one stone here and one there. */
    private static int wear(City c, int x, int y, int z, int salt, double damp) {
        double m = c.worn.rough((x + salt * 37) / 4.6, y / 4.6, (z - salt * 23) / 4.6), n = Rand.unit(c.seed ^ salt, x, y, z);
        if (m > 0.62 - damp * (0.6 + 0.8 * c.cover.lush(x, z)) && n < 0.85) return MOSSY;
        return m < -0.34 && n < 0.6 || n < 0.035 ? CRACKED : SOUND;
    }

    /** At the foot of the citadel's wall: a sloping course where it has not sunk, and here and there a pier somebody propped it up with. */
    private static void foot(City c, int x, int z, int y, Sink out) {
        for (int q = 0; q < 4; q++) {
            int nx = x + DX[q], nz = z + DZ[q];
            if (c.use(nx, nz) != City.TERRACE) continue;
            int t = top(c, nx, nz);
            if (t - y < 3) return;
            for (int e = -1; e <= 1; e += 2) if (c.use(x + DZ[q] * e, z + DX[q] * e) == City.STAIR) return;
            int along = (q & 1) == 0 ? z - c.cz : x - c.cx;
            int block = Math.floorDiv(along, 9);
            if (Math.floorMod(along, 9) - 2 == (int) (Rand.unit(c.seed ^ 19, block, q) * 5) && Rand.unit(c.seed ^ 20, block, q) < 0.6) {
                int up = t - (int) (Rand.unit(c.seed ^ 24, block, q) * 3);
                for (int k = y + 1; k < up; k++) lay(c, out, x, k, z, worn(of(k < y + 3 ? BASE : CORE), wear(c, x, k, z, 17, 0.4)));
                lay(c, out, x, up, z, stair(CORE, q));
            } else if (c.mantle.rough(x, y, z) > -0.1) lay(c, out, x, y + 1, z, worn(stair(BASE, q), wear(c, x, y, z, 18, 0.5)));
            return;
        }
    }

    /** Ivy on the faces of the city wall, from its head down as far as it has got. */
    private static void creep(City c, int x, int z, int y, double[] here, Sink out) {
        if (c.dry(x, z) || here != null && Math.abs(here[1]) <= 2.55 || Math.abs(c.outside(x + 0.5, z + 0.5)) > 9) return;
        for (int q = 0; q < 4; q++) {
            int nx = x + DX[q], nz = z + DZ[q];
            double[] w = c.wall(nx, nz);
            if (w == null || Math.abs(w[1]) > 2.55) continue;
            int head = row(c.level(nx, nz)) + (int) Math.floor(w[0]) - 1;
            double g = 0.7 * c.drift.rough((x + z) / 6.0, (x - z) / 6.0) + 0.8 * (c.cover.lush(x, z) - 0.25) + 0.3 * (Rand.unit(c.seed ^ 25, x, z) - 0.5);
            int len = (int) (g * 15 * (0.35 + 0.65 * Rand.unit(c.seed ^ 26, x, z)));
            for (int k = head; k > head - len && k > y + 3; k--) lay(c, out, x, k, z, of(IVY, FACES, 1 << q));
            return;
        }
    }

    /** One column of the city wall. */
    private static void wall(City c, int x, int z, int y, double[] w, Sink out) {
        double top = w[0], off = w[1], s = w[2], left = w[3];
        int rows = (int) Math.floor(top);
        if (Math.abs(off) > 2.55 && (off < 0 || rows < 3)) return;
        for (int k = -3; k <= 0; k++) if (rows > 0) lay(c, out, x, y + k, z, of(CORE));
        boolean face = Math.abs(off) > 1.5, foot = off > 2.55;
        for (int k = 1; k <= rows; k++) {
            if (foot && k > 2) break;
            double n = Rand.unit(c.seed ^ 21, x / 2, (y + k) / 2, z / 2), m = Rand.unit(c.seed ^ 22, x, y + k, z);
            int part = foot || k <= 2 && off > 0 ? BASE : face ? (n < 0.18 + 0.4 * (1 - left) ? CORE : WALL) : CORE;
            if (k == 11 && Math.abs(off) <= 1.5) part = FLOOR;
            if (k == 10 && face && left >= 0.98) part = TRIM;
            lay(c, out, x, y + k, z, worn(of(part), k < 4 && m < 0.45 ? MOSSY : m < 0.14 ? CRACKED : m < 0.24 ? MOSSY : SOUND));
        }
        if (left >= 0.98 && rows == 11 && face && !foot) {
            if (off > 0) {
                lay(c, out, x, y + 12, z, of(WALL));
                if (Math.floorMod((int) Math.floor(s), 4) < 2) lay(c, out, x, y + 13, z, of(WALL));
            } else lay(c, out, x, y + 12, z, of(WALL, SLAB));
        } else if (rows > 0 && !foot) {
            double f = top - rows;
            if (f > 0.5) lay(c, out, x, y + rows + 1, z, worn(of(face ? WALL : CORE, SLAB), MOSSY));
            else if (rows > 2 && Rand.unit(c.seed ^ 23, x / 2, z / 2) < 0.14) lay(c, out, x, y + rows + 1, z, of(MOSS, CARPET, 0));
        }
    }

    // ================================================================================================ outside the walls

    /** How far under its place in the plan the ground may lie and still bear what stands outside the walls. Deeper down is the floor of a hole that the plan knows nothing of. */
    private static final int HOLE = 7;

    /** One column of what lies outside the walls, but for the ruins there, which are buildings like others: old roads, the outer wall and the stones that came off it. */
    private static void beyond(City c, int x, int z, int h, Sink out) {
        // where a hole opened in the land, what stood there went down with it
        if (h < c.land(x, z) - HOLE) return;
        Outskirts o = c.outskirts();
        int at = o.at(x, z), what = at & Outskirts.WHAT, up = o.up(x, z);
        if (out.wet(x, h + 1, z)) return;
        double u = Rand.unit(c.seed ^ 81, x, z);
        switch (what) {
            case Outskirts.ROAD, Outskirts.KERB -> {
                // it went in stretches: here the stones lie as they were laid, there the turf has them
                double gone = 0.5 + 0.66 * c.worn.rough(x / 8.0 + 211, z / 8.0 - 97), left = 0.16 + 0.0084 * up;
                if (gone > left) {
                    if (gone < left + 0.13 && u < 0.5) lay(c, out, x, h, z, of(u < 0.3 ? GRAVEL : EARTH));
                    return;
                }
                if (u < 0.05 + 0.2 * (gone / left) * (1 - 0.01 * up)) return;
                if (what == Outskirts.ROAD) lay(c, out, x, h, z, worn(of(PAVE), wear(c, x, 0, z, 82, 0.3)));
                else {
                    lay(c, out, x, h, z, worn(of(u < 0.6 ? TRIM : BASE), wear(c, x, 0, z, 83, 0.4)));
                    if (up > 45 && gone < 0.55 * left && out.open(x, h + 1, z)) lay(c, out, x, h + 1, z, of(TRIM, SLAB));
                }
            }
            case Outskirts.PATH -> {
                if (u < 0.34) lay(c, out, x, h, z, of(GRAVEL));
                else if (u < 0.56) lay(c, out, x, h, z, of(EARTH));
                else if (u < 0.68) lay(c, out, x, h, z, worn(of(PAVE), u < 0.62 ? MOSSY : CRACKED));
            }
            case Outskirts.LINE -> lay(c, out, x, h, z, worn(of(u < 0.5 ? BASE : u < 0.8 ? CORE : RUBBLE), wear(c, x, 0, z, 84, 0.5)));
            case Outskirts.STREWN -> strewn(c, x, z, h, up, out);
            case Outskirts.FOOT -> {
                lay(c, out, x, h, z, of(CORE));
                lay(c, out, x, h + 1, z, worn(of(BASE, u < 0.3 ? SLAB : FULL), wear(c, x, h, z, 85, 0.5)));
            }
            case Outskirts.FACE, Outskirts.HEART, Outskirts.LOW -> outer(c, x, z, h, at, up, out);
            default -> {}
        }
        if (what != Outskirts.FACE && what != Outskirts.HEART && what != Outskirts.RUIN) climb(c, o, x, z, h, out);
    }

    /** Stones that came off the outer wall, {@code half} half blocks deep. */
    private static void strewn(City c, int x, int z, int h, int half, Sink out) {
        for (int k = 0; k < half; k += 2) {
            int y = h + 1 + k / 2;
            boolean slab = half - k == 1, last = k + 2 >= half;
            double n = Rand.unit(c.seed ^ 86, x / 2, z / 2), m = Rand.unit(c.seed ^ 87, x, y, z);
            if (!out.open(x, y, z)) continue;
            if (last && !slab && k > 0 && n < 0.34) lay(c, out, x, y, z, of(SOIL));
            else lay(c, out, x, y, z, worn(slab ? of(m < 0.16 ? WALL : RUBBLE, SLAB) : last && m < 0.34 ? stair(RUBBLE, (int) (m * 400) & 3) : of(m < 0.1 ? TRIM : m < 0.22 ? WALL : m < 0.3 ? CORE : RUBBLE), m > 0.66 ? MOSSY : SOUND));
        }
    }

    /** One column of the outer wall: lower than the city's own, rougher, and with more of its face gone. */
    private static void outer(City c, int x, int z, int h, int at, int up, Sink out) {
        int what = at & Outskirts.WHAT;
        boolean low = what == Outskirts.LOW, face = what == Outskirts.FACE, outward = (at & Outskirts.OUTER) != 0, whole = (at & Outskirts.WALK) != 0;
        int half = low ? 2 * h + up : up, top = Math.floorDiv(half, 2);
        for (int k = h - 2; k <= Math.min(h, top); k++) lay(c, out, x, k, z, of(CORE));
        for (int y = h + 1; y <= top; y++) {
            double n = Rand.unit(c.seed ^ 88, x / 2, y / 2, z / 2), m = c.mantle.rough(x * 0.8, y, z * 0.8);
            int part = y <= h + 2 && (face || low) ? n < 0.7 ? BASE : CORE : !face && !low ? CORE : n + 0.5 * m < 0.34 ? CORE : n + 0.5 * m < 0.46 ? RUBBLE : WALL;
            // a course of longer stones, as high all along as the ground let them lay it
            if (face && top - y == 3 && whole) part = TRIM;
            if (whole && y == top && !face) part = FLOOR;
            lay(c, out, x, y, z, worn(of(part), wear(c, x, y, z, 89, y < h + 4 ? 0.55 : 0.25)));
        }
        if (top <= h) {
            lay(c, out, x, h, z, worn(of(BASE), wear(c, x, h, z, 89, 0.5)));
            return;
        }
        if (whole && face) {
            if (outward) {
                lay(c, out, x, top + 1, z, worn(of(WALL), wear(c, x, top + 1, z, 89, 0.2)));
                if ((at & Outskirts.MERLON) != 0) lay(c, out, x, top + 2, z, worn(of(WALL), wear(c, x, top + 2, z, 89, 0.2)));
            } else lay(c, out, x, top + 1, z, of(WALL, SLAB));
        } else if ((half & 1) != 0) lay(c, out, x, top + 1, z, worn(of(face || low ? WALL : CORE, SLAB), MOSSY));
        else if (Rand.unit(c.seed ^ 90, x / 2, z / 2) < 0.3) lay(c, out, x, top + 1, z, of(MOSS, CARPET, 0));
    }

    /** Ivy on the faces of the outer wall, from its head down. */
    private static void climb(City c, Outskirts o, int x, int z, int h, Sink out) {
        if (c.dry(x, z)) return;
        for (int q = 0; q < 4; q++) {
            int nx = x + DX[q], nz = z + DZ[q], at = o.at(nx, nz);
            if ((at & Outskirts.WHAT) != Outskirts.FACE) continue;
            int head = Math.floorDiv(o.up(nx, nz), 2);
            double g = 0.75 * c.drift.rough((x + z) / 6.0 + 50, (x - z) / 6.0) + 0.8 * (c.cover.lush(x, z) - 0.2) + 0.3 * (Rand.unit(c.seed ^ 25, x, z) - 0.5);
            int len = (int) (g * 13 * (0.35 + 0.65 * Rand.unit(c.seed ^ 26, x, z)));
            for (int k = head; k > head - len && k > h + 1 && out.open(x, k, z); k--) lay(c, out, x, k, z, of(IVY, FACES, 1 << q));
            return;
        }
    }

    // ================================================================================================ the buildings

    /**
     * The row the stones that fell from a building lie on in a column.
     *
     * @param h the top block of the land as it was there before the city's ground was laid
     */
    public static int heapFoot(City c, Lot.Built b, int x, int z, int h) {
        int ground = c.use(x, z) == City.WILD ? h : top(c, x, z);
        // only where the building has a floor there: round ones leave the corners of their drawing empty
        if (b.covers(x, z)) for (int y = b.lo(); y <= b.lot.y; y++) if (!open(b.at(x, y, z))) return Math.max(ground, b.lot.y);
        return ground;
    }

    /**
     * Lays what shows of a city from far off, in a square of land and no farther than {@code far} from the middle: the top of its ground or of the sand
     * on it, and the outsides of its buildings.
     */
    public static void outline(City c, java.util.List<Lot.Built> built, int x0, int z0, int x1, int z1, double far, Sink out) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                if (Math.hypot(x - c.cx, z - c.cz) > far || c.use(x, z) == City.WILD) continue;
                int y = seen(c, x, z), low = y;
                for (int q = 0; q < 4; q++) low = Math.min(low, seen(c, x + DX[q], z + DZ[q]));
                int code = c.sandy(x, z) ? of(DRIFT) : c.paved(x, z) > 0 && c.mantle.earth(x, z) < 0.25 ? of(PAVE) : of(SOIL);
                for (int k = Math.min(y, low + 1); k <= y; k++) out.set(x, k, z, code);
                for (Lot.Built b : built) if (b.covers(x, z)) outline(b, x, z, y, out);
            }
    }

    /** The row one would stand on in a column. */
    private static int seen(City c, int x, int z) {
        boolean wild = c.use(x, z) == City.WILD;
        int y = wild ? row(c.land(x, z)) : top(c, x, z);
        return c.sandy(x, z) ? Math.max(y, row(c.mantle.top(x, z))) : wild ? y : Math.max(y, row(c.level(x, z) + Math.max(0, c.mantle.earth(x, z))));
    }

    /**
     * What shows of a building in a column over the row {@code ground}: its stone, less what other stone shuts in, and of a house among houses only the
     * uppermost rows.
     */
    private static void outline(Lot.Built b, int x, int z, int ground, Sink out) {
        int from = Math.max(b.lo(), ground), left = b.lot.kind == Lot.Kind.HOUSE || b.lot.kind == Lot.Kind.PALACE ? 8 : 999;
        for (int y = b.hi(); y >= from && left > 0; y--) {
            int code = b.at(x, y, z);
            if (stone(code)) left--;
            if (!stone(code) || kind(code) != OCT && kind(code) != PILLAR && part(code) != METAL) continue;
            boolean shut = whole(b.at(x, y + 1, z)) && whole(b.at(x, y - 1, z));
            for (int q = 0; q < 4 && shut; q++) shut = whole(b.at(x + DX[q], y, z + DZ[q]));
            if (!shut) out.set(x, y, z, tinted(code, b.lot.tint));
        }
    }

    /** Lays the part of a building that stands in a column, its footing down to the ground, and the stones that fell round it. */
    public static void building(City c, Lot.Built b, int x, int z, int h, Sink out) {
        Lot l = b.lot;
        int y0 = l.y;
        int ground = c.use(x, z) == City.WILD ? h : top(c, x, z);
        if (l.outer && ground < y0 - HOLE) return;
        boolean in = b.covers(x, z), dry = c.dry(x, z), mossy = c.mossy(x, z);
        int first = Integer.MAX_VALUE;
        if (in) {
            for (int y = b.lo(); y <= b.hi(); y++) {
                int code = b.at(x, y, z);
                // in a dry land the water has long run out
                if (dry && part(code) == WATER) code = of(VOID);
                if (code == 0 || grown(code) && !out.open(x, y, z) || part(code) == LILY && dry) continue;
                lay(c, out, x, y, z, tinted(code, l.tint));
                if (first == Integer.MAX_VALUE && (stone(code) || l.outer && whole(code))) first = y;
            }
            // footing under what would stand on air
            if (first != Integer.MAX_VALUE && first <= y0 + 1 && first > ground + 1) for (int y = first - 1; y > ground; y--) {
                double n = c.mantle.rough(x, y, z);
                lay(c, out, x, y, z, tinted(worn(of(n < -0.2 ? RUBBLE : n < 0.2 ? CORE : BASE), Rand.unit(c.seed ^ 31, x, y, z) < 0.4 ? MOSSY : SOUND), l.tint));
            }
        }
        if (b.lies != null && in) lies(c, b, x, z, h, out);
        int heap = b.heap(x, z);
        if (heap <= 0) return;
        int base = heapFoot(c, b, x, z, h);
        if (c.use(x, z) == City.POOL || c.use(x, z) == City.FLOOR && !in) return;
        // what fell into the baths lies under the water
        if (in && (part(b.at(x, y0, z)) == WATER || part(b.at(x, y0 - 1, z)) == WATER)) return;
        for (int k = 0; k < heap; k += 2) {
            int y = base + 1 + k / 2;
            if (in && b.at(x, y, z) != 0) continue;
            boolean last = k + 2 >= heap, slab = heap - k == 1;
            double n = Rand.unit(c.seed ^ 41, x / 2, z / 2), m = Rand.unit(c.seed ^ 42, x, y, z);
            int code;
            if (last && !slab && n < 0.42 && !out.open(x, y - 1, z)) code = of(SOIL);
            else if (last && slab && n < 0.42 && mossy) code = of(MOSS, CARPET, 0);
            else code = worn(of(m < 0.12 ? TRIM : m < 0.26 ? WALL : RUBBLE, slab ? SLAB : FULL), m > 0.7 ? MOSSY : SOUND);
            if (!out.open(x, y, z)) continue;
            lay(c, out, x, y, z, tinted(code, l.tint));
        }
    }

    /** Lays what lies about a ruin outside the walls in a column: each stone on the ground there, or on the floor if the ruin has one. */
    private static void lies(City c, Lot.Built b, int x, int z, int h, Sink out) {
        Lot l = b.lot;
        int base = heapFoot(c, b, x, z, h);
        if (b.at(x, l.y + 1, z) != 0 || b.at(x, l.y + 2, z) != 0 || out.wet(x, base + 1, z)) return;
        boolean any = false;
        for (int r = b.lies.lo; r <= b.lies.hi; r++) {
            int code = b.lies.get(x - l.x0, r, z - l.z0);
            if (code == 0 || r > 0 && part(code) != VOID && !out.open(x, base + r, z)) continue;
            any = true;
            lay(c, out, x, base + r, z, tinted(code, l.tint));
        }
        if (any || b.at(x, l.y, z) != 0) return;
        // where a land has sand, the wind has laid some of it against whatever stands
        double sand = c.veil.buries() ? c.cover.sand(x, z) : 0;
        if (sand < 0.2 || c.mantle.sand(x + 0.5, z + 0.5) >= THIN || !out.open(x, base + 1, z)) return;
        int by = 0;
        for (int q = 0; q < 4; q++) if (stone(b.at(x + DX[q], base + 1, z + DZ[q])) || stone(b.lies.get(x + DX[q] - l.x0, 1, z + DZ[q] - l.z0))) by++;
        int thin = by == 0 ? 0 : (int) Math.round(sand * (2.5 + 4 * c.mantle.rough(x, 5, z) + by));
        if (thin > 0) lay(c, out, x, base + 1, z, of(DRIFT, LAYER, Math.min(7, thin)));
    }

    // ================================================================================================ what laid itself over it all

    /** How much earth slid down against a wall or a bank that stands over a column, in rows: more in some places than in others, nowhere level. */
    private static double slid(City c, int x, int z, double t) {
        double most = 0;
        for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) {
            if (i == 0 && k == 0) continue;
            double over = c.level(x + i, z + k) - t;
            if (over < 1.4 || c.use(x + i, z + k) == City.STAIR) continue;
            most = Math.max(most, Math.min(3.4, over - 0.4) - 1.15 * (Math.hypot(i, k) - 1));
        }
        return most <= 0 ? 0 : most * Math.max(0, 0.55 + 0.9 * c.mantle.rough(x * 0.8, 0, z * 0.8));
    }

    /** Sand thinner than this, in rows, is none: half of the thinnest layer. */
    private static final double THIN = 1 / 16.0;

    /**
     * Lays over one column what the years laid there: earth with all that grows in it, or sand over the streets, through the windows and on the roofs.
     * Comes after the ground and every building in the column and in those beside it.
     *
     * @param h the top block of the land as it is there now
     * @param top the highest row anything of the city reaches in the column
     */
    public static void veil(City c, int x, int z, int h, int top, Sink out) {
        byte u = c.use(x, z);
        int y = u == City.WILD ? h : row(c.level(x, z));
        double d = c.mantle.sand(x + 0.5, z + 0.5);
        if (d >= THIN) {
            double level = c.mantle.top(x, z);
            if (u == City.WILD) {
                // outside the walls it lies on the land as that is, and evens it out the more the deeper it lies
                double own = h + out.fine(x, z), most = 0.6 * d;
                level = own + d + Math.max(-most, Math.min(most, c.land(x, z) - own));
            }
            sand(c, x, z, y, Math.max(top, y), level, out);
        } else if (u != City.WILD) earth(c, x, z, y, top, out);
    }

    private static void earth(City c, int x, int z, int y, int top, Sink out) {
        byte u = c.use(x, z);
        double t = c.level(x, z), slid = u == City.STAIR || u == City.AVENUE ? 0 : slid(c, x, z, t), e = u == City.STAIR ? -1 : Math.max(c.mantle.earth(x, z), slid);
        // a pool, a bath: what fell into it lies under the water
        if (out.open(x, y, z) || out.wet(x, y, z)) return;
        // where the ground is, or what stands on it: a street's half step, a building's floor
        int at = y;
        while (at < y + 2 && !out.open(x, at + 1, z)) at++;
        // a wall stands there, or a heap of stones, which the green has seen to
        if (at > y && !(half(t) && u != City.FLOOR && at == y + 1)) return;
        boolean roofed = false;
        if (u == City.FLOOR || u == City.LANE || u == City.STREET) for (int k = y + 3; k <= top && !roofed; k++) roofed = !out.open(x, k, z);
        if (roofed) e = e * 0.45 - 0.1;
        double n = Rand.unit(c.seed ^ 51, x, z), clump = c.drift.at(x / 6.5, z / 6.5), grow = 0.18 + 0.55 * c.cover.lush(x, z) + 0.25 * clump;
        int snow = roofed || u == City.STAIR ? 0 : c.mantle.snow(x, z, slid);
        if (e < 0.25) {
            // nothing lies on a half step: there would be air under it
            if (at > y || !out.firm(x, at, z)) return;
            if (snow > 1) lay(c, out, x, at + 1, z, of(SNOW, LAYER, snow));
            // the old stones, with grass in their joints and moss in the corners
            else if (!roofed && u != City.TERRACE && u != City.STAIR && n < 0.1 * grow) {
                lay(c, out, x, y, z, of(SOIL));
                lay(c, out, x, y + 1, z, of(TUFT, PLANT, 0));
            } else if (e > -0.25 && clump > 0.25 && n > 0.86) lay(c, out, x, at + 1, z, of(MOSS, CARPET, 0));
            return;
        }
        double up = t + e;
        int r = row(up);
        boolean half = half(up);
        if (!out.firm(x, at, z)) {
            if (r <= at) return;
            if (at == y) lay(c, out, x, y, z, of(EARTH));
        }
        for (int k = y + 1; k <= r; k++) if (k == at && at > y || out.open(x, k, z)) lay(c, out, x, k, z, k == r ? of(SOIL) : of(EARTH));
        // where it is thinner than a block it lies in the paving's place
        if (r == y && at == y) lay(c, out, x, y, z, of(SOIL));
        if (r < at || !out.open(x, r + 1, z)) return;
        if (snow > 1) lay(c, out, x, r + 1, z, of(SNOW, LAYER, Math.min(7, half ? snow + 3 : snow)));
        else if (half) lay(c, out, x, r + 1, z, of(SOIL, SLAB));
        else if (roofed && n > 0.12) return;
        else if (n < 0.62 * grow) lay(c, out, x, r + 1, z, of(TUFT, PLANT, 0));
        else if (n < 0.72 * grow) lay(c, out, x, r + 1, z, of(BLOOM, PLANT, 0));
        else if (n < 0.75 * grow && clump > 0) {
            // a bush
            lay(c, out, x, r + 1, z, of(LEAF));
            if (n * 977 % 1 < 0.4 && out.open(x, r + 2, z)) lay(c, out, x, r + 2, z, of(LEAF));
        } else if (clump < -0.3 && n > 0.9) lay(c, out, x, r + 1, z, of(MOSS, CARPET, 0));
    }

    /**
     * Sand, wherever the wind could carry it. Out of doors and in roofless rooms it lies as high as the dune there; under a roof it ran in through doors
     * and windows and lies lower; on what stands over the dunes there is a dusting of it in the corners.
     *
     * @param level how high the dune's top lies, as {@link City#level}
     */
    private static void sand(City c, int x, int z, int y, int top, double level, Sink out) {
        boolean wild = c.use(x, z) == City.WILD;
        // the dunes stop at the shore
        if (wild && out.wet(x, y + 1, z)) return;
        // the height of its top, counted from the foot of row 0
        double s = level + 1;
        int k = y, low = y;
        // a pool, a bath, a hole in a floor: filled where the dune goes over its rim, else with a little sand at the bottom of it if it is dry
        while (low > y - 8 && (out.open(x, low, z) || out.wet(x, low, z))) low--;
        boolean hollow = low < y && s <= y + 1.1;
        if (hollow) {
            int thin = Math.min(7, (int) Math.round(3 + 3 * c.mantle.rough(x, low, z)));
            if (thin > 0 && !out.wet(x, low + 1, z)) lay(c, out, x, low + 1, z, of(DRIFT, LAYER, thin));
        } else for (int j = low + 1; j <= y; j++) lay(c, out, x, j, z, of(DRIFT));
        for (int guard = 0; guard < 12 && k <= top + 1; guard++) {
            // up to the next room over what is solid
            while (k <= top && !out.open(x, k + 1, z)) k++;
            int roof = k + 1;
            while (roof <= top && out.open(x, roof, z)) roof++;
            boolean sky = roof > top;
            double n = c.mantle.rough(x * 0.7, k, z * 0.7), to;
            // half a block that a dune goes over is lost in it
            if (s > k + 1.1 && !(hollow && k == y) && !out.firm(x, k, z)) {
                if (k > y && !out.firm(x, k - 1, z)) {
                    if (sky) return;
                    k = roof;
                    continue;
                }
                lay(c, out, x, k, z, of(DRIFT));
            }
            if (s > k + 1.1 || wild && k == y) to = sky ? s : k + 1 + Math.min(roof - k - 1, s - k - 1) * Math.max(0.12, Math.min(0.96, 0.62 + 0.55 * n));
            else to = !flat(x, k, z, out) || hollow && k == y || !out.firm(x, k, z) ? k + 1 : k + 1 + (sky ? 0.42 : 0.1) * n + (corner(x, k + 1, z, out) ? 0.3 : -0.04);
            int full = (int) Math.floor(to), part = (int) Math.round((to - full) * 8);
            if (part == 8) {
                full++;
                part = 0;
            }
            for (int j = k + 1; j < full && j < roof; j++) lay(c, out, x, j, z, of(DRIFT));
            if (full > k && full < roof && part > 0 && out.open(x, full, z)) lay(c, out, x, full, z, of(DRIFT, LAYER, part));
            // where no thin layer lies on top something dry may stand
            if (part == 0 && sky && full > k + 1 && Rand.unit(c.seed ^ 62, x, z) < 0.1) lay(c, out, x, full, z, of(TUFT, PLANT, 0));
            if (sky) return;
            k = roof;
        }
    }

    /** Whether a surface is broad enough for sand to stay on it. */
    private static boolean flat(int x, int y, int z, Sink out) {
        int n = 0;
        for (int q = 0; q < 4; q++) if (!out.open(x + DX[q], y, z + DZ[q])) n++;
        return n >= 3;
    }

    /** Whether a wall stands beside a place, for sand to lie against. */
    private static boolean corner(int x, int y, int z, Sink out) {
        for (int q = 0; q < 4; q++) if (!out.open(x + DX[q], y, z + DZ[q])) return true;
        return false;
    }
}
