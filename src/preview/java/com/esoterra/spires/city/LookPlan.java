package com.esoterra.spires.city;

import com.esoterra.spires.look.Scene;
import com.esoterra.spires.look.Stuff;

import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/** A whole city on a stretch of land exported from the game ({@code /spires dev land}). */
public final class LookPlan {
    static final class Tile implements Land {
        final int x0, z0, n, step, sea;
        final short[] h, b;
        final List<String> names;

        Tile(Path p) throws Exception {
            ByteBuffer q = ByteBuffer.wrap(Files.readAllBytes(Path.of(p + ".land")));
            x0 = q.getInt();
            z0 = q.getInt();
            n = q.getInt();
            step = q.getInt();
            sea = q.getInt();
            h = new short[n * n];
            b = new short[n * n];
            for (int i = 0; i < n * n; i++) {
                h[i] = q.getShort();
                b[i] = q.getShort();
            }
            names = Files.readAllLines(Path.of(p + ".biomes"));
        }

        double at(double x, double z) {
            double u = Math.max(0, Math.min(n - 1.001, (x - x0) / step)), v = Math.max(0, Math.min(n - 1.001, (z - z0) / step));
            int i = (int) u, k = (int) v;
            double fu = u - i, fv = v - k;
            return (h[i * n + k] * (1 - fu) + h[(i + 1) * n + k] * fu) * (1 - fv) + (h[i * n + k + 1] * (1 - fu) + h[(i + 1) * n + k + 1] * fu) * fv;
        }

        String biome(int x, int z) {
            int i = Math.max(0, Math.min(n - 1, (x - x0) / step)), k = Math.max(0, Math.min(n - 1, (z - z0) / step));
            return names.get(b[i * n + k]);
        }

        @Override
        public int ground(int x, int z) { return (int) Math.round(at(x, z)); }

        @Override
        public int sea() { return sea; }
    }

    static void tree(Scene s, int x, int y, int z, int size, long seed) {
        Rand r = new Rand(Rand.hash(seed, x, z));
        int tall = size == 2 ? r.between(9, 13) : size == 1 ? r.between(6, 8) : r.between(4, 6), log = s.block("minecraft:oak_log[axis=y]"), leaf = s.block("minecraft:oak_leaves");
        double q = size == 2 ? 5.2 : size == 1 ? 3.6 : 2.5;
        for (int k = 1; k <= tall; k++) s.set(x, y + k, z, log);
        int b = (int) Math.ceil(q) + 1;
        for (int i = -b; i <= b; i++) for (int k = -b; k <= b; k++) for (int j = -b; j <= b; j++) {
            double o = Math.sqrt(i * i + k * k + j * j * 2.2);
            if (o < q + 0.8 * (r.unit() - 0.5) && s.open(x + i, y + tall + j, z + k)) s.set(x + i, y + tall + j, z + k, leaf);
        }
    }

