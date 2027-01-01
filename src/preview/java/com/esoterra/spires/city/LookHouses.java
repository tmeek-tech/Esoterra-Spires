package com.esoterra.spires.city;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Houses side by side: {@code out.vox seed dry aged}. Each stands alone but for a lower neighbour on its east side. */
public final class LookHouses {
    public static void main(String[] a) throws Exception {
        long seed = a.length > 1 ? Long.parseLong(a[1]) : 1;
        boolean dry = a.length > 2 && a[2].equals("dry"), aged = a.length > 3 && a[3].equals("aged");
        String land = a.length > 4 ? a[4] : dry ? "desert" : "woodland";
        List<Vox> l = new ArrayList<>();
        House.Top[] tops = House.Top.values();
        for (int k = 0; k < 10; k++) {
            Rand r = new Rand(Rand.hash(seed, k, 5));
            House o = new House(r.between(7, 14), r.between(7, 13), k == 9 ? 8 : r.between(2, 4), r.between(5, 6), Rand.hash(seed, k, 6));
            o.top = k == 9 ? House.Top.FLAT : tops[k % 6];
            o.dry = dry;
            o.rough = r.chance(0.4);
            o.floors = r.chance(0.5);
            o.front = 1;
            o.door = o.w / 2 + r.between(-1, 1);
            o.shops = r.chance(0.5);
            if (r.chance(0.5)) o.jut = 2;
            if (aged && r.chance(0.5)) o.tree = r.between(1, 2);
            java.util.Arrays.fill(o.cover[0], (short) 7);
            Vox v = Houses.draw(r.fork(1), o);
            double h = 0.3 + 0.04 * k;
            l.add(aged ? LookAged.aged(v, r.fork(2), new Age.Fate(h, Math.min(1, 1.22 - 0.95 * h + 0.42 * (r.unit() - 0.5)), r.range(0.05, 0.5), 0, 2, 0.7, 0.4), o) : v);
        }
        Row.show(l, Path.of(a[0]), 3, land, -1);
    }
}
