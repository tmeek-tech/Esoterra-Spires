package com.esoterra.spires.city;

/**
 * The land a city stands on, looked at every sixteen blocks: how damp it is, how deep the wind heaps its sand, how mossy its stones are and whether
 * snow stays. Between those places it goes over smoothly from one land into the next, so that dunes run out where the desert ends.
 */
final class Cover {
    private static final int STEP = 16;
    private final int x0, z0, n;
    private final float[] lush, sand, moss, snow;

    Cover(Land land, int cx, int cz, int reach, double lush, Veil veil) {
        this.n = 2 * (reach / STEP + 2) + 1;
        this.x0 = cx - n / 2 * STEP;
        this.z0 = cz - n / 2 * STEP;
        this.lush = new float[n * n];
        this.sand = new float[n * n];
        this.moss = new float[n * n];
        this.snow = new float[n * n];
        for (int i = 0; i < n; i++)
            for (int k = 0; k < n; k++) {
                // the corners of the square lie too far off to matter
                boolean far = Math.hypot(i - n / 2, k - n / 2) * STEP > reach + 2 * STEP;
                Land.Cover c = far ? null : land.cover(x0 + i * STEP, z0 + k * STEP);
                if (c == null) c = new Land.Cover(lush, veil.sand, veil.buries() ? 0 : 1, veil == Veil.SNOW);
                int s = i * n + k;
                this.lush[s] = (float) c.lush();
                // a city is buried in one kind of sand or in none
                this.sand[s] = (float) Math.min(c.sand(), veil.sand);
                this.moss[s] = (float) c.moss();
                this.snow[s] = c.snow() ? 1 : 0;
            }
        soften(this.lush);
        soften(this.sand);
        soften(this.moss);
        soften(this.snow);
    }

    private void soften(float[] a) {
        float[] b = a.clone();
        for (int i = 0; i < n; i++)
            for (int k = 0; k < n; k++) {
                float s = 0, w = 0;
                for (int p = -1; p <= 1; p++)
                    for (int q = -1; q <= 1; q++) {
                        int u = i + p, v = k + q;
                        if (u < 0 || v < 0 || u >= n || v >= n) continue;
                        float m = (2 - Math.abs(p)) * (2 - Math.abs(q));
                        s += m * b[u * n + v];
                        w += m;
                    }
                a[i * n + k] = s / w;
            }
    }

    private double at(float[] a, double x, double z) {
        double u = Math.max(0, Math.min(n - 1.001, (x - x0) / STEP)), v = Math.max(0, Math.min(n - 1.001, (z - z0) / STEP));
        int i = (int) u, k = (int) v;
        double fu = u - i, fv = v - k;
        return (a[i * n + k] * (1 - fu) + a[(i + 1) * n + k] * fu) * (1 - fv) + (a[i * n + k + 1] * (1 - fu) + a[(i + 1) * n + k + 1] * fu) * fv;
    }

    double lush(double x, double z) { return at(lush, x, z); }

    /** How deep sand lies there, as a share of the deep desert's. */
    double sand(double x, double z) { return at(sand, x, z); }

    double moss(double x, double z) { return at(moss, x, z); }

    boolean snow(double x, double z) { return at(snow, x, z) > 0.5; }
}
