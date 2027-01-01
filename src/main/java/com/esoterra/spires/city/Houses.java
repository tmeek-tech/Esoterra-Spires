package com.esoterra.spires.city;

import static com.esoterra.spires.city.Part.*;

/**
 * The houses of the packed quarters. Each is drawn to the plot it was squeezed into and to what stands beside it: windows where there is a street or
 * a lower roof to look over, bare party walls where there is not, rooms pushed out over the street, roofs of every kind.
 */
final class Houses {
    private Houses() {}

    /** Windows by the look of a house; those of its top storey last. */
    private static final String[][] DAMP = {{"window_low", "window_square", "slit"}, {"window", "window_low", "window"}, {"window", "twin", "window_square"}, {"window_square", "window", "loggia"}},
            DRY = {{"slits", "slit", "window_low"}, {"horseshoe", "slits", "screen"}, {"screen", "horseshoe", "twin"}, {"horseshoe", "slits", "loggia"}};

    /** The same in the cities below, where no weather had to be kept out. */
    private static final String[][] REACHES = {{"deep_low", "deep_slot", "deep_slot"}, {"deep_window", "deep_low", "deep_loggia"}, {"deep_slot", "deep_window", "deep_twin"}, {"deep_twin", "deep_corbel", "deep_loggia"}},
            GARDENS = {{"window_low", "garden_window", "garden_moon"}, {"garden_moon", "window_square", "loggia"}, {"garden_window", "twin", "garden_moon"}, {"screen", "garden_moon", "loggia"}};

    static Vox draw(Rand r, House o) {
        int pad = o.pad(), w = o.w, d = o.d, h = o.rise, n = o.storeys, tall = o.tall(), least = Math.min(w, d);
        Rand q = new Rand(o.kin);
        boolean dry = o.dry, dressed = !o.rough;
        Vox v = new Vox(w + 2 * pad, d + 2 * pad, -1, tall + least / 2 + (o.tree > 0 ? 18 : 11));
        int x0 = pad, z0 = pad, x1 = pad + w - 1, z1 = pad + d - 1, wall = o.rough ? CORE : WALL;
        v.box(x0, -1, z0, x1, 0, z1, FLOOR);
        // the walls, those over the first storey a block farther out where they hang over the street
        int ux0 = x0 - (o.jut >> 2 & 1), ux1 = x1 + (o.jut & 1), uz0 = z0 - (o.jut >> 3 & 1), uz1 = z1 + (o.jut >> 1 & 1), split = o.jut == 0 ? tall : h;
        v.walls(x0, 0, z0, x1, split, z1, 1, wall);
        if (o.jut != 0) v.walls(ux0, h + 1, uz0, ux1, tall, uz1, 1, wall);
        Side[] low = Side.round(v, x0, z0, x1, z1), high = Side.round(v, ux0, uz0, ux1, uz1);
        for (int f = 0; f < 4; f++) if ((o.jut >> f & 1) != 0) for (int u = 0; u < high[f].len; u++) {
            high[f].set(u, h, 0, (u & 1) == 0 || u == high[f].len - 1 ? 'v' : '-');
            for (int x = 1; x < 2; x++) high[f].set(u, h + 1, -x, 'F');
        }
        // corners of longer stones
        if (o.rough || q.chance(0.5)) for (int f = 0; f < 4; f++) for (int y = 1; y <= tall; y++) {
            Side s = y > split ? high[f] : low[f];
            if ((y / 2 & 1) == 0 || dressed) s.set(0, y, 0, 'T');
        }
        inside(v, r.fork(5), o, x0, z0, x1, z1);
        // windows, storey by storey
        String[] look = (o.look == 1 ? REACHES : o.look == 2 ? GARDENS : dry ? DRY : DAMP)[q.pick(3, 3, 2, 1.4)];
        // a tall one has a course at every storey, or it would be nothing but wall
        boolean band = q.chance(0.5) || n > 5;
        int gap = q.between(1, 3);
        boolean hung = false;
        for (int s = 0; s < n; s++) {
            int y = s * h;
            String front = look[s == n - 1 && n > 1 ? 2 : s & 1], back = look[s & 1];
            for (int f = 0; f < 4; f++) {
                Side sd = s > 0 ? high[f] : low[f];
                int shift = s > 0 && (o.jut >> (f + 1 & 3) & 1) != 0 ? 1 : 0;
                if (s > 0 && band && (o.jut >> f & 1) + (s == 1 ? 1 : 0) < 2) for (int u = 0; u < sd.len; u++) if (open(o, f, u, u, y, shift)) sd.set(u, y, 1, '-');
                if (s == 0 && f == o.front) {
                    ground(sd, o, f, r.fork(40 + f), q.chance(0.6), dry);
                    continue;
                }
                boolean street = f == o.front || (o.streets >> f & 1) != 0;
                Pieces.Face p = Pieces.face(street ? front : back);
                for (int from = 1; from < sd.len - 1; from++) {
                    // the next stretch with nothing before it
                    if (!open(o, f, from, from, y + 1, shift)) continue;
                    int to = from;
                    while (to + 1 < sd.len - 1 && open(o, f, to + 1, to + 1, y + 1, shift)) to++;
                    Pieces.Face use = to - from + 1 >= p.w() ? p : Pieces.face("slit");
                    if (to - from + 1 < 3) {
                        from = to;
                        continue;
                    }
                    for (int u : Side.spread(from, to, use.w(), street ? gap : gap + 1)) {
                        double luck = r.unit();
                        if (luck < (street ? 0.08 : 0.3)) continue;
                        if (street && s > 0 && !hung && use.w() == 5 && luck > 0.72) {
                            hung = true;
                            sd.piece(luck > 0.87 && !dry ? "balcony" : "oriel", u, y);
                        } else sd.piece(use, u, y + (use.h() >= h ? 1 : 2));
                    }
                    from = to;
                }
            }
        }
        // ways through into the houses beside it
        for (int[] t : o.through) {
            Side sd = low[t[0]];
            int u = t[1], y = t[2];
            if (y > 3) continue;
            for (int k = -1; k <= 1; k++) for (int j = 1; j <= 4; j++) sd.set(u + k, y + j, 0, k == 0 && j < 4 ? ':' : 'T');
            for (int j = 1; j < 4; j++) sd.set(u, y + j, -1, ':');
            for (int k = 1; k <= y; k++) for (int j = 1; j <= y + 1 - k; j++) sd.set(u, j, -k, 'F');
        }
        roof(v, r.fork(7), q, o, ux0, uz0, ux1, uz1, tall);
        foot(low, r.fork(9), o);
        return v.settle();
    }

