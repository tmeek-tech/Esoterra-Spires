package com.esoterra.spires.city;

/** Smooth seeded noise, about -1 to 1: gradients at whole points, blended between. */
public final class Noise {
    private final long seed;

    public Noise(long seed) { this.seed = seed; }

    private static double fade(double t) { return t * t * t * (t * (t * 6 - 15) + 10); }

    private double g2(int x, int z, double dx, double dz) {
        double a = Rand.unit(Rand.hash(seed, x, z)) * 6.283185307179586;
        return Math.cos(a) * dx + Math.sin(a) * dz;
    }

    public double at(double x, double z) {
        int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        double fx = x - x0, fz = z - z0, u = fade(fx), v = fade(fz);
        double a = g2(x0, z0, fx, fz), b = g2(x0 + 1, z0, fx - 1, fz), c = g2(x0, z0 + 1, fx, fz - 1), d = g2(x0 + 1, z0 + 1, fx - 1, fz - 1);
        return 1.5 * ((a + (b - a) * u) * (1 - v) + (c + (d - c) * u) * v);
    }

    private double g3(int x, int y, int z, double dx, double dy, double dz) {
        long h = Rand.hash(seed ^ 0x3D, x, y, z);
        double a = Rand.unit(h) * 6.283185307179586, c = Rand.unit(Rand.mix(h)) * 2 - 1, s = Math.sqrt(1 - c * c);
        return Math.cos(a) * s * dx + c * dy + Math.sin(a) * s * dz;
    }

    public double at(double x, double y, double z) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), z0 = (int) Math.floor(z);
        double fx = x - x0, fy = y - y0, fz = z - z0, u = fade(fx), v = fade(fy), w = fade(fz);
        double r = 0;
        for (int i = 0; i < 8; i++) {
            int a = i & 1, b = i >> 1 & 1, c = i >> 2;
            r += (a == 0 ? 1 - u : u) * (b == 0 ? 1 - v : v) * (c == 0 ? 1 - w : w) * g3(x0 + a, y0 + b, z0 + c, fx - a, fy - b, fz - c);
        }
        return 1.45 * r;
    }

    /** Two octaves, for edges that are neither smooth nor ragged. */
    public double rough(double x, double z) { return (at(x, z) + 0.5 * at(x * 2.13 + 17.3, z * 2.13 - 9.1)) / 1.3; }

    public double rough(double x, double y, double z) { return (at(x, y, z) + 0.5 * at(x * 2.13 + 17.3, y * 2.13 + 5.7, z * 2.13 - 9.1)) / 1.3; }
}
