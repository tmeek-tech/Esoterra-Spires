package com.esoterra.spires.city;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntPredicate;

/**
 * The streets of a city, worn by feet rather than drawn with a rule. Each runs the easiest way over the ground from where people came from to where
 * they wanted to go, and falls in with the streets that were there before it wherever one was near. They are looked for on a net of nodes a few
 * blocks apart, then trodden out block by block.
 */
final class Ways {
    /** Blocks from node to node. */
    static final int G = 3;
    private static final int[] DX = {1, 1, 0, -1, -1, -1, 0, 1}, DZ = {0, 1, 1, 1, 0, -1, -1, -1};

    /** One street: the blocks along its middle, how high it lies at each, and how broad it is. */
    record Way(int[] x, int[] z, float[] y, int wide, byte use) {
        int length() { return x.length; }
    }

    private final City c;
    final int x0, z0, n;
    /** How far a node lies from the nearest thing that no street can go through, in nodes; nothing on such a thing. */
    private final short[] room;
    /** The nodes that streets run through. */
    final boolean[] net;
    /** Nodes no street can get to. */
    private final boolean[] lost;
    /** How many nodes it is from each to the nearest street. */
    private final short[] off;
    /** The ground at each node, and how little a foot likes it there: 0 to about 1.5, in stretches. */
    private final float[] high, rough;
    final List<Way> ways = new ArrayList<>();

    // what the search has found, by node and the way it was come by
    private final float[] cost;
    private final int[] from, stamp;
    private int round;
    private float[] heapKey = new float[4096];
    private int[] heapVal = new int[4096];
    private int heap;

    Ways(City c, Rand r) {
        this.c = c;
        int reach = c.radius + 8;
        this.n = 2 * reach / G + 1;
        this.x0 = c.cx - reach;
        this.z0 = c.cz - reach;
        this.room = new short[n * n];
        this.net = new boolean[n * n];
        this.lost = new boolean[n * n];
        this.off = new short[n * n];
        this.high = new float[n * n];
        this.rough = new float[n * n];
        Noise bend = new Noise(r.next()), small = new Noise(r.next());
        for (int k = 0; k < high.length; k++) {
            double x = x(k), z = z(k);
            if (c.outside(x, z) > 6) continue;
            high[k] = (float) c.survey.ground(x, z);
            rough[k] = (float) Math.max(0, 0.5 + 0.75 * bend.at(x / 34, z / 34) + 0.45 * small.at(x / 13, z / 13));
        }
        this.cost = new float[n * n * 8];
        this.from = new int[n * n * 8];
        this.stamp = new int[n * n * 8];
    }

    int x(int node) { return x0 + node / n * G + 1; }

    int z(int node) { return z0 + node % n * G + 1; }

    int node(int x, int z) { return Math.max(0, Math.min(n - 1, Math.floorDiv(x - x0, G))) * n + Math.max(0, Math.min(n - 1, Math.floorDiv(z - z0, G))); }

    /** Looks over the ground for what stands in the way. */
    void survey(IntPredicate shut) {
        for (int k = 0; k < room.length; k++) room[k] = (short) (shut.test(k) ? 0 : 99);
        spread(room);
        measure();
    }

    /** Works out again how far each node lies from a street. */
    void measure() {
        for (int k = 0; k < off.length; k++) off[k] = (short) (net[k] || lost[k] ? 0 : 99);
        spread(off);
    }

    /** Gives a node up, and the ground round it. */
    void lose(int node) {
        lost[node] = true;
        measure();
    }

