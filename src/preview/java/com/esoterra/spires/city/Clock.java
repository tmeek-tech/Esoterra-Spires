package com.esoterra.spires.city;

import java.nio.file.Path;

/** How long planning takes, warm. */
public final class Clock {
    public static void main(String[] a) throws Exception {
        LookPlan.Tile land = new LookPlan.Tile(Path.of(a[0]));
        for (int k = 0; k < 8; k++) {
            long t = System.nanoTime();
            City c = null;
            int tries = 0;
            for (Site s : Site.find(7 + k, land.x0 + 300, land.z0 + 300, 424, 150, 6, land)) {
                tries++;
                if ((c = City.plan(7 + k, s.x, s.z, s.size, 0.6, Veil.GREEN, land)) != null) break;
            }
            System.out.printf("%d ms, %d tries, %s%n", (System.nanoTime() - t) / 1000000, tries, c == null ? "none" : c.lots.size() + " lots, " + c.streets().size() + " streets, " + c.lots.stream().filter(l -> l.kind == Lot.Kind.SPAN).count() + " spans");
        }
    }
}
