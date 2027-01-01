package com.esoterra.spires.look;

import com.esoterra.spires.city.Dress;
import com.esoterra.spires.city.Part;
import com.esoterra.spires.city.Vox;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A block of the world for tools/look/render: numbers in a list of blocks, the first of them those of a {@link Dress}. */
public final class Scene {
    public final int sx, sy, sz, y0;
    final short[] a;
    public final Dress dress;
    private final List<String> more = new ArrayList<>();
    private final Map<String, Integer> number = new HashMap<>();
    private final boolean[] soft, wet, firm;

    public Scene(Dress dress, int sx, int sz, int y0, int sy) {
        this.dress = dress;
        this.sx = sx;
        this.sy = sy;
        this.sz = sz;
        this.y0 = y0;
        this.a = new short[sx * sy * sz];
        this.soft = new boolean[65536];
        this.wet = new boolean[65536];
        this.firm = new boolean[65536];
        List<String> f = dress.forms();
        for (int i = 0; i < f.size(); i++) {
            soft[i] = soft(f.get(i));
            wet[i] = f.get(i).equals("minecraft:water");
            firm[i] = firm(f.get(i));
        }
    }

    private static boolean soft(String s) {
        String n = s.replaceAll("\\[.*", "").replaceAll(".*:", "");
        return List.of("air", "grass", "fern", "dead_bush", "vine", "ivy", "moss", "moss_carpet", "weeds", "weeping_ivy", "weeping_ivy_plant", "hanging_moss", "hanging_moss_plant", "dune_grass", "beach_grass", "hanging_roots", "snow", "lily_pad", "oak_leaf_pile",
                "oxeye_daisy", "cornflower", "azure_bluet", "allium", "poppy", "lily_of_the_valley", "pink_tulip", "orange_tulip", "blue_orchid").contains(n) || n.endsWith("leaf_pile") || n.endsWith("_layer_block");
    }

    private static boolean firm(String s) { return !soft(s) && !s.contains("type=bottom") && !s.contains("half=bottom") && !s.contains("_wall") && !s.contains("_pane") && !s.equals("minecraft:water"); }

    /** The number of a block that is no part of a city. */
    public int block(String name) {
        return number.computeIfAbsent(name, k -> {
            more.add(k);
            int n = dress.forms().size() + more.size() - 1;
            soft[n] = soft(k);
            wet[n] = k.equals("minecraft:water");
            firm[n] = firm(k);
            return n;
        });
    }

    private int i(int x, int y, int z) { return (x * sz + z) * sy + y - y0; }

    private boolean in(int x, int y, int z) { return x >= 0 && y >= y0 && z >= 0 && x < sx && y < y0 + sy && z < sz; }

    public void set(int x, int y, int z, int number) { if (in(x, y, z)) a[i(x, y, z)] = (short) number; }

    public int get(int x, int y, int z) { return in(x, y, z) ? a[i(x, y, z)] & 0xffff : 0; }

    public boolean open(int x, int y, int z) { return soft[get(x, y, z)]; }

    public boolean wet(int x, int y, int z) { return wet[get(x, y, z)]; }

    public boolean firm(int x, int y, int z) { return firm[get(x, y, z)]; }

    /** Sets a part of a city; {@code turf} and {@code earth}: the land's there. */
    public void part(int x, int y, int z, int wx, int wz, int code, int turf, int earth) {
        int f = dress.form(code, wx, y, wz, b -> !dress.climbers().contains(b) || b.equals(dress.climbers().get(0)));
        if (f == Dress.LEAVE) return;
        set(x, y, z, switch (f) {
            case Dress.TURF -> turf;
            case Dress.TURF_HALF -> half(turf);
            case Dress.EARTH -> earth;
            case Dress.WOOD -> block("minecraft:oak_wood");
            case Dress.LEAVES -> block("minecraft:oak_leaves[persistent=true]");
            case Dress.FLOWER -> block("minecraft:oxeye_daisy");
            default -> f;
        });
    }

    private String name(int n) { return n < dress.forms().size() ? dress.forms().get(n) : more.get(n - dress.forms().size()); }

    /** Half a block of some ground, as Terrain Slabs has it. */
    private int half(int turf) {
        String s = name(turf), n = s.replaceAll("\\[.*", "").replaceAll(".*:", "");
        String of = Map.of("grass_block", "grass", "coarse_dirt", "coarse", "moss_block", "moss").getOrDefault(n, n);
        return block("terrain_slabs:" + of + "_slab[type=bottom]");
    }

    public void stamp(Vox v, int tint, int x0, int y, int z0) {
        for (int x = 0; x < v.w; x++)
            for (int z = 0; z < v.d; z++)
                for (int r = v.lo; r <= v.hi; r++) {
                    int c = v.get(x, r, z);
                    if (c == 0 || Part.grown(c) && !open(x0 + x, y + r, z0 + z)) continue;
                    part(x0 + x, y + r, z0 + z, x0 + x, z0 + z, Part.tinted(c, tint), dress.turf(x, z), dress.earth(x, r, z));
                }
    }

    public void write(Path p) throws IOException {
        List<String> all = new ArrayList<>(dress.forms());
        all.addAll(more);
        StringBuilder l = new StringBuilder("[");
        for (String s : all) l.append(l.length() > 1 ? ",\n" : "").append('"').append(s).append('"');
        Files.writeString(Path.of(p.toString().replace(".vox", ".forms")), l.append("]").toString());
        try (OutputStream o = new BufferedOutputStream(Files.newOutputStream(p), 1 << 20)) {
            ByteBuffer h = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN);
            h.putInt(0x32584F56).putInt(sx).putInt(sy).putInt(sz).putInt(y0);
            o.write(h.array());
            ByteBuffer b = ByteBuffer.allocate(2 * sy).order(ByteOrder.LITTLE_ENDIAN);
            for (int i = 0; i < a.length; i += sy) {
                b.clear();
                for (int k = 0; k < sy; k++) b.putShort(a[i + k]);
                o.write(b.array());
            }
        }
    }
}