    public static void main(String[] a) throws Exception {
        Tile land = new Tile(Path.of(a[0]));
        int size = a.length > 3 ? Integer.parseInt(a[3]) : 215, half = a.length > 4 ? Integer.parseInt(a[4]) : 400;
        long seed = Long.parseLong(a[2]);
        long ts = System.nanoTime();
        City found = null;
        double lush = a.length > 5 ? Double.parseDouble(a[5]) : 0.6;
        Veil veil = a.length > 6 ? Veil.valueOf(a[6]) : Veil.GREEN;
        List<Site> sites = Site.find(seed, land.x0 + 300, land.z0 + 300, 424, 150, 6, land);
        for (Site site : sites) {
            found = City.plan(seed, site.x, site.z, site.size, lush, veil, land);
            System.out.println("site " + site.x + " " + site.z + " size " + site.size + " score " + site.score + (found == null ? " refused" : ""));
            if (found != null) break;
        }
        if (found == null) return;
        City c = found;
        int cx = c.cx, cz = c.cz;
        String here = land.biome(cx, cz);
        long t = ts;
        System.out.printf("%s: planned in %d ms, radius %s, %d lots, %d trees, axis %d%n", here, (System.nanoTime() - t) / 1000000, c == null ? "none" : c.radius, c == null ? 0 : c.lots.size(), c == null ? 0 : c.trees.size(), c == null ? 0 : c.axis);
        if (c == null) return;
        map(c, new File(a[1] + "_map.png"));
        if (half == 0) return;
        String dressed = a.length > 7 ? a[7] : Stuff.land(here);
        Dress dress = Stuff.dress(dressed, seed);
        System.out.println(dressed + " of " + dress.stones() + ", " + dress.forms().size() + " blocks");
        int ox = cx - half, oz = cz - half, y0 = Math.max(40, (int) c.level(cx, cz) - 50);
        Scene s = new Scene(dress, 2 * half, 2 * half, y0, Math.min(300, (int) c.level(cx, cz) + 165) - y0);
        int stone = s.block("minecraft:stone"), sand = s.block("minecraft:sand"), water = s.block("minecraft:water");
        boolean dry = dress.veil.buries();
        // the land's top block, column by column, as the game would find it there
        int[] tops = new int[4 * half * half];
        for (int x = 0; x < 2 * half; x++)
            for (int z = 0; z < 2 * half; z++) {
                int wx = ox + x, wz = oz + z;
                double raw = land.at(wx + 0.5, wz + 0.5), hold = Math.abs(wx - cx) > c.radius + 40 || Math.abs(wz - cz) > c.radius + 40 ? 0 : c.hold(wx, wz);
                int h = (int) Math.round(hold > 0 ? raw + (c.drawn(wx, wz) - raw) * hold : raw);
                tops[x * 2 * half + z] = h;
                for (int y = y0; y <= h; y++) s.set(x, y, z, h < land.sea ? sand : y == h ? dress.turf(wx, wz) : y > h - 4 ? dress.earth(wx, y, wz) : stone);
                for (int y = h + 1; y < land.sea; y++) s.set(x, y, z, water);
                // woods outside, so the city has something to stand beside
                if (hold < 0.4 && h > land.sea && !dry && !c.ruined(wx - 2, wz - 2, wx + 2, wz + 2)) {
                    String b = land.biome(wx, wz);
                    double w = b.contains("forest") || b.contains("wood") || b.contains("taiga") || b.contains("jungle") || b.contains("dell") ? 0.016 : b.contains("plains") || b.contains("prairie") || b.contains("heath") ? 0.0012 : 0.004;
                    if (Rand.unit(77, wx, wz) < w) tree(s, x, h, z, Rand.unit(78, wx, wz) < 0.3 ? 2 : 1, 5);
                }
            }
        Paint.Sink out = new Paint.Sink() {
            @Override
            public void set(int x, int y, int z, int code) { s.part(x - ox, y, z - oz, x, z, code, dress.turf(x, z), dress.earth(x, y, z)); }

            @Override
            public boolean open(int x, int y, int z) { return s.open(x - ox, y, z - oz); }

            @Override
            public boolean wet(int x, int y, int z) { return s.wet(x - ox, y, z - oz); }

            @Override
            public boolean firm(int x, int y, int z) { return s.firm(x - ox, y, z - oz); }
        };
        t = System.nanoTime();
        int reach = Math.min(half - 2, Outskirts.REACH);
        for (int x = cx - reach; x <= cx + reach; x++) for (int z = cz - reach; z <= cz + reach; z++) Paint.ground(c, x, z, tops[(x - ox) * 2 * half + z - oz], out);
        long tg = System.nanoTime() - t, tb = 0, slow = 0, cells = 0;
        int[] top = new int[4 * half * half];
        for (Lot l : c.lots) {
            if (l.x0 + l.w < ox - 8 || l.z0 + l.d < oz - 8 || l.x0 > ox + 2 * half + 8 || l.z0 > oz + 2 * half + 8) continue;
            long q = System.nanoTime();
            Lot.Built b = l.build();
            cells += b.v.a.length;
            q = System.nanoTime() - q;
            tb += q;
            slow = Math.max(slow, q);
            for (int x = l.x0 - Age.MARGIN; x < l.x0 + l.w + Age.MARGIN; x++) for (int z = l.z0 - Age.MARGIN; z < l.z0 + l.d + Age.MARGIN; z++) {
                if (x < ox || z < oz || x >= ox + 2 * half || z >= oz + 2 * half) continue;
                Paint.building(c, b, x, z, tops[(x - ox) * 2 * half + z - oz], out);
                top[(x - ox) * 2 * half + z - oz] = Math.max(top[(x - ox) * 2 * half + z - oz], b.hi());
            }
        }
        t = System.nanoTime();
        for (int x = cx - reach; x <= cx + reach; x++) for (int z = cz - reach; z <= cz + reach; z++) {
            int h = tops[(x - ox) * 2 * half + z - oz];
            Paint.veil(c, x, z, h, Math.max(h + 14, top[(x - ox) * 2 * half + z - oz]), out);
        }
        for (City.Tree q : c.trees) if (Math.abs(q.x() - cx) < reach && Math.abs(q.z() - cz) < reach && !dry) tree(s, q.x() - ox, q.y(), q.z() - oz, q.size(), 5);
        System.out.printf("ground %d ms, buildings %d ms (slowest %d ms, %d M cells), veil %d ms%n", tg / 1000000, tb / 1000000, slow / 1000000, cells / 1000000, (System.nanoTime() - t) / 1000000);
        s.write(Path.of(a[1] + ".vox"));
        // where one could stand and look along a street: x y z of the eye, then of what it looks at
        StringBuilder w = new StringBuilder();
        for (Ways.Way q : c.streets()) for (int k = 12; k + 26 < q.length(); k += 34) {
            int x = q.x()[k], z = q.z()[k], e = Math.min(q.length() - 1, k + 26), y = (int) q.y()[k];
            while (y < y0 + s.sy - 2 && (!s.open(x - ox, y + 1, z - oz) || !s.open(x - ox, y + 2, z - oz))) y++;
            w.append(q.use()).append(' ').append(x - ox + 0.5).append(' ').append(y + 2.7).append(' ').append(z - oz + 0.5).append(' ').append(q.x()[e] - ox + 0.5).append(' ').append(q.y()[e] + 6).append(' ').append(q.z()[e] - oz + 0.5).append('\n');
        }
        java.nio.file.Files.writeString(Path.of(a[1] + ".eyes"), w.toString());
        // and what stands outside the walls, and where
        w.setLength(0);
        for (Lot l : c.lots) if (l.outer) w.append(l.kind == Lot.Kind.REMAIN ? Remains.shape(l.a).name() : l.thing == null ? l.kind.name() : l.thing).append(' ').append(l.x0 + l.w / 2 - ox).append(' ').append(l.y).append(' ').append(l.z0 + l.d / 2 - oz)
                .append(" turn ").append(l.turn).append(" size ").append(l.w).append(' ').append(l.d).append('\n');
        java.nio.file.Files.writeString(Path.of(a[1] + ".ruins"), w.toString());
        System.out.println("middle " + half + " " + (int) c.level(cx, cz) + " " + half + ", from " + ox + " " + oz);
    }

