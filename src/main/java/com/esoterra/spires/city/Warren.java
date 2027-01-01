package com.esoterra.spires.city;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntPredicate;

import static com.esoterra.spires.city.Quarter.*;

/**
 * The lanes of one level of a city in the rock. Each was dug the easiest way from somewhere to the nearest lane there was, so they wind, fork and run into one
 * another. They are looked for on a net of nodes a few blocks apart.
 */
final class Warren {
    /** Blocks from node to node. */
    private static final int G = 3;
    private static final int[] NX = {1, 1, 0, -1, -1, -1, 0, 1}, NZ = {0, 1, 1, 1, 0, -1, -1, -1};

    final Quarter q;
    private final int n, m;
    private final float[] toll;
    private final boolean[] shut, net;
    private final float[] cost;
    private final int[] from;
    /** How far a lane is off its nodes at a place, so that none runs straight for long: east and south. */
    private final java.util.function.ToDoubleBiFunction<Integer, Integer> east, south;

    /** @param hard how hard the rock is at a column: 0 to about 2, or less than nothing where nobody may dig */
    Warren(Quarter q, java.util.function.IntToDoubleFunction hard, java.util.function.ToDoubleBiFunction<Integer, Integer> east, java.util.function.ToDoubleBiFunction<Integer, Integer> south) {
        this.q = q;
        this.east = east;
        this.south = south;
        this.n = q.w / G;
        this.m = q.d / G;
        toll = new float[n * m];
        shut = new boolean[n * m];
        net = new boolean[n * m];
        cost = new float[n * m * 8];
        from = new int[n * m * 8];
        for (int k = 0; k < toll.length; k++) {
            double h = hard.applyAsDouble(q.g(x(k), z(k)));
            toll[k] = (float) Math.max(0, h);
            shut[k] = h < 0;
        }
    }

    int x(int node) { return node / m * G + 1; }

    int z(int node) { return node % m * G + 1; }

    int node(int x, int z) { return Math.max(0, Math.min(n - 1, x / G)) * m + Math.max(0, Math.min(m - 1, z / G)); }

    boolean open(int node) { return !shut[node]; }

    boolean joined(int node) { return net[node]; }

    /** Counts a stretch of ground that is walked on already as lanes. */
    void join(int x, int z) { net[node(x, z)] = true; }

    /** Digs from a place to the nearest lane there is, or to another place where there is none yet. */
    boolean dig(int x, int z, int wide, byte use, IntPredicate goal) {
        int start = node(x, z);
        Arrays.fill(cost, Float.MAX_VALUE);
        java.util.PriorityQueue<long[]> heap = new java.util.PriorityQueue<>((a, b) -> Long.compare(a[0], b[0]));
        for (int d = 0; d < 8; d++) {
            cost[start * 8 + d] = 0;
            from[start * 8 + d] = -1;
            heap.add(new long[]{0, start * 8L + d});
        }
        while (!heap.isEmpty()) {
            long[] top = heap.poll();
            int s = (int) top[1], a = s >> 3, dir = s & 7;
            if (top[0] / 1000f > cost[s] + 0.01f) continue;
            if (a != start && goal.test(a)) {
                List<Integer> path = new ArrayList<>();
                for (int k = s; k >= 0; k = from[k]) path.add(k >> 3);
                int[] lane = new int[path.size() + 1];
                lane[0] = wide;
                for (int k = 0; k < path.size(); k++) lane[k + 1] = path.get(path.size() - 1 - k);
                tread(lane, use);
                return true;
            }
            for (int t = -2; t <= 2; t++) {
                int d = dir + t & 7, i = a / m + NX[d], k = a % m + NZ[d];
                if (i < 1 || k < 1 || i >= n - 1 || k >= m - 1) continue;
                int b = i * m + k;
                if (shut[b] && !goal.test(b)) continue;
                double v = cost[s] + ((d & 1) == 0 ? 1 : 1.5) * (net[b] ? 0.5 : 1 + 1.6 * toll[b]) + Math.abs(t) * 0.55;
                if (v >= cost[b * 8 + d]) continue;
                cost[b * 8 + d] = (float) v;
                from[b * 8 + d] = s;
                heap.add(new long[]{(long) (v * 1000), b * 8L + d});
            }
        }
        return false;
    }

    private void tread(int[] lane, byte use) {
        int wide = lane[0];
        double r = wide / 2.0;
        for (int k = 1; k < lane.length; k++) {
            net[lane[k]] = true;
            int to = k + 1 < lane.length ? lane[k + 1] : lane[k];
            double ax = x(lane[k]) + east.applyAsDouble(x(lane[k]), z(lane[k])), az = z(lane[k]) + south.applyAsDouble(x(lane[k]), z(lane[k]));
            double bx = x(to) + east.applyAsDouble(x(to), z(to)), bz = z(to) + south.applyAsDouble(x(to), z(to));
            for (int s = 0; s <= 5; s++) {
                double cx = Math.rint(ax + (bx - ax) * s / 5) + ((wide & 1) == 0 ? 0.5 : 0), cz = Math.rint(az + (bz - az) * s / 5) + ((wide & 1) == 0 ? 0.5 : 0);
                for (int i = (int) (cx - r - 1); i <= cx + r + 1; i++) for (int j = (int) (cz - r - 1); j <= cz + r + 1; j++) {
                    if (Math.max(Math.abs(i - cx), Math.abs(j - cz)) > r - 0.5 + 0.01 || !q.on(i, j)) continue;
                    byte u = q.use(i, j);
                    if (u == ROCK || u == FREE || u == LANE && use == STREET) q.use[q.g(i, j)] = use;
                }
            }
        }
    }
}