    private void spread(short[] d) {
        for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) {
            int a = i * n + k, b = d[a];
            if (i > 0) b = Math.min(b, Math.min(d[a - n], k > 0 ? d[a - n - 1] : 99) + 1);
            if (i > 0 && k < n - 1) b = Math.min(b, d[a - n + 1] + 1);
            if (k > 0) b = Math.min(b, d[a - 1] + 1);
            d[a] = (short) b;
        }
        for (int i = n - 1; i >= 0; i--) for (int k = n - 1; k >= 0; k--) {
            int a = i * n + k, b = d[a];
            if (i < n - 1) b = Math.min(b, Math.min(d[a + n], k < n - 1 ? d[a + n + 1] : 99) + 1);
            if (i < n - 1 && k > 0) b = Math.min(b, d[a + n - 1] + 1);
            if (k < n - 1) b = Math.min(b, d[a + 1] + 1);
            d[a] = (short) b;
        }
    }

    int off(int node) { return off[node]; }

    int room(int node) { return room[node]; }

    // ================================================================================================ looking for a way

    /**
     * The easiest way from a node to a goal.
     *
     * @param wide   how broad the street will be
     * @param wander how far it strays for the ground's sake, 0 for not at all
     * @param stiff  what a turn costs
     * @param most   the most it may cost; null is told when there is none for less
     */
    int[] find(int start, IntPredicate goal, int wide, double wander, double stiff, double most) {
        round++;
        heap = 0;
        int need = wide / 2 / G + 1;
        for (int q = 0; q < 8; q++) offer(start * 8 + q, 0, -1);
        while (heap > 0) {
            float key = heapKey[0];
            int s = pop();
            if (key > cost[s] + 1e-4f) continue;
            if (key > most) return null;
            int a = s >> 3, dir = s & 7, i = a / n, k = a % n;
            if (key > 0 && goal.test(a)) return trail(s);
            for (int t = -2; t <= 2; t++) {
                int d = dir + t & 7, ni = i + DX[d], nk = k + DZ[d];
                if (key == 0 && t != 0) continue;
                if (ni < 0 || nk < 0 || ni >= n || nk >= n) continue;
                int b = ni * n + nk;
                if (room[b] < need && !net[b] && !goal.test(b)) continue;
                double len = (d & 1) == 0 ? 1 : 1.55, toll = 1 + wander * rough[b];
                // along a street that is there already it goes by itself; close beside one nobody would tread another
                if (net[b]) toll = 0.4;
                else if (off[b] <= 3) toll += 1.1;
                double up = Math.abs(high[b] - high[a]);
                double v = key + len * toll + 0.8 * up + (t == 0 ? 0 : t == 1 || t == -1 ? 0.45 * stiff : 1.1 * stiff);
                offer(b * 8 + d, (float) v, s);
            }
        }
        return null;
    }

    private int[] trail(int s) {
        int len = 0;
        for (int k = s; k >= 0; k = from[k]) len++;
        int[] t = new int[len];
        for (int k = s; k >= 0; k = from[k]) t[--len] = k >> 3;
        return t;
    }

    private void offer(int s, float key, int by) {
        if (stamp[s] == round && cost[s] <= key) return;
        stamp[s] = round;
        cost[s] = key;
        from[s] = by;
        if (heap == heapKey.length) {
            heapKey = Arrays.copyOf(heapKey, heap * 2);
            heapVal = Arrays.copyOf(heapVal, heap * 2);
        }
        int i = heap++;
        while (i > 0) {
            int p = i - 1 >> 1;
            if (heapKey[p] <= key) break;
            heapKey[i] = heapKey[p];
            heapVal[i] = heapVal[p];
            i = p;
        }
        heapKey[i] = key;
        heapVal[i] = s;
    }

    private int pop() {
        int top = heapVal[0], v = heapVal[--heap];
        float key = heapKey[heap];
        int i = 0;
        while (true) {
            int l = 2 * i + 1;
            if (l >= heap) break;
            if (l + 1 < heap && heapKey[l + 1] < heapKey[l]) l++;
            if (heapKey[l] >= key) break;
            heapKey[i] = heapKey[l];
            heapVal[i] = heapVal[l];
            i = l;
        }
        heapKey[i] = key;
        heapVal[i] = v;
        return top;
    }

    // ================================================================================================ treading it out

    /**
     * Treads a way out: its middle block by block, and its height, which follows the ground no steeper than {@code climb} and meets the streets it
     * begins and ends in where they lie.
     */
    Way tread(int[] nodes, int wide, byte use, float climb) {
        int len = (nodes.length - 1) * G + 1;
        int[] x = new int[len], z = new int[len];
        float[] y = new float[len];
        boolean[] set = new boolean[len];
        for (int k = 0; k < len; k++) {
            int a = nodes[k / G], b = nodes[Math.min(nodes.length - 1, k / G + 1)], f = k % G;
            x[k] = x(a) + Integer.signum(x(b) - x(a)) * f;
            z[k] = z(a) + Integer.signum(z(b) - z(a)) * f;
            byte u = c.use(x[k], z[k]);
            set[k] = City.trodden(u) || u == City.STAIR;
            y[k] = set[k] ? (float) c.level(x[k], z[k]) : (float) c.survey.ground(x[k] + 0.5, z[k] + 0.5);
        }
        for (int pass = 0; pass < 300; pass++) {
            boolean moved = false;
            for (int k = 1; k < len; k++) {
                float d = y[k] - y[k - 1], over = Math.abs(d) - climb;
                if (over <= 0.01f || set[k] && set[k - 1]) continue;
                float m = Math.copySign(over, d);
                if (set[k]) y[k - 1] += m;
                else if (set[k - 1]) y[k] -= m;
                else {
                    y[k] -= m / 2;
                    y[k - 1] += m / 2;
                }
                moved = true;
            }
            if (!moved) break;
        }
        for (int a : nodes) net[a] = true;
        Way w = new Way(x, z, y, wide, use);
        ways.add(w);
        c.tread(w);
        return w;
    }
}
