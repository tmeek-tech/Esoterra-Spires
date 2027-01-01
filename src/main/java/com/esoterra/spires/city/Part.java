package com.esoterra.spires.city;

/**
 * What a block of a city is, before any land gives it a stone: its part in the building, its shape and its wear, in one int.
 * <pre>
 *   bits 0-7    which eighths of the block are filled (x | z << 1 | y << 2), or what the kind says
 *   bits 8-11   the kind of shape
 *   bits 12-17  the part
 *   bits 18-20  the wear
 *   bits 21-24  which of the land's stones, set when a building is laid: 0 for the great buildings', 1 to 8 for a house
 * </pre>
 * The game makes stone of it by the land's palette; the offline look by a table of its own.
 */
public final class Part {
    private Part() {}

    // ------------------------------------------------------------------------------------------------ parts
    /** Take away whatever is there. */
    public static final int VOID = 1;
    /** Dressed facing stone; the rougher stone behind it, bared where the facing fell. */
    public static final int WALL = 2, CORE = 3;
    /** Arch rings, cornices, sills; the heavy courses at the foot. */
    public static final int TRIM = 4, BASE = 5;
    public static final int COLUMN = 6;
    /** Domes' and spires' tiles, and the ribs between them. */
    public static final int ROOF = 7, RIB = 8;
    public static final int FLOOR = 9, PAVE = 10, INLAY = 11;
    /** A carved block, a block cut with a sign, one that still gives light. */
    public static final int ORN = 12, GLYPH = 13, LAMP = 14;
    /** Stone lattice in a window; glass left in one. */
    public static final int TRACERY = 15, GLASS = 16;
    public static final int WATER = 17, SOIL = 18, RUBBLE = 19, MOSS = 20, GRAVEL = 21;
    /** Bronze gone green: rings, finials, statues. */
    public static final int METAL = 22;
    public static final int LEAF = 23, LOG = 24, IVY = 25, TRAIL = 26, LILY = 27;
    /** Grass or fern, and a flower: of the kinds that grow in the land there. */
    public static final int TUFT = 28, BLOOM = 29;
    public static final int STATUE = 31;
    /** The thin skin of a vault, which was the first of the stone to fall. */
    public static final int WEB = 32;
    /** What lies under the turf there. ({@link #SOIL} is the land's own turf, sand or snow.) */
    public static final int EARTH = 35;
    /** The plain slates and slabs of common roofs. */
    public static final int TILE = 36;
    /** Roots of living trees, that run down over the stones. */
    public static final int ROOT = 37;
    /** What the wind heaped up: sand, and snow. Both by eighths of a block ({@link #LAYER}). */
    public static final int DRIFT = 38, SNOW = 39;
    /** In the cities below: a small thing that stands there as it is ({@link Fix}); the rock of the place, where there is none; sculk, and its veins. */
    public static final int FIX = 40, NATIVE = 41, SCULK = 42, VEIN = 43;
    public static final int PARTS = 44;

    // ------------------------------------------------------------------------------------------------ kinds
    public static final int OCT = 0, POST = 1, PANE = 2, PILLAR = 3, FACES = 4, CARPET = 5, PLANT = 6, WAY = 7, LAYER = 8, THING = 9;

    // ------------------------------------------------------------------------------------------------ wear
    public static final int SOUND = 0, CRACKED = 1, MOSSY = 2, WORN = 3;

    public static final int FULL = 255, SLAB = 15, SLAB_TOP = 240;

    public static int of(int part) { return part << 12 | FULL; }

    public static int of(int part, int mask) { return part << 12 | mask; }

    public static int of(int part, int kind, int arg) { return part << 12 | kind << 8 | arg; }

    public static int part(int c) { return c >> 12 & 63; }

    public static int kind(int c) { return c >> 8 & 15; }

    public static int arg(int c) { return c & 255; }

    public static int wear(int c) { return c >> 18 & 7; }

    /** Which of the land's stones: 0 the great buildings', 1 to 8 a house's. */
    public static int tint(int c) { return c >> 21 & 15; }

    public static int tinted(int c, int tint) { return c & ~(15 << 21) | tint << 21; }

    /** What grows, and gives way to stone wherever the two meet. */
    public static boolean grown(int c) {
        int p = part(c);
        return p >= LEAF && p <= BLOOM || p == ROOT || p == MOSS && kind(c) != OCT;
    }

    public static int worn(int c, int wear) { return c & ~(7 << 18) | wear << 18; }

    public static int as(int c, int part) { return c & ~(63 << 12) | part << 12; }

