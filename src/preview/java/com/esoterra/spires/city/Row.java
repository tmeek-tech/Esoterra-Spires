package com.esoterra.spires.city;

import com.esoterra.spires.look.Scene;
import com.esoterra.spires.look.Stuff;

import java.nio.file.Path;
import java.util.List;

/** Drawings side by side on a lawn. */
final class Row {
    private Row() {}

    static void show(List<Vox> l, Path p, int gap) throws Exception { show(l, p, gap, "woodland", 0); }

    static void show(List<Vox> l, Path p, int gap, String land, int tint) throws Exception {
        int w = gap, d = 0, h = 0;
        for (Vox v : l) {
            w += v.w + gap;
            d = Math.max(d, v.d);
            h = Math.max(h, v.hi);
        }
        Scene s = new Scene(Stuff.dress(land, 5), w + 40, d + 80, -6, h + 20);
        for (int x = 0; x < s.sx; x++) for (int z = 0; z < s.sz; z++) for (int y = -6; y <= 0; y++) s.set(x, y, z, y == 0 ? s.dress.turf(x, z) : s.dress.earth(x, y, z));
        int x = 20 + gap;
        StringBuilder b = new StringBuilder();
        for (Vox v : l) {
            s.stamp(v, tint < 0 ? 1 + (l.indexOf(v) * 3) % 8 : tint, x, 0, 30 + (d - v.d) / 2);
            b.append(x + v.w / 2).append(' ');
            x += v.w + gap;
        }
        s.write(p);
        System.out.println(s.sx + " wide " + s.sz + " deep " + s.sy + " high, middles at " + b);
    }
}
