package com.esoterra.spires.city;

/** What has laid itself over the streets since the city's people left: dunes where the land has sand, elsewhere the earth of a thousand autumns. */
final class Mantle {
    private final City c;
    private final Noise broad, small, fine;
    /** The way the wind blows. */
    private final double wx, wz;

    /** @param wind the way the land's own wind blows; null for any */
    Mantle(City c, long seed, double[] wind) {
        Rand r = new Rand(seed);
        this.c = c;
        this.broad = new Noise(r.next());
        this.small = new Noise(r.next());
        this.fine = new Noise(r.next());
        double a = r.unit() * 2 * Math.PI;
        this.wx = wind == null ? Math.cos(a) : wind[0];
        this.wz = wind == null ? Math.sin(a) : wind[1];
    }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    /**
     * How deep sand lies over the ground at a column, in rows. Dunes run through the city across the wind, slow up one side and steep down the other,
     * as if there were no walls in it; between two of them the old streets show here and there. They run out where the desert ends.
     */
    double sand(double x, double z) {
        if (!c.veil.buries()) return 0;
        double o = c.outside(x, z);
        if (o > RIM + RAGGED) return 0;
        double share = c.cover.sand(x, z);
        if (share <= 0) return 0;
        double u = (x - c.cx) * wx + (z - c.cz) * wz, v = (z - c.cz) * wx - (x - c.cx) * wz;
        double p = u / 58 + 0.62 * broad.at(v / 75, u / 150) + 0.12 * small.at(x / 24, z / 24), f = p - Math.floor(p);
        double crest = f < 0.7 ? smooth(f / 0.7) : smooth(1 - (f - 0.7) / 0.3);
        double tall = Math.max(1, 6 + 5.5 * broad.at(x / 88 + 40, z / 88));
        double deep = 5.1 + 2.7 * broad.rough(x / 64 - 11, z / 64 + 5) + 0.7 * small.rough(x / 17, z / 17);
        // the wind sweeps round the great building in the middle
        deep *= 1 - 0.35 * Math.exp(-Solid.sq(c.share(x, z) / 0.3));
        double d = (Math.max(0.5, deep) + tall * crest) * share;
        // outside the walls they run out into the desert's own, in tongues and bays and not along a line
        o += RAGGED * Math.max(-1, Math.min(1, 1.2 * broad.rough(x / 41 + 91, z / 41 - 38) + 0.1 * small.rough(x / 9, z / 9)));
        return d * smooth((RIM - Math.max(-4, o)) / (RIM + 4));
    }

    /** How far outside the walls the city's sand comes to an end, and how much farther or less far here and there. */
    static final double RIM = 26, RAGGED = 12;

    /** The height of the sand's top at a column, as {@link City#level}; far under everything where there is none. */
    double top(int x, int z) {
        double d = sand(x + 0.5, z + 0.5);
        if (d <= 0) return -9999;
        byte u = c.use(x, z);
        double g = c.drawn(x, z);
        if (u == City.WILD) return c.land(x, z) + d;
        if (u == City.TERRACE || u == City.STAIR || u == City.POOL) {
            // up there only what the wind carried over the edge
            double l = c.level(x, z);
            return Math.max(g + d, l + Math.max(0, 0.42 * d - 1.5));
        }
        // broad streets are swept in the middle
        if (u == City.AVENUE || u == City.STREET || u == City.SQUARE) d *= 1 - (u == City.AVENUE ? 0.45 : 0.2) * (1 - Solid.sq(c.aside(x, z)));
        return g + d;
    }

    /**
     * How much earth has gathered on the ground at a column, in rows: next to nothing in the middle of a broad street, a step or two along the walls and
     * in the lanes, more in courts and rooms nobody swept. Less than nothing: the old ground lies bare.
     */
    double earth(int x, int z) {
        byte u = c.use(x, z);
        double n = 0.95 * broad.rough(x / 13.0, z / 13.0) + 0.35 * fine.at(x / 3.7, z / 3.7), s = c.share(x + 0.5, z + 0.5), lush = c.cover.lush(x, z);
        // leaves and grass make earth in a green land, and in a bare one the wind and the rare rain carry the ground itself about
        double g = 0.55 * (lush - 0.5) + 1.6 * Math.max(0, 0.3 - lush) + 0.35 * s;
        double e = Solid.sq(Math.min(1, c.aside(x, z)));
        return switch (u) {
            case City.AVENUE -> 0.75 * e + n + g - 0.75;
            case City.STREET -> 0.7 * e + n + g - 0.45;
            case City.LANE -> 0.4 * e + n + g - 0.05;
            case City.SQUARE -> n + g - 0.35;
            case City.YARD -> 0.75 + 0.8 * n + g;
            case City.GAP -> 2.4 + 2.2 * n + g;
            case City.FLOOR -> 0.35 + 1.1 * n + g;
            case City.TERRACE -> n + g - 0.45;
            default -> -1;
        };
    }

    /** How high snow has blown up over what the sky lays down evenly, in eighths of a block: against the walls and in the lee, not in the open. */
    int snow(int x, int z, double lee) {
        if (!c.cover.snow(x, z)) return 0;
        double d = 1.4 + 4.6 * broad.rough(x / 9.0, z / 9.0) + 1.1 * lee + 1.2 * fine.at(x / 3.1, z / 3.1);
        return (int) Math.max(0, Math.min(7, Math.round(d)));
    }

    /** Roughness of the ground where walls stand on it, -1 to 1. */
    double rough(double x, double y, double z) { return fine.rough(x / 4.5, y / 3.5, z / 4.5); }
}