    /** Masonry: what stands by standing on something. */
    public static boolean stone(int c) {
        int p = part(c);
        return p >= WALL && p <= GLASS || p == METAL || p == STATUE || p == RUBBLE || p == WEB || p == TILE;
    }

    public static boolean open(int c) {
        int p = part(c);
        return p == 0 || p == VOID;
    }

    /** Whether a block fills its whole space with stone. */
    public static boolean whole(int c) { return stone(c) && kind(c) == OCT && arg(c) == FULL || part(c) == MOSS || part(c) == SOIL; }

    // ------------------------------------------------------------------------------------------------ directions: 0 east, 1 south, 2 west, 3 north
    public static final int[] DX = {1, 0, -1, 0}, DZ = {0, 1, 0, -1};
    /** The eighths on each side of a block, in its lower half (<< 4 for the upper). */
    private static final int[] SIDE = {0b1010, 0b1100, 0b0101, 0b0011};

    /** A stair, its high side toward {@code dir}. */
    public static int stair(int part, int dir) { return of(part, SLAB | SIDE[dir & 3] << 4); }

    /** An upside-down stair, its whole side toward {@code dir}. */
    public static int stairTop(int part, int dir) { return of(part, SLAB_TOP | SIDE[dir & 3]); }

    // ------------------------------------------------------------------------------------------------ the shapes stone comes in
    /** For every set of eighths the nearest shape there is a block for: whole, slab, stair or a stair's corner, or none. */
    public static final int[] NEAREST = new int[256];
    /** Whether a set of eighths is one of those shapes. */
    public static final boolean[] SHAPE = new boolean[256];

    static {
        double[] cost = new double[256];
        java.util.Arrays.fill(cost, -1);
        cost[0] = 0;
        cost[255] = 0;
        cost[SLAB] = 0.15;
        cost[SLAB_TOP] = 0.2;
        for (int d = 0; d < 4; d++) {
            cost[SLAB | SIDE[d] << 4] = 0.3;
            cost[SLAB_TOP | SIDE[d]] = 0.35;
        }
        for (int i = 0; i < 4; i++) {
            cost[SLAB | 1 << i + 4] = 0.6;
            cost[SLAB_TOP | 1 << i] = 0.65;
            cost[SLAB | (15 & ~(1 << i)) << 4] = 0.6;
            cost[SLAB_TOP | 15 & ~(1 << i)] = 0.65;
        }
        for (int m = 0; m < 256; m++) {
            SHAPE[m] = cost[m] >= 0 && m != 0;
            double best = 99;
            for (int v = 0; v < 256; v++) {
                if (cost[v] < 0) continue;
                // a missing eighth shows more than one too many
                double c = Integer.bitCount(m & ~v) * 1.1 + Integer.bitCount(v & ~m) + cost[v] * 0.5;
                if (c < best) {
                    best = c;
                    NEAREST[m] = v;
                }
            }
            // an upright half or quarter has no block of its own, and slabs in its place would read as a comb: whole or nothing
            if ((m & 15) == m >> 4) NEAREST[m] = Integer.bitCount(m) >= 4 ? FULL : 0;
        }
    }

    // ------------------------------------------------------------------------------------------------ turning
    /** A set of eighths a quarter turn clockwise, seen from above (east to south). */
    static int turnMask(int m) {
        int r = 0;
        for (int i = 0; i < 8; i++) {
            if ((m >> i & 1) == 0) continue;
            int x = i & 1, z = i >> 1 & 1, y = i >> 2;
            r |= 1 << ((1 - z) | x << 1 | y << 2);
        }
        return r;
    }

    /** A block a quarter turn clockwise. */
    public static int turn(int c) {
        return switch (kind(c)) {
            case OCT -> c & ~255 | turnMask(c & 255);
            // faces: bit 0 east, 1 south, 2 west, 3 north; bit 4 the ceiling
            case FACES -> c & ~255 | c & 0xF0 | (c << 1 | c >> 3 & 1) & 15;
            case PILLAR -> (c & 255) == 1 ? c & ~255 | 2 : (c & 255) == 2 ? c & ~255 | 1 : c;
            case WAY -> c & ~3 | (c + 1) & 3;
            case THING -> Fix.turned(c);
            default -> c;
        };
    }

    /** A block mirrored east to west. */
    public static int mirror(int c) {
        return switch (kind(c)) {
            case OCT -> {
                int m = c & 255;
                yield c & ~255 | (m & 0x55) << 1 | (m & 0xAA) >> 1;
            }
            case FACES -> c & ~5 | (c & 1) << 2 | (c & 4) >> 2;
            case WAY -> (c & 1) == 0 ? c ^ 2 : c;
            case THING -> Fix.mirrored(c);
            default -> c;
        };
    }
}
