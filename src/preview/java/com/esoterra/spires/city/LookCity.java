package com.esoterra.spires.city;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The other buildings, new (0) or old (1). */
public final class LookCity {
    public static void main(String[] a) throws Exception {
        Rand r = new Rand(5);
        boolean old = a[1].equals("1");
        List<Vox> l = new ArrayList<>();
        long t = System.nanoTime();
        List<Vox> g = switch (a[2]) {
            case "halls" -> List.of(Halls.nave(r.fork(1), 6), Halls.temple(r.fork(2), 7, 5, 10), Halls.rotunda(r.fork(3), 7, 9), Halls.theatre(r.fork(4), 34, 28), Halls.baths(r.fork(5), 33));
            case "homes" -> List.of(Homes.palace(r.fork(3), 27, 25, 4), Homes.palace(r.fork(4), 21, 23, 5),
                    Homes.palace(r.fork(8), 33, 29, 3));
            default -> List.of(Works.gate(r.fork(1)), Works.wall(27, 12), Works.watch(r.fork(2), true), Works.watch(r.fork(3), false), Works.aqueduct(28, 1, true), Works.pillar(r.fork(5), 24),
                    Works.figure(r.fork(6), 9, true), Works.figure(r.fork(7), 22, true), Works.figure(r.fork(8), 34, false));
        };
        for (int i = 0; i < g.size(); i++) l.add(old ? LookAged.aged(g.get(i), r.fork(50 + i), new Age.Fate(0.5, r.range(0.6, 0.95), r.range(0.1, 0.4), r.below(2), 5, 0.7, 0.5)) : g.get(i));
        System.out.println((System.nanoTime() - t) / 1000000 + " ms");
        Row.show(l, Path.of(a[0]), 5);
    }
}
