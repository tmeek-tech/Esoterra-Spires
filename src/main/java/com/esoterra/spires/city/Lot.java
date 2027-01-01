package com.esoterra.spires.city;

/** One building's place in a city: what stands there, how it is turned, on what ground, and how it fared. */
public final class Lot {
    public enum Kind {
        RINGS, DOME, MOUNT, BELFRY, TIERS, RAMP, TERRACES, TWINS, NEEDLE, NAVE, TEMPLE, ROTUNDA, THEATRE, BATHS, HOUSE, PALACE, GATE, WATCH, AQUEDUCT, PILLAR, FIGURE, COLONNADE, SPAN,
        THING,
        /** One of the ruins outside the walls ({@link Remains}): a is its shape, b and c are that shape's measures. */
        REMAIN
    }

    public final Kind kind;
    /** Its drawing's corner in the world, and its size there. */
    public final int x0, z0, w, d;
    /** The row its row 0 lies at. */
    public final int y;
    public final int turn;
    public final long seed;
    Age.Fate fate;
    /** What its kind asks for: sizes and heights. */
    final int a, b, c;
    /** The name of a small thing. */
    final String thing;
    /** Which of the land's stones it is built of: 0 for the great buildings', 1 to 8 for a house. */
    int tint;
    /** What the plan knows of it, if it is a house. */
    House house;
    /** Whether it stands outside the walls ({@link Outskirts}), on the land as that is. */
    boolean outer;

    Lot(Kind kind, int x0, int z0, int w, int d, int y, int turn, long seed, Age.Fate fate, int a, int b, int c, String thing) {
        this.kind = kind;
        this.x0 = x0;
        this.z0 = z0;
        this.w = w;
        this.d = d;
        this.y = y;
        this.turn = turn;
        this.seed = seed;
        this.fate = fate;
        this.a = a;
        this.b = b;
        this.c = c;
        this.thing = thing;
    }

    /** The building as it was when it was new, not yet turned. */
    static Vox draw(Kind kind, Rand r, int a, int b, int c, String thing) {
        return switch (kind) {
            case RINGS -> Great.rings(r, a);
            case DOME -> Great.dome(r, a);
            case MOUNT -> Great.mount(r, a, b);
            case BELFRY -> Towers.belfry(r, a, b);
            case TIERS -> Towers.tiers(r, a / 2.0, b);
            case RAMP -> Towers.ramp(r, a / 2.0, b);
            case TERRACES -> Towers.terraces(r, a, b);
            case TWINS -> Towers.twins(r, b);
            case NEEDLE -> Towers.needle(r, a, b);
            case NAVE -> Halls.nave(r, a);
            case TEMPLE -> Halls.temple(r, a, b, c);
            case ROTUNDA -> Halls.rotunda(r, a / 2.0, b);
            case THEATRE -> Halls.theatre(r, a, b);
            case BATHS -> Halls.baths(r, a);
            case HOUSE -> throw new IllegalArgumentException("a house is drawn by its own plan");
            case PALACE -> Homes.palace(r, a, b, c);
            case GATE -> Works.gate(r);
            case WATCH -> Works.watch(r, a == 1);
            case AQUEDUCT -> Works.aqueduct(a, b, c == 1);
            case PILLAR -> Works.pillar(r, a);
            case FIGURE -> Works.figure(r, a / 2.0, b == 1);
            case COLONNADE -> Works.colonnade(a, b);
            case SPAN -> Works.span(r, a, b, c);
            case THING -> Pieces.thing(thing).copy();
            case REMAIN -> Remains.draw(r, Remains.shape(a), b, c).stands();
        };
    }

