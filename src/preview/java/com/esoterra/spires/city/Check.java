package com.esoterra.spires.city;

import java.util.ArrayDeque;
import java.util.List;
import java.util.TreeMap;

/**
 * Plans many cities on the exported lands and looks for what must never be: drawings that do not fit their lots, great buildings that lie in each other,
 * stone that hangs in the air. Houses share their walls and spans rest on houses, so those are not asked what holds them.
 */
public final class Check {
    public static void main(String[] a) throws Exception {
        int seeds = Integer.parseInt(a[0]);
        int cities = 0, none = 0, wrong = 0, over = 0;
        TreeMap<String, long[]> kinds = new TreeMap<>();
        TreeMap<String, Integer> heroes = new TreeMap<>();
        for (int k = 1; k < a.length; k++) {
            LookPlan.Tile land = new LookPlan.Tile(java.nio.file.Path.of(a[k]));
            for (int s = 1; s <= seeds; s++) {
                City c = null;
                List<Site> sites = Site.find(s, land.x0 + 300, land.z0 + 300, 424, 150, 6, land);
                for (Site site : sites) if ((c = City.plan(s, site.x, site.z, site.size, 0.6, Veil.GREEN, land)) != null) break;
                if (c == null) {
                    none++;
                    continue;
                }
                cities++;
                for (int i = 0; i < c.lots.size(); i++) {
                    Lot l = c.lots.get(i);
                    if (l.kind == Lot.Kind.RINGS || l.kind == Lot.Kind.DOME || l.kind == Lot.Kind.MOUNT) heroes.merge(l.kind.name(), 1, Integer::sum);
                    for (int j = 0; j < i; j++) {
                        Lot o = c.lots.get(j);
                        if (leans(l) || leans(o)) continue;
                        int ox = Math.min(l.x0 + l.w, o.x0 + o.w) - Math.max(l.x0, o.x0), oz = Math.min(l.z0 + l.d, o.z0 + o.d) - Math.max(l.z0, o.z0);
                        if (ox > 2 && oz > 2) {
                            over++;
                            if (over < 12) System.out.println("overlap " + land.x0 + " seed " + s + ": " + l.kind + " and " + o.kind + " by " + ox + " x " + oz + " at " + l.x0 + " " + l.z0);
                        }
                    }
                    if (s > 2) continue;
                    long t = System.nanoTime();
                    Lot.Built b = l.build();
                    long ms = (System.nanoTime() - t) / 1000;
                    long[] q = kinds.computeIfAbsent(l.kind.name(), z -> new long[6]);
                    q[0]++;
                    q[1] += ms;
                    q[2] = Math.max(q[2], ms);
                    if (b.v.w != l.w || b.v.d != l.d) {
                        wrong++;
                        System.out.println("size " + l.kind + " " + l.a + " " + l.b + " " + l.c + ": lot " + l.w + "x" + l.d + ", drawn " + b.v.w + "x" + b.v.d);
                    }
                    q[5] = Math.max(q[5], b.v.hi);
                    if (leans(l)) continue;
                    long[] f = floating(b.v);
                    q[3] += f[0];
                    q[4] += f[1];
                }
            }
        }
        System.out.println(cities + " cities, " + none + " without room, " + wrong + " wrong sizes, " + over + " overlaps, heroes " + heroes);
        System.out.println("kind: number, mean us, worst us, stones, hanging stones, tallest");
        kinds.forEach((n, q) -> System.out.printf("%-10s %5d %8d %8d %9d %6d %4d%n", n, q[0], q[1] / q[0], q[2], q[3], q[4], q[5]));
    }

    private static boolean leans(Lot l) { return l.kind == Lot.Kind.HOUSE || l.kind == Lot.Kind.SPAN; }

    /** Stones of a building, and those that touch nothing that reaches the ground (diagonals do not count). */
    static long[] floating(Vox v) {
        boolean[] held = new boolean[v.a.length];
        ArrayDeque<int[]> open = new ArrayDeque<>();
        long all = 0;
        for (int x = 0; x < v.w; x++) for (int z = 0; z < v.d; z++) for (int y = v.lo; y <= v.hi; y++) {
            if (!Part.stone(v.get(x, y, z))) continue;
            all++;
            if (y <= 1) {
                held[v.i(x, y, z)] = true;
                open.add(new int[]{x, y, z});
            }
        }
        int[][] d = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        long n = 0;
        while (!open.isEmpty()) {
            int[] p = open.poll();
            n++;
            for (int[] q : d) {
                int x = p[0] + q[0], y = p[1] + q[1], z = p[2] + q[2];
                if (x < 0 || z < 0 || x >= v.w || z >= v.d || y < v.lo || y > v.hi) continue;
                int c = v.get(x, y, z);
                if (!Part.stone(c) && Part.part(c) != Part.SOIL && Part.part(c) != Part.MOSS && Part.part(c) != Part.WATER || held[v.i(x, y, z)]) continue;
                held[v.i(x, y, z)] = true;
                open.add(new int[]{x, y, z});
            }
        }
        long hang = 0;
        for (int x = 0; x < v.w; x++) for (int z = 0; z < v.d; z++) for (int y = v.lo; y <= v.hi; y++) if (Part.stone(v.get(x, y, z)) && !held[v.i(x, y, z)]) hang++;
        return new long[]{all, hang};
    }
}