    /** The plan from above. */
    static void map(City c, File f) throws Exception {
        int n = Outskirts.REACH + 6;
        BufferedImage im = new BufferedImage(2 * n, 2 * n, BufferedImage.TYPE_INT_RGB);
        int[] col = {0x6f8f56, 0xf0e4c0, 0xe2d6b0, 0xd2c49c, 0xf6ecd0, 0x86b060, 0x9a917c, 0xc9b79a, 0xffffff, 0x5a8fd0, 0x54503f};
        for (int x = -n; x < n; x++) for (int z = -n; z < n; z++) {
            int wx = c.cx + x, wz = c.cz + z, u = c.use(wx, wz), k = col[u];
            double sh = 1 + 0.12 * (c.level(wx, wz) - c.level(wx + 1, wz + 1));
            if (c.survey.wet(wx, wz) && u == 0) k = 0x3f6fb0;
            if (c.wall(wx, wz) != null) k = 0x5c5346;
            // what lies outside the walls
            int o = c.outskirts().at(wx, wz) & Outskirts.WHAT;
            if (u == 0 && o != Outskirts.NONE && o != Outskirts.RUIN) k = new int[]{0, 0xd8cba4, 0xb9ab84, 0x9c9a62, 0x8d8a78, 0x8f8f86, 0x6a6a60, 0x3f3a33, 0x5a544a, 0x77705f}[o];
            int r = (int) Math.min(255, (k >> 16 & 255) * sh), g = (int) Math.min(255, (k >> 8 & 255) * sh), b = (int) Math.min(255, (k & 255) * sh);
            im.setRGB(x + n, z + n, r << 16 | g << 8 | b);
        }
        for (Lot l : c.lots) {
            int pad = l.kind == Lot.Kind.HOUSE ? l.house.pad() : l.kind == Lot.Kind.PALACE ? 3 : 0;
            int k = switch (l.kind) {
                case RINGS, DOME, MOUNT -> 0xb0452e;
                case BELFRY, TIERS, RAMP, TERRACES, TWINS, NEEDLE -> 0xc8743a;
                case NAVE, TEMPLE, ROTUNDA, THEATRE, BATHS -> 0x7a4fa0;
                case PALACE -> 0x4f6f8f;
                case HOUSE -> new java.awt.Color(java.awt.Color.HSBtoRGB(0.06f + 0.012f * l.tint, 0.28f, 0.42f + 0.07f * Math.min(7, l.house.storeys))).getRGB();
                case AQUEDUCT -> 0x3f9fb0;
                case SPAN -> 0xd03030;
                case REMAIN -> switch (Remains.shape(l.a).sort) {
                    case TRACE -> 0x4c5a3a;
                    case WALL -> 0x7a4a2a;
                    case SHELL -> 0xa03a28;
                    case WAYSIDE -> 0x4a3f6a;
                    case WORK -> 0x2f2a24;
                };
                default -> 0x3a3a3a;
            };
            for (int x = l.x0 + pad; x < l.x0 + l.w - pad; x++) for (int z = l.z0 + pad; z < l.z0 + l.d - pad; z++) {
                boolean line = x == l.x0 + pad || z == l.z0 + pad || x == l.x0 + l.w - 1 - pad || z == l.z0 + l.d - 1 - pad;
                if (!line && l.kind != Lot.Kind.HOUSE && l.kind != Lot.Kind.PALACE && l.kind != Lot.Kind.SPAN) continue;
                int i = x - c.cx + n, j = z - c.cz + n;
                if (i >= 0 && j >= 0 && i < 2 * n && j < 2 * n) im.setRGB(i, j, line && (l.kind == Lot.Kind.HOUSE || l.kind == Lot.Kind.PALACE) ? 0x2b2620 : k);
            }
        }
        for (City.Tree t : c.trees) for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) im.setRGB(t.x() - c.cx + n + i, t.z() - c.cz + n + k, 0x1f5f2f);
        BufferedImage big = new BufferedImage(4 * n, 4 * n, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 4 * n; x++) for (int z = 0; z < 4 * n; z++) big.setRGB(x, z, im.getRGB(x / 2, z / 2));
        ImageIO.write(big, "png", f);
    }
}