    /** The building as it stands now, turned as it lies, and the heaps round it. */
    public Built build() {
        Rand r = new Rand(seed);
        if (kind == Kind.REMAIN) {
            Remains.Two t = Remains.draw(r.fork(1), Remains.shape(a), b, c);
            Age.Ruin q = Age.ruin(t.stands().turn(turn), r.fork(2), fate, null);
            return new Built(this, q.v(), q.heap(), q.margin(), Remains.weather(t.lies(), r.fork(3), fate).turn(turn).trim());
        }
        Vox v = kind == Kind.HOUSE ? Houses.draw(r.fork(1), house) : draw(kind, r.fork(1), a, b, c, thing).turn(turn);
        Age.Ruin q = Age.ruin(v, r.fork(2), fate, house);
        return new Built(this, q.v(), q.heap(), q.margin(), null);
    }

    /** Whether it stands outside the walls, on the land as that is. */
    public boolean outer() { return outer; }

    /** Something leans on its walls up to a row over its floor: they still stand that high. */
    void braced(int row) {
        double keep = Math.max(fate.keep(), Math.min(1, (row + 7.0) / Math.max(8, house.tall())));
        fate = new Age.Fate(fate.harm() * 0.7, keep, Math.min(0.2, fate.slant()), 0, Math.min(1, fate.holes()), fate.green(), fate.bare());
    }

    public boolean touches(int ax, int az, int bx, int bz) {
        return x0 - Age.MARGIN <= bx && x0 + w + Age.MARGIN > ax && z0 - Age.MARGIN <= bz && z0 + d + Age.MARGIN > az;
    }

    /** A building worked out, block by block. */
    public static final class Built {
        public final Lot lot;
        final Vox v;
        final byte[] heap;
        final int margin;
        /** What lies about it, each stone on its own column's ground: row 0 is the top block of that. Null where nothing does. */
        final Vox lies;

        Built(Lot lot, Vox v, byte[] heap, int margin, Vox lies) {
            this.lot = lot;
            this.v = v;
            this.heap = heap;
            this.margin = margin;
            this.lies = lies;
        }

        /** How many blocks it takes to remember it. */
        public int size() { return v.a.length + (lies == null ? 0 : lies.a.length); }

        public int lo() { return lot.y + v.lo; }

        public int hi() { return lot.y + v.hi; }

        /** The block at a place in the world ({@link Part}). */
        public int at(int x, int y, int z) { return v.get(x - lot.x0, y - lot.y, z - lot.z0); }

        /** Whether anything of it, or anything that fell from it, may lie in a column. */
        public boolean near(int x, int z) { return x >= lot.x0 - margin && z >= lot.z0 - margin && x < lot.x0 + v.w + margin && z < lot.z0 + v.d + margin; }

        /** Whether anything of the building stands in a column. */
        public boolean covers(int x, int z) { return x >= lot.x0 && z >= lot.z0 && x < lot.x0 + v.w && z < lot.z0 + v.d; }

        /** The row of a floor under a roofless room or a roofed one, at a column beside one of its walls; {@link Integer#MIN_VALUE} elsewhere. */
        public int floor(int x, int z) {
            if (!covers(x, z)) return Integer.MIN_VALUE;
            int c = at(x, lot.y, z), p = Part.part(c);
            if (p != Part.FLOOR && p != Part.PAVE || !Part.whole(c) || at(x, lot.y + 1, z) != 0 || at(x, lot.y + 2, z) != 0) return Integer.MIN_VALUE;
            for (int q = 0; q < 4; q++) {
                int o = at(x + Part.DX[q], lot.y + 1, z + Part.DZ[q]), i = at(x - Part.DX[q], lot.y, z - Part.DZ[q]);
                if (Part.whole(o) && Part.part(o) != Part.RUBBLE && (Part.part(i) == Part.FLOOR || Part.part(i) == Part.PAVE)) return lot.y;
            }
            return Integer.MIN_VALUE;
        }

        /** How high fallen stone lies in a column, in half blocks. */
        public int heap(int x, int z) {
            int i = x - lot.x0 + margin, k = z - lot.z0 + margin, w = v.w + 2 * margin, d = v.d + 2 * margin;
            return i < 0 || k < 0 || i >= w || k >= d ? 0 : heap[i * d + k];
        }
    }
}