    /** Whether nothing stands before a stretch of a side; {@code shift} is how far the side begins before the plot does. */
    private static boolean open(House o, int f, int from, int to, int y, int shift) {
        int n = o.cover[f].length;
        for (int u = from; u <= to; u++) if (o.cover[f][Math.max(0, Math.min(n - 1, u - shift))] >= y) return false;
        return true;
    }

    /** The front at the level of the street: a door, and beside it shops or small windows. */
    private static void ground(Side sd, House o, int f, Rand r, boolean arched, boolean dry) {
        int from = -1, to = -1;
        if (o.door >= 0) {
            Pieces.Face p = Pieces.face(arched && open(o, f, o.door - 2, o.door + 2, 2, 0) && o.door >= 2 && o.door <= sd.len - 3 ? o.look == 1 ? "deep_door" : o.look == 2 ? "garden_door" : "door" : "door_low");
            from = o.door - p.w() / 2;
            to = from + p.w() - 1;
            sd.piece(p, from, 1);
        }
        for (int e = 0; e < 2; e++) {
            int a = e == 0 ? 1 : to + 1, b = e == 0 ? from - 1 : sd.len - 2;
            if (to < 0 && e == 1) break;
            if (to < 0) b = sd.len - 2;
            while (a <= b && !open(o, f, a, a, 2, 0)) a++;
            while (b >= a && !open(o, f, b, b, 2, 0)) b--;
            if (b - a < 2) continue;
            boolean clear = open(o, f, a, b, 2, 0);
            if (!clear) continue;
            if (o.shops && b - a >= 4) for (int u : Side.spread(a, b, b - a >= 5 && !arched ? 6 : 5, 0)) sd.piece(b - a >= 5 && !arched ? "shop" : "arch3", u, 1);
            else for (int u : Side.spread(a, b, 3, 2)) if (r.chance(0.8)) sd.piece("window_low", u, 2);
        }
    }

