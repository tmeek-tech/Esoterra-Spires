package com.esoterra.spires.city;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The tall buildings as they stood when they were new. */
public final class LookTowers {
    public static void main(String[] a) throws Exception {
        Rand r = new Rand(a.length > 1 ? Long.parseLong(a[1]) : 1);
        List<Vox> l = new ArrayList<>();
        l.add(Towers.belfry(r.fork(1), 9, 46));
        l.add(Towers.belfry(r.fork(2), 11, 58));
        l.add(Towers.belfry(r.fork(3), 13, 66));
        l.add(Towers.tiers(r.fork(4), 9.5, 74));
        l.add(Towers.tiers(r.fork(5), 7.5, 56));
        l.add(Towers.ramp(r.fork(6), 9, 58));
        l.add(Towers.terraces(r.fork(7), 25, 56));
        l.add(Towers.twins(r.fork(8), 66));
        l.add(Towers.needle(r.fork(9), 7, 46));
        Row.show(l, Path.of(a[0]), 6);
    }
}
