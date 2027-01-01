package com.esoterra.spires.city;

/**
 * The land round a city's middle, looked at every eight blocks, and the ground the city's builders made of it: the same hills with their
 * roughness taken off, no slope steeper than a street can climb.
 */
final class Survey {
    static final int STEP = 8;
    /** The steepest the city's ground gets, in blocks to a block. */
    private static final double STEEP = 0.24;

    final int x0, z0, n, sea;
    /** The land as it is, and as the city lies on it. */
    private final float[] raw, ground;

    Survey(Land land, int cx, int cz, int reach) {
        this.n = 2 * (reach / STEP + 2) + 1;
        this.x0 = cx - (n / 2) * STEP;
        this.z0 = cz - (n / 2) * STEP;
        this.sea = land.sea();
        this.raw = new float[n * n];
        for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) raw[i * n + k] = land.ground(x0 + i * STEP, z0 + k * STEP);
        float[] g = raw.clone();
        // water's bed counts as its shore, so that the land runs down to it and not under it
        for (int k = 0; k < g.length; k++) g[k] = Math.max(g[k], sea + 1.5f);
        g = blur(blur(g));
        double lim = STEEP * STEP;
        for (int pass = 0; pass < 60; pass++) {
            boolean moved = false;
            for (int i = 0; i < n; i++)
                for (int k = 0; k < n; k++) {
                    if (i + 1 < n) moved |= settle(g, i * n + k, (i + 1) * n + k, lim);
                    if (k + 1 < n) moved |= settle(g, i * n + k, i * n + k + 1, lim);
                }
            if (!moved) break;
        }
        this.ground = blur(g);
    }

    private static boolean settle(float[] g, int a, int b, double lim) {
        double d = g[a] - g[b], over = Math.abs(d) - lim;
        if (over <= 0.05) return false;
        double m = Math.copySign(over * 0.5, d);
        g[a] -= m;
        g[b] += m;
        return true;
    }

    private float[] blur(float[] g) {
        float[] a = new float[g.length], b = new float[g.length];
        for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) a[i * n + k] = (g[Math.max(0, i - 1) * n + k] + 2 * g[i * n + k] + g[Math.min(n - 1, i + 1) * n + k]) / 4;
        for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) b[i * n + k] = (a[i * n + Math.max(0, k - 1)] + 2 * a[i * n + k] + a[i * n + Math.min(n - 1, k + 1)]) / 4;
        return b;
    }

    /** Levels the ground round a place: what lies within {@code r} of it, and less and less as far again. */
    void level(double x, double z, double hx, double hz, double y, double fade) {
        for (int i = 0; i < n; i++)
            for (int k = 0; k < n; k++) {
                double d = Math.max(Math.abs(x0 + i * STEP - x) - hx, Math.abs(z0 + k * STEP - z) - hz), t = Math.max(0, Math.min(1, 1 - d / fade));
                t = t * t * (3 - 2 * t);
                ground[i * n + k] += (float) ((y - ground[i * n + k]) * t);
            }
    }

    /** Heaps the ground up, by as much as {@code by} says for each place. */
    void raise(java.util.function.DoubleBinaryOperator by) {
        for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) ground[i * n + k] += (float) by.applyAsDouble(x0 + i * STEP, z0 + k * STEP);
    }

    /** The city's ground at a column, smoothly between the places looked at. */
    double ground(double x, double z) { return spline(ground, x, z); }

    /** The land's own height, straight between the places looked at. */
    double raw(double x, double z) {
        double u = Math.max(0, Math.min(n - 1.001, (x - x0) / STEP)), v = Math.max(0, Math.min(n - 1.001, (z - z0) / STEP));
        int i = (int) u, k = (int) v;
        double fu = u - i, fv = v - k;
        return (raw[i * n + k] * (1 - fu) + raw[(i + 1) * n + k] * fu) * (1 - fv) + (raw[i * n + k + 1] * (1 - fu) + raw[(i + 1) * n + k + 1] * fu) * fv;
    }

    boolean wet(double x, double z) { return raw(x, z) < sea; }

    private double spline(float[] g, double x, double z) {
        double u = (x - x0) / STEP, v = (z - z0) / STEP;
        int i = (int) Math.floor(u), k = (int) Math.floor(v);
        double fu = u - i, fv = v - k, r = 0;
        double[] a = weights(fu), b = weights(fv);
        for (int p = 0; p < 4; p++) {
            int ii = Math.max(0, Math.min(n - 1, i - 1 + p));
            double s = 0;
            for (int q = 0; q < 4; q++) s += b[q] * g[ii * n + Math.max(0, Math.min(n - 1, k - 1 + q))];
            r += a[p] * s;
        }
        return r;
    }

    private static double[] weights(double t) {
        double t2 = t * t, t3 = t2 * t;
        return new double[]{(1 - 3 * t + 3 * t2 - t3) / 6, (4 - 6 * t2 + 3 * t3) / 6, (1 + 3 * t + 3 * t2 - 3 * t3) / 6, t3 / 6};
    }
}
