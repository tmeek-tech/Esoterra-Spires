package com.esoterra.spires.city;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** How many blocks a city's outline has: Distant Horizons keeps no structure of a quarter of a million or more. */
public final class Weigh {
    public static void main(String[] a) throws Exception {
        for (int f = 1; f < a.length; f++) for (Veil veil : new Veil[]{Veil.GREEN, Veil.SAND}) for (int k = 1; k <= 2; k++) {
            LookPlan.Tile land = new LookPlan.Tile(Path.of(a[f]));
            City c = null;
            for (Site s : Site.find(k, land.x0 + 300, land.z0 + 300, 424, 150, 6, land)) if ((c = City.plan(k, s.x, s.z, s.size, veil.buries() ? 0.08 : 0.6, veil, land)) != null) break;
            if (c == null) continue;
            double far = Double.parseDouble(a[0]);
            List<Lot.Built> built = new ArrayList<>();
            for (Lot l : c.lots) if (Math.hypot(l.x0 + l.w / 2.0 - c.cx, l.z0 + l.d / 2.0 - c.cz) < far) built.add(l.build());
            long[] n = new long[2];
            java.util.HashSet<Long> at = new java.util.HashSet<>();
            Paint.outline(c, built, c.cx - 140, c.cz - 140, c.cx + 140, c.cz + 140, far + 6, new Paint.Sink() {
                @Override
                public void set(int x, int y, int z, int code) {
                    n[0]++;
                    at.add((long) (x & 1023) << 40 | (long) (z & 1023) << 20 | y);
                }

                @Override
                public boolean open(int x, int y, int z) { return true; }
            });
            System.out.println(a[f] + " " + veil + " " + k + ": " + built.size() + " buildings, " + at.size() + " blocks (" + n[0] + " set)");
        }
    }
}