    /** Rooms: cross walls, floors on vaults with a stair up through them, or the sockets of beams that are gone. */
    private static void inside(Vox v, Rand r, House o, int x0, int z0, int x1, int z1) {
        int h = o.rise, n = o.storeys, tall = o.tall();
        boolean alongX = o.w >= o.d;
        int cross = alongX ? (o.w >= 13 ? x0 + o.w / 2 + r.between(-1, 1) : -1) : o.d >= 13 ? z0 + o.d / 2 + r.between(-1, 1) : -1;
        if (cross > 0) {
            if (alongX) v.box(cross, 1, z0 + 1, cross, tall - (n > 1 ? h : 1), z1 - 1, CORE);
            else v.box(x0 + 1, 1, cross, x1 - 1, tall - (n > 1 ? h : 1), cross, CORE);
            for (int s = 0; s < n; s++) {
                int at = alongX ? r.between(z0 + 2, z1 - 3) : r.between(x0 + 2, x1 - 3);
                if (alongX) v.box(cross, s * h + 1, at, cross, s * h + 3, at + 1, 0);
                else v.box(at, s * h + 1, cross, at + 1, s * h + 3, cross, 0);
            }
        }
        for (int s = 1; s < n; s++) {
            int y = s * h;
            if (o.floors) v.box(x0 + 1, y, z0 + 1, x1 - 1, y, z1 - 1, WEB);
            else {
                Kit.sockets(v, x0 + 1, z0 + 1, x1 - 1, z1 - 1, y, !alongX);
                // where nothing is let into them the walls close again
                if (r.chance(0.5)) for (Side sd : Side.round(v, x0, z0, x1, z1)) for (int u = 0; u < sd.len; u++) if (sd.get(u, y, 0) == 0) sd.set(u, y, 0, o.rough ? 'c' : '#');
            }
        }
        // a stair of stone along the wall
        if (n > 1 && (o.floors || r.chance(0.55))) {
            int in = alongX ? o.w - 2 : o.d - 2;
            for (int s = 0; s < (o.floors ? n - 1 : 1); s++) {
                boolean back = (s & 1) == 1;
                for (int k = 0; k < h; k++) {
                    int c = Math.min(k, in - 1), at = back ? in - 1 - c : c, y = s * h + 1 + k;
                    int x = alongX ? x0 + 1 + at : x0 + 1, z = alongX ? z0 + 1 : z0 + 1 + at, dir = alongX ? back ? 2 : 0 : back ? 3 : 1;
                    if (cross > 0 && (alongX ? x : z) == cross) for (int j = 1; j < 4; j++) v.clear(x, y + j, z);
                    v.set(x, y, z, stair(CORE, dir));
                    for (int j = y - 1; j >= Math.max(1, y - 2); j--) v.set(x, j, z, of(CORE));
                    // headroom through the floor over it
                    for (int j = y + 1; j <= y + 3; j++) if (part(v.get(x, j, z)) == WEB) v.clear(x, j, z);
                    if (k >= in - 1) break;
                }
            }
        }
    }

    // ================================================================================================ roofs

