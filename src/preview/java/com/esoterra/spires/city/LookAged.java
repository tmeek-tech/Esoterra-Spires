package com.esoterra.spires.city;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The tall buildings as time left them. */
public final class LookAged {
    static Vox aged(Vox v, Rand r, Age.Fate f) { return aged(v, r, f, null); }

    static Vox aged(Vox v, Rand r, Age.Fate f, House o2) {
        Age.Ruin q = Age.ruin(v, r, f, o2);
        Vox o = q.v();
        for (int x = 0; x < o.w; x++) for (int z = 0; z < o.d; z++) {
            int h = q.heap()[x * o.d + z];
            for (int k = 0; k < h; k += 2) {
                int y = 1 + k / 2;
                if (!Part.stone(o.get(x, y, z)) && Part.part(o.get(x, y, z)) != Part.SOIL) o.set(x, y, z, Part.of(k + 2 < h || Rand.unit(7, x / 3, z / 3) < 0.45 ? Part.RUBBLE : Part.SOIL, h - k == 1 ? Part.SLAB : 255));
            }
        }
        return o;
    }

    public static void main(String[] a) throws Exception {
        Rand r = new Rand(a.length > 1 ? Long.parseLong(a[1]) : 1);
        List<Vox> l = new ArrayList<>();
        long t = System.nanoTime();
        l.add(aged(Towers.belfry(r.fork(1), 9, 46), r.fork(21), new Age.Fate(0.35, 0.84, 0.5, 0, 3, 0.6)));
        l.add(aged(Towers.belfry(r.fork(2), 11, 58), r.fork(22), new Age.Fate(0.2, 1, 0, 0, 4, 0.6)));
        l.add(aged(Towers.belfry(r.fork(3), 13, 66), r.fork(23), new Age.Fate(0.6, 0.72, 0.9, 1, 4, 0.7)));
        l.add(aged(Towers.tiers(r.fork(4), 9.5, 74), r.fork(24), new Age.Fate(0.4, 0.8, 0.7, 1, 4, 0.6)));
        l.add(aged(Towers.tiers(r.fork(5), 7.5, 56), r.fork(25), new Age.Fate(0.15, 1, 0, 0, 3, 0.5)));
        l.add(aged(Towers.ramp(r.fork(6), 9, 58), r.fork(26), new Age.Fate(0.5, 0.78, 0.8, 1, 3, 0.6)));
        l.add(aged(Towers.terraces(r.fork(7), 25, 56), r.fork(27), new Age.Fate(0.4, 0.95, 0.5, 1, 6, 0.9)));
        l.add(aged(Towers.twins(r.fork(8), 66), r.fork(28), new Age.Fate(0.4, 0.86, 0.5, 0, 6, 0.6)));
        l.add(aged(Towers.needle(r.fork(9), 7, 46), r.fork(29), new Age.Fate(0.4, 0.8, 0.8, 0, 2, 0.4)));
        System.out.println((System.nanoTime() - t) / 1000000 + " ms");
        Row.show(l, Path.of(a[0]), 6);
    }
}
