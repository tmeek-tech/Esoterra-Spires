package com.esoterra.spires.city;

import com.esoterra.spires.look.Scene;
import com.esoterra.spires.look.Stuff;

import java.nio.file.Path;

/** The ruins outside the walls, each shape a few times over, a row to a shape, on ground that rises a little toward the back. */
public final class LookRemains {
    private static final int MANY = 6, WIDE = 22, DEEP = 21;

    /** {@code LookRemains out SHAPE,SHAPE,... seed land veil lush slope} */
    public static void main(String[] a) throws Exception {
        String[] names = a[1].split(",");
        long seed = a.length > 2 ? Long.parseLong(a[2]) : 1;
        String land = a.length > 3 ? a[3] : "woodland";
        Veil veil = a.length > 4 ? Veil.valueOf(a[4]) : Veil.GREEN;
        double lush = a.length > 5 ? Double.parseDouble(a[5]) : 0.6, slope = a.length > 6 ? Double.parseDouble(a[6]) : 0;
        Land flat = new Land() {
            @Override
            public int ground(int x, int z) { return 80; }

            @Override
            public int sea() { return 63; }
        };
        City c = City.plan(seed, 0, 0, 150, lush, veil, flat);
        // far enough from the city for it to have no say
        int ox = 700, oz = 700, sx = MANY * WIDE + 8, sz = names.length * DEEP + 8, y0 = 70;
        Scene s = new Scene(Stuff.dress(land, seed), sx, sz, y0, 50);
        int[] h = new int[sx * sz];
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
            h[x * sz + z] = (int) Math.round(80 + slope * (sz - z) + 1.2 * slope * 10 * Math.sin(x / 19.0));
            for (int y = y0; y <= h[x * sz + z]; y++) s.set(x, y, z, y == h[x * sz + z] ? s.dress.turf(x, z) : s.dress.earth(x, y, z));
        }
        Paint.Sink out = new Paint.Sink() {
            @Override
            public void set(int x, int y, int z, int code) { s.part(x - ox, y, z - oz, x, z, code, s.dress.turf(x, z), s.dress.earth(x, y, z)); }

            @Override
            public boolean open(int x, int y, int z) { return s.open(x - ox, y, z - oz); }

            @Override
            public boolean wet(int x, int y, int z) { return s.wet(x - ox, y, z - oz); }

            @Override
            public boolean firm(int x, int y, int z) { return s.firm(x - ox, y, z - oz); }
        };
        Rand r = new Rand(seed);
        for (int i = 0; i < names.length; i++)
            for (int k = 0; k < MANY; k++) {
                Remains.Shape shape = Remains.Shape.valueOf(names[i]);
                int[] m = shape == Remains.Shape.OUTGATE ? new int[]{k % 2 == 0 ? 4 : 3, 0} : Remains.measures(shape, r), n = Remains.size(shape, m[0], m[1]);
                int x = 4 + k * WIDE + (WIDE - n[0]) / 2, z = 4 + i * DEEP + (DEEP - n[1]) / 2;
                Age.Fate f = shape == Remains.Shape.BASTION || shape == Remains.Shape.OUTGATE || shape == Remains.Shape.TOMBHOUSE ? new Age.Fate(0.5, 0.2 + 0.16 * k, 0.4, k % 2, 2, 0.6) : new Age.Fate(0.5, 1, 0, 0, 0, 0.6);
                Lot l = new Lot(Lot.Kind.REMAIN, ox + x, oz + z, n[0], n[1], h[(x + n[0] / 2) * sz + z + n[1] / 2], 0, r.next(), f, shape.ordinal(), m[0], m[1], null);
                l.outer = true;
                l.tint = k % 3 == 2 ? 1 + k : 0;
                Lot.Built b = l.build();
                for (int px = l.x0 - Age.MARGIN; px < l.x0 + l.w + Age.MARGIN; px++) for (int pz = l.z0 - Age.MARGIN; pz < l.z0 + l.d + Age.MARGIN; pz++)
                    if (px >= ox && pz >= oz && px < ox + sx && pz < oz + sz && b.near(px, pz)) Paint.building(c, b, px, pz, h[(px - ox) * sz + pz - oz], out);
            }
        s.write(Path.of(a[0] + ".vox"));
        System.out.println(sx + " wide, " + sz + " deep, ground at row " + (80 - y0) + " of " + s.sy);
    }
}