    private static void roof(Vox v, Rand r, Rand q, House o, int x0, int z0, int x1, int z1, int tall) {
        int w = x1 - x0 + 1, d = z1 - z0 + 1, least = Math.min(w, d);
        // nobody lit a hearth under a roof of rock
        boolean alongX = w >= d, dry = o.dry, flues = !dry && o.look == 0;
        double cx = (x0 + x1 + 1) / 2.0, cz = (z0 + z1 + 1) / 2.0;
        switch (o.top) {
            case BARE -> {
                if (q.chance(0.5)) heads(v, o, x0, z0, x1, z1, tall, q.chance(0.5));
                if (flues && r.chance(0.5)) chimney(v, r, o, x0, z0, x1, z1, tall + r.between(2, 5));
            }
            case GABLES, SLATES -> {
                boolean cover = o.top == House.Top.SLATES;
                int span = alongX ? d : w, up = (span + 1) / 2;
                double steep = 1;
                for (int e = 0; e < 2; e++) for (int k = 0; k < span; k++) {
                    int rise = Math.min(k, span - 1 - k), x = alongX ? e == 0 ? x0 : x1 : x0 + k, z = alongX ? z0 + k : e == 0 ? z0 : z1;
                    for (int j = 0; j < rise * steep; j++) v.put(x, tall + 1 + j, z, o.rough ? CORE : WALL);
                    boolean peak = k == span - 1 - k || span % 2 == 0 && (k == span / 2 || k == span / 2 - 1);
                    int dir = alongX ? 2 * k < span ? 1 : 3 : 2 * k < span ? 0 : 2;
                    v.set(x, tall + 1 + rise, z, peak && span % 2 == 1 ? of(TRIM) : stair(TRIM, dir));
                    if (span >= 9 && peak) v.clear(x, tall + rise - 2, z);
                }
                if (cover) for (int a = alongX ? x0 + 1 : z0 + 1; a <= (alongX ? x1 - 1 : z1 - 1); a++) for (int k = 0; k < span; k++) {
                    int rise = Math.min(k, span - 1 - k), dir = alongX ? 2 * k < span ? 1 : 3 : 2 * k < span ? 0 : 2;
                    boolean peak = span % 2 == 1 && k == span / 2;
                    v.set(alongX ? a : x0 + k, tall + 1 + rise, alongX ? z0 + k : a, peak ? of(TILE, SLAB) : stair(TILE, dir));
                    if (rise > 0 && !peak) v.lay(alongX ? a : x0 + k, tall + rise, alongX ? z0 + k : a, stairTop(TILE, dir + 2));
                }
                if (flues && r.chance(0.75)) chimney(v, r, o, x0, z0, x1, z1, tall + up + r.between(2, 4));
            }
            case FLAT -> {
                v.box(x0 + 1, tall, z0 + 1, x1 - 1, tall, z1 - 1, WEB);
                heads(v, o, x0, z0, x1, z1, tall, true);
                Kit.parapet(v, x0, z0, x1, z1, tall + 1, new String[]{"low", "posts", "crenels", "low"}[q.below(4)]);
                if (dry && least >= 6 && r.chance(0.45)) catcher(v, r, r.chance(0.5) ? x0 : x1 - 3, r.chance(0.5) ? z0 : z1 - 3, tall, r.between(6, 9));
                else if (least >= 7 && r.chance(0.4)) hut(v, r, r.chance(0.5) ? x0 : x1 - 4, r.chance(0.5) ? z0 : z1 - 4, tall);
                else if (flues && r.chance(0.5)) chimney(v, r, o, x0, z0, x1, z1, tall + r.between(3, 5));
            }
            case DOME -> {
                v.box(x0 + 1, tall, z0 + 1, x1 - 1, tall, z1 - 1, WEB);
                heads(v, o, x0, z0, x1, z1, tall, true);
                double rad = Math.min(6.5, least / 2.0 - 0.4);
                Kit.shell(v, cx, cz, tall, tall + 1.5, rad, rad, 1.4, false, o.rough ? CORE : WALL);
                v.cut(Solid.drum(cx, cz, tall - 1, tall + 1, rad - 1.4), x0, tall, z0, x1, tall, z1);
                boolean tiled = r.chance(o.shops ? 0.4 : 0.15);
                Kit.dome(v, cx, tall + 1.5, cz, rad, dry ? 0.95 : 1.1, 1.3, tiled && rad > 5.5 ? 8 : 0, dry ? 0.1 : 0.2, tiled ? ROOF : WEB, RIB);
                if (r.chance(0.6)) v.set((int) cx, (int) (tall + 1.5 + rad * (dry ? 1 : 1.2)) + 1, (int) cz, of(TRIM, POST, 0));
            }
            case BARREL -> {
                double span = least / 2.0;
                Kit.vault(v, x0, z0, x1, z1, tall + 1, alongX, 1.15, WEB);
                for (int e = 0; e < 2; e++) for (int k = 0; k < least; k++) {
                    double u = k + 0.5 - span;
                    int up = (int) Math.round(Math.sqrt(Math.max(0, span * span - u * u)));
                    for (int j = 0; j < up; j++) v.set(alongX ? e == 0 ? x0 : x1 : x0 + k, tall + 1 + j, alongX ? z0 + k : e == 0 ? z0 : z1, of(o.rough ? CORE : WALL));
                }
                int mx = (int) cx, mz = (int) cz;
                for (int e = 0; e < 2; e++) for (int j = 1; j < 3; j++) v.clear(alongX ? e == 0 ? x0 : x1 : mx, tall + 1 + j, alongX ? mz : e == 0 ? z0 : z1);
                heads(v, o, x0, z0, x1, z1, tall, false);
            }
        }
    }

    /** A course along the head of the walls, wherever no higher wall is in its way. */
    private static void heads(Vox v, House o, int x0, int z0, int x1, int z1, int y, boolean deep) {
        for (Side sd : Side.round(v, x0, z0, x1, z1)) {
            int shift = (o.jut >> (sd.face + 1 & 3) & 1) != 0 ? 1 : 0;
            for (int u = 0; u < sd.len; u++) if (open(o, sd.face, u, u, y, shift)) sd.set(u, y, 1, deep ? (u & 1) == 0 ? 'v' : '-' : '-');
        }
    }

