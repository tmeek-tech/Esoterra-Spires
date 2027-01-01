package com.esoterra.spires.city;

import static com.esoterra.spires.city.Part.*;

/** Where the great families lived, round a court, and the rows of arches along a street. */
final class Homes {
    private Homes() {}

    static final int PAD = 2;

    /**
     * A great house of three to six storeys round an open court: arches along the street, rows of windows, a deep cornice. Its walls are two thick.
     */
    static Vox palace(Rand r, int w, int d, int storeys) {
        int first = 9, h = 7, tall = first + (storeys - 1) * h + 1;
        Vox v = new Vox(w + 2 * PAD + 2, d + 2 * PAD + 2, -1, tall + 38);
        int x0 = PAD + 1, z0 = PAD + 1, x1 = x0 + w - 1, z1 = z0 + d - 1;
        v.box(x0, -1, z0, x1, 0, z1, FLOOR);
        v.walls(x0, 0, z0, x1, tall, z1, 2, WALL);
        // the court, its own wall of arches
        int deep = Math.max(5, Math.min(7, Math.min(w, d) / 3 - 1));
        boolean court = w - 2 * deep >= 7 && d - 2 * deep >= 7;
        int cx0 = x0 + deep, cz0 = z0 + deep, cx1 = x1 - deep, cz1 = z1 - deep;
        if (court) {
            v.walls(cx0, 0, cz0, cx1, tall - (storeys > 3 ? h : 0), cz1, 1, WALL);
            v.box(cx0 + 1, 0, cz0 + 1, cx1 - 1, 0, cz1 - 1, SOIL);
            for (int f = 0; f < 4; f++) {
                Side in = inner(v, f, cx0, cz0, cx1, cz1);
                for (int u : Side.spread(1, in.len - 2, 5, 0)) {
                    in.piece("arch3_tall", u, 1);
                    for (int s = 1; s < storeys - 1; s++) in.piece(s == 1 ? "loggia" : "window", u, first + (s - 1) * h + 1);
                }
                for (int s = 0; s < storeys - 1; s++) for (int u = 0; u < in.len; u++) in.set(u, first + s * h, 1, '-');
            }
        }
        Side[] sides = Side.round(v, x0, z0, x1, z1);
        boolean arches = r.chance(0.7);
        String[] row = new String[storeys];
        for (int s = 1; s < storeys; s++) row[s] = s == 1 ? "twin" : s == storeys - 1 ? (r.chance(0.5) ? "loggia" : "window_square") : r.chance(0.5) ? "window" : "twin";
        for (Side sd : sides) {
            int n = sd.len;
            for (int u = 0; u < n; u++) for (int y = 0; y <= 1; y++) sd.set(u, y, 1, y == 1 ? 'A' : 'B');
            boolean street = sd.face == 1 || arches && sd.face != 3;
            for (int u : Side.spread(2, n - 3, street ? 7 : 5, street ? 0 : 3)) {
                if (street) sd.piece(Pieces.face("arch5"), u, 1);
                else if (r.chance(0.6)) sd.piece("window", u, 3);
                if (street) for (int k = 1; k < 6; k++) for (int y = 0; y <= 1; y++) sd.set(u + k, y, 1, Pieces.OPEN);
            }
            for (int s = 1; s < storeys; s++) {
                Pieces.Face f = Pieces.face(row[s]);
                int y = first + (s - 1) * h;
                for (int u : Side.spread(2, n - 3, f.w(), f.w() == 7 ? 1 : 2)) sd.piece(f, u, y + (f.h() >= h ? 1 : 2));
            }
            // the corners built of longer stones
            for (int u : new int[]{0, n - 1}) for (int y = 2; y <= tall; y++) sd.set(u, y, 0, (y / 2 & 1) == 0 ? 'T' : '#');
        }
        for (int s = 0; s < storeys - 1; s++) {
            Kit.ring(v, x0, z0, x1, z1, 1, first + s * h, s == 0 ? 'v' : '-');
            if (s == 0) Kit.ring(v, x0, z0, x1, z1, 1, first + 1, '_');
            Kit.sockets(v, x0 + 2, z0 + 2, x1 - 2, z1 - 2, first + s * h, (s & 1) == 0);
        }
        int y = tall + Kit.cornice(v, x0, z0, x1, z1, tall - 1, true) - 1;
        v.walls(x0, tall - 1, z0, x1, tall + 1, z1, 2, TRIM);
        Kit.parapet(v, x0, z0, x1, z1, y, r.chance(0.6) ? "posts" : "low");
        // a stair in one corner
        Kit.winding(v, x0 + 2, z0 + 2, x0 + deep - 1, z0 + deep - 1, 1, tall - 2, 0);
        if (r.chance(0.45)) turret(v, r, r.chance(0.5) ? x0 : x1 - 6, r.chance(0.5) ? z0 : z1 - 6, tall);
        if (court && Math.min(cx1 - cx0, cz1 - cz0) >= 12) v.stamp(Pieces.thing("fountain"), (cx0 + cx1) / 2 - 4, 0, (cz0 + cz1) / 2 - 4);
        return v.settle().trim();
    }

    /** A square turret over one corner of a great house, seven blocks across, under a spire or a small dome. */
    private static void turret(Vox v, Rand r, int x0, int z0, int y) {
        int x1 = x0 + 6, z1 = z0 + 6, h = r.between(11, 17);
        v.walls(x0, 0, z0, x1, y, z1, 1, CORE);
        v.walls(x0, y, z0, x1, y + h, z1, 1, WALL);
        for (int c = 0; c < 4; c++) v.box(c % 3 == 0 ? x0 : x1, y, c < 2 ? z0 : z1, c % 3 == 0 ? x0 : x1, y + h, c < 2 ? z0 : z1, TRIM);
        for (Side sd : Side.round(v, x0, z0, x1, z1)) sd.piece("window_tall", 1, y + h - 8);
        Kit.ring(v, x0, z0, x1, z1, 1, y + h - 9, '-');
        Kit.cornice(v, x0, z0, x1, z1, y + h, false);
        v.walls(x0, y + h, z0, x1, y + h + 1, z1, 1, TRIM);
        if (r.chance(0.6)) {
            Kit.spire(v, x0 + 3.5, y + h + 2, z0 + 3.5, 3.4, r.between(9, 13), false, ROOF, ROOF);
            Kit.finial(v, x0 + 3, y + h + 12, z0 + 3, 3);
        } else {
            Kit.dome(v, x0 + 3.5, y + h + 2, z0 + 3.5, 3.6, 1.15, 1.3, 8, 0.15, ROOF, RIB);
            Kit.finial(v, x0 + 3, y + h + 6, z0 + 3, 3);
        }
    }

    /** A side of a court, seen from inside it. */
    static Side inner(Vox v, int face, int x0, int z0, int x1, int z1) {
        // the wall that faces east is the west one, and so on
        return switch (face) {
            case 0 -> new Side(v, 0, x0, z1, z1 - z0 + 1);
            case 1 -> new Side(v, 1, x0, z0, x1 - x0 + 1);
            case 2 -> new Side(v, 2, x1, z0, z1 - z0 + 1);
            default -> new Side(v, 3, x1, z1, x1 - x0 + 1);
        };
    }
}
