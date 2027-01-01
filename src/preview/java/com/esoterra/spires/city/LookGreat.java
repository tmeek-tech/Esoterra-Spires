package com.esoterra.spires.city;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The landmarks, new and old. */
public final class LookGreat {
    public static void main(String[] a) throws Exception {
        Rand r = new Rand(3);
        List<Vox> l = new ArrayList<>();
        boolean old = a.length > 1;
        long t = System.nanoTime();
        Vox[] g = {Great.rings(r.fork(1), 96), Great.dome(r.fork(2), 21), Great.mount(r.fork(3), 61, 5)};
        Age.Fate[] f = {new Age.Fate(0.3, 1, 0, 0, 8, 0.6), new Age.Fate(0.3, 1, 0, 1, 7, 0.6), new Age.Fate(0.4, 1, 0, 0, 10, 0.8)};
        for (int i = 0; i < 3; i++) l.add(old ? LookAged.aged(g[i], r.fork(20 + i), f[i]) : g[i]);
        System.out.println((System.nanoTime() - t) / 1000000 + " ms");
        Row.show(l, Path.of(a[0]), 8);
    }
}