    /** A stack of flues against a wall, from the hearth at its foot to a cap over the roof. */
    private static void chimney(Vox v, Rand r, House o, int x0, int z0, int x1, int z1, int top) {
        Side[] s = Side.round(v, x0, z0, x1, z1);
        int f = -1;
        for (int k = 0; k < 6 && f < 0; k++) {
            int a = r.below(4);
            if (a != o.front && s[a].len >= 6) f = a;
        }
        if (f < 0) return;
        Side sd = s[f];
        boolean ridge = o.top == House.Top.GABLES || o.top == House.Top.SLATES;
        int u = ridge && (o.w >= o.d) == ((f & 1) == 0) ? sd.len / 2 - 1 : r.between(1, sd.len - 3);
        for (int y = 1; y <= top; y++) for (int k = 0; k < 2; k++) for (int i = 0; i < 2; i++) sd.set(u + k, y, -i, y > o.tall() ? '#' : 'c');
        for (int k = 0; k < 2; k++) {
            sd.set(u + k, 1, -1, ':');
            sd.set(u + k, 2, -1, 'z');
            for (int i = 0; i < 2; i++) sd.set(u + k, top + 1, -i, '_');
            sd.set(u + k, top, -2, '-');
            sd.set(u + k, top, 1, '-');
        }
    }

    /** A tall slotted shaft that caught the wind and sent it down into the rooms. */
    private static void catcher(Vox v, Rand r, int x0, int z0, int y, int up) {
        int x1 = x0 + 3, z1 = z0 + 3;
        v.walls(x0, y, z0, x1, y + up, z1, 1, WALL);
        for (Side sd : Side.round(v, x0, z0, x1, z1)) {
            for (int j = up - 4; j < up; j++) {
                sd.set(1, y + j, 0, ':');
                sd.set(2, y + j, 0, 'i');
            }
            for (int u = 0; u < 4; u++) {
                sd.set(u, y + up - 5, 1, '-');
                sd.set(u, y + up, 1, '-');
            }
        }
        v.box(x0, y + up + 1, z0, x1, y + up + 1, z1, 0);
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) v.set(x, y + up + 1, z, of(TRIM, SLAB));
        for (int c = 0; c < 4; c++) v.set(c % 3 == 0 ? x0 : x1, y + up + 2, c < 2 ? z0 : z1, of(TRIM, POST, 0));
    }

    /** The head of a stair, on a roof one could sleep on. */
    private static void hut(Vox v, Rand r, int x0, int z0, int y) {
        int x1 = x0 + 4, z1 = z0 + 4;
        v.walls(x0, y, z0, x1, y + 4, z1, 1, WALL);
        Side sd = Side.round(v, x0, z0, x1, z1)[r.below(4)];
        for (int j = 1; j < 3; j++) sd.set(2, y + j, 0, ':');
        if (r.chance(0.5)) Kit.dome(v, x0 + 2.5, y + 5, z0 + 2.5, 2.6, 1, 1.2, 0, 0.1, WEB, WEB);
        else for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) v.set(x, y + 5, z, of(TRIM, SLAB));
    }

    /** Nobody laid a neat course at its foot: rough stones of every size, some of them standing out from the wall, and here and there a buttress. */
    private static void foot(Side[] sides, Rand r, House o) {
        Noise n = new Noise(r.next());
        for (Side sd : sides) {
            for (int u = 0; u < sd.len; u++) {
                double q = n.rough(u / 3.3 + sd.face * 17, 0.5);
                int up = (int) Math.round(1.4 + 2.2 * q);
                for (int y = 0; y <= up; y++) {
                    int c = sd.get(u, y, 0);
                    if (part(c) == WALL || part(c) == CORE || part(c) == FLOOR) sd.set(u, y, 0, r.chance(0.45) ? 'B' : 'c');
                }
                if (!o.clear(sd.face, u, u, 1) || u == o.door && sd.face == o.front || Math.abs(u - o.door) < 3 && sd.face == o.front) continue;
                if (q > 0.12 && r.chance(0.6) && stone(sd.get(u, 1, 0))) {
                    sd.set(u, 0, 1, 'B');
                    sd.set(u, 1, 1, q > 0.35 && r.chance(0.5) ? 'B' : 'A');
                }
            }
            if (o.rough && sd.len >= 7 && r.chance(0.3)) {
                int u = r.between(1, sd.len - 2), up = r.between(3, 5);
                if (o.clear(sd.face, u, u, 1) && !(sd.face == o.front && Math.abs(u - o.door) < 4) && sd.get(u, 2, 0) != 0) {
                    for (int y = 0; y < up; y++) sd.set(u, y, 1, 'c');
                    sd.set(u, up, 1, 'n');
                }
            }
        }
    }
}
