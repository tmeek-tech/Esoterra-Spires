package com.esoterra.spires.city;

/** Seeded chance, the same on every machine and in every thread: a splitmix64 stream, and hashes of places. */
public final class Rand {
    private long s;

    public Rand(long seed) { s = seed; }

    public static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    public static long hash(long seed, long a, long b) { return mix(mix(seed + 0x9E3779B97F4A7C15L * (a + 1)) ^ (b * 0xD6E8FEB86659FD93L + 0x2545F491L)); }

    public static long hash(long seed, long a, long b, long c) { return hash(hash(seed, a, b), c, 0x51EDL); }

    /** 0 to 1, from a hash. */
    public static double unit(long h) { return (h >>> 11) * 0x1.0p-53; }

    public static double unit(long seed, int x, int z) { return unit(hash(seed, x, z)); }

    public static double unit(long seed, int x, int y, int z) { return unit(hash(seed, x, y, z)); }

    public long next() {
        s += 0x9E3779B97F4A7C15L;
        return mix(s);
    }

    /** A stream of its own for one part of a thing, so that a change in one part leaves the others as they were. */
    public Rand fork(long salt) { return new Rand(hash(s, salt, 0x6A09E667L)); }

    public double unit() { return unit(next()); }

    public int below(int n) { return (int) ((next() >>> 33) % n); }

    /** From a to b, both counted. */
    public int between(int a, int b) { return b <= a ? a : a + below(b - a + 1); }

    public double range(double a, double b) { return a + (b - a) * unit(); }

    public boolean chance(double p) { return unit() < p; }

    /** One of these, by weight. */
    public int pick(double... w) {
        double t = 0;
        for (double v : w) t += v;
        double r = unit() * t;
        for (int i = 0; i < w.length; i++) if ((r -= w[i]) < 0) return i;
        return w.length - 1;
    }

    /** An odd number from a to b. */
    public int odd(int a, int b) {
        int v = between(a, b);
        return (v & 1) == 1 ? v : v < b ? v + 1 : v - 1;
    }
}
