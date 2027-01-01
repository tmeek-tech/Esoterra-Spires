package com.esoterra.spires.city;

import com.esoterra.spires.look.Stuff;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * One of the cities below, for tools/look/render: {@code LookDeep reaches|gardens OUT seed x y z turn [rock file]}. A rock file says what the land is round it: six
 * ints (corner x y z, size x y z) and a byte for each block, y fastest, then z, then x: 0 air, 1 rock, 2 water, 3 lava. Without one all is rock.
 */
public final class LookDeep {
    private LookDeep() {}

    record Rock(int x0, int y0, int z0, int nx, int ny, int nz, byte[] a) implements Deep.Hollow {
        static Rock read(String file) throws IOException {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(Path.of(file))))) {
                int[] q = new int[6];
                for (int i = 0; i < 6; i++) q[i] = in.readInt();
                return new Rock(q[0], q[1], q[2], q[3], q[4], q[5], in.readAllBytes());
            }
        }

        int at(int x, int y, int z) {
            int i = x - x0, j = y - y0, k = z - z0;
            return i < 0 || j < 0 || k < 0 || i >= nx || j >= ny || k >= nz ? 1 : a[(i * nz + k) * ny + j];
        }

        @Override
        public boolean rock(int x, int y, int z) { return at(x, y, z) == 1; }
    }

    public static void main(String[] a) throws Exception {
        String kind = a[0], out = a[1];
        long seed = Long.parseLong(a[2]);
        int x = Integer.parseInt(a[3]), y = Integer.parseInt(a[4]), z = Integer.parseInt(a[5]), turn = Integer.parseInt(a[6]);
        Rock rock = a.length > 7 ? Rock.read(a[7]) : null;
        Deep.Hollow land = rock == null ? (i, j, k) -> true : rock;
        Deep c = null;
        for (int k = 0; k < 2; k++) {
            long t = System.nanoTime();
            c = make(kind, seed, x, y, z, turn, land);
            System.out.println("planned in " + (System.nanoTime() - t) / 1000000 + " ms");
        }
        Dress dress = Stuff.dress(kind, seed);
        System.out.println(dress.stones() + "; " + dress.forms().size() + " blocks");
        List<String> forms = new ArrayList<>(dress.forms());
        int stone = forms.size(), water = stone + 1;
        forms.add(kind.equals("gardens") && Stuff.has("esoterra_depths:black_dripstone") ? "esoterra_depths:black_dripstone" : "minecraft:deepslate[axis=y]");
        forms.add("minecraft:water");
        int m = 14, sx = c.w + 2 * m, sz = c.d + 2 * m, y0 = c.lo() - 6, sy = c.hi() - y0 + 14;
        ByteBuffer b = ByteBuffer.allocate(20 + 2 * sx * sy * sz).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x32584F56).putInt(sx).putInt(sy).putInt(sz).putInt(y0);
        for (int i = 0; i < sx; i++) for (int k = 0; k < sz; k++) for (int j = 0; j < sy; j++) {
            int wx = c.x0 - m + i, wy = y0 + j, wz = c.z0 - m + k, code = c.at(wx, wy, wz), there = rock == null ? 1 : rock.at(wx, wy, wz), f = there == 1 ? stone : there == 2 ? water : 0;
            if (code != 0 && !(Part.part(code) == Part.NATIVE && there == 1)) {
                int g = dress.form(code, wx, wy, wz, q -> true);
                if (g >= 0) f = g;
                else if (g != Dress.LEAVE) throw new IllegalStateException("no block for " + Part.part(code));
            }
            b.putShort((short) f);
        }
        // the game's own piece, which only the game has: lines of x, y, z and block, counted from the piece's corner (LOOK_PORTAL names the file)
        String portal = System.getenv("LOOK_PORTAL");
        if (portal != null && c instanceof Reaches) for (String l : Files.readAllLines(Path.of(portal))) {
            String[] p = l.split("\t");
            int i = Reaches.PX + Integer.parseInt(p[0]) + m, j = c.y0 + Reaches.PY + Integer.parseInt(p[1]) - y0, k = Reaches.PZ + Integer.parseInt(p[2]) + m;
            if (!forms.contains(p[3])) forms.add(p[3]);
            b.putShort(20 + 2 * ((i * sz + k) * sy + j), (short) forms.indexOf(p[3]));
        }
        try (OutputStream o = new BufferedOutputStream(Files.newOutputStream(Path.of(out + ".vox")))) { o.write(b.array()); }
        StringBuilder s = new StringBuilder("[");
        for (String f : forms) s.append(s.length() > 1 ? "," : "").append('"').append(f).append('"');
        Files.writeString(Path.of(out + ".forms"), s.append("]").toString());
        Files.writeString(Path.of(out + ".org"), (c.x0 - m) + " " + (c.z0 - m) + " " + y0);
        Files.writeString(Path.of(out + ".places"), places(c));
        if (c instanceof Gardens g) {
            System.out.println(g.reach());
            Files.write(Path.of(out + ".sights"), g.sights);
            for (int k = 0; k < 5; k++) Files.writeString(Path.of(out + ".map" + k), g.map(k));
        }
        System.out.println("corner " + c.x0 + " " + c.y0 + " " + c.z0 + ", " + c.chests().size() + " chests, " + c.dens().size() + " dens" + (c instanceof Reaches q ? ", sculk on " + Math.round(100 * q.share()) + " % of the streets" : ""));
    }

    /** Where things are in the drawing (as long as it is not turned), for pictures of them. */
    private static String places(Deep c) {
        StringBuilder s = new StringBuilder();
        for (Deep.Den d : c.dens()) s.append(String.format(java.util.Locale.ROOT, "den %.0f %d %.0f %.2f %.2f%n", d.x() - 0.5 - c.x0, d.foot() - c.y0, d.z() - 0.5 - c.z0, d.dx(), d.dz()));
        for (Deep.Chest d : c.chests()) s.append("chest ").append(d.x() - c.x0).append(' ').append(d.y() - c.y0).append(' ').append(d.z() - c.z0).append(' ').append(d.loot()).append('\n');
        return s.toString();
    }

    static Deep make(String kind, long seed, int x, int y, int z, int turn, Deep.Hollow land) {
        return kind.equals("gardens") ? new Gardens(seed, x, y, z, land) : new Reaches(seed, x, y, z, turn, land);
    }
}
