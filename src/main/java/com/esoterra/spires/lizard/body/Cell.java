package com.esoterra.spires.lizard.body;

/** One cell of a body's world, and the blocks of the larger world that lie in it: whole ones are put together to as few boxes as will do. Plain numbers, for the tests. */
public final class Cell {
    private final double size;
    private int cx, cy, cz;
    /** The blocks that reach into it. */
    public int x0, y0, z0, x1, y1, z1;
    private int nx, ny, nz;
    private long whole;

    /** @param size how many blocks a cell is wide, less than 3 */
    public Cell(double size) { this.size = size; }

    public void start(int cx, int cy, int cz) {
        this.cx = cx;
        this.cy = cy;
        this.cz = cz;
        double e = 1e-9;
        x0 = floor(cx * size + e);
        y0 = floor(cy * size + e);
        z0 = floor(cz * size + e);
        x1 = floor((cx + 1) * size - e);
        y1 = floor((cy + 1) * size - e);
        z1 = floor((cz + 1) * size - e);
        nx = x1 - x0 + 1;
        ny = y1 - y0 + 1;
        nz = z1 - z0 + 1;
        whole = 0;
    }

    private static int bit(int i, int j, int k) { return (i * 4 + j) * 4 + k; }

    /** A whole block. */
    public void whole(int x, int y, int z) { whole |= 1L << bit(x - x0, y - y0, z - z0); }

    private boolean all(int i0, int j0, int k0, int i1, int j1, int k1) {
        for (int i = i0; i <= i1; i++) for (int j = j0; j <= j1; j++) for (int k = k0; k <= k1; k++) if ((whole >> bit(i, j, k) & 1) == 0) return false;
        return true;
    }

    /** Hands over the whole blocks: each box as wide, then as deep, then as tall as it can be. */
    public void end(Terrain.BoxSink sink) {
        if (whole == 0) return;
        for (int j = 0; j < ny; j++) for (int i = 0; i < nx; i++) for (int k = 0; k < nz; k++) {
            if ((whole >> bit(i, j, k) & 1) == 0) continue;
            int a = i, b = j, c = k;
            while (a + 1 < nx && all(a + 1, j, k, a + 1, j, k)) a++;
            while (c + 1 < nz && all(i, j, c + 1, a, j, c + 1)) c++;
            while (b + 1 < ny && all(i, b + 1, k, a, b + 1, c)) b++;
            for (int p = i; p <= a; p++) for (int q = j; q <= b; q++) for (int r = k; r <= c; r++) whole &= ~(1L << bit(p, q, r));
            put(x0 + i, y0 + j, z0 + k, x0 + a + 1, y0 + b + 1, z0 + c + 1, sink);
        }
    }

    /** The piece of a box of the larger world that lies in this cell. */
    public void put(double ax, double ay, double az, double bx, double by, double bz, Terrain.BoxSink sink) {
        double px = Math.max(cx, ax / size), py = Math.max(cy, ay / size), pz = Math.max(cz, az / size);
        double qx = Math.min(cx + 1, bx / size), qy = Math.min(cy + 1, by / size), qz = Math.min(cz + 1, bz / size);
        if (qx - px > 1e-7 && qy - py > 1e-7 && qz - pz > 1e-7) sink.box(px, py, pz, qx, qy, qz);
    }

    private static int floor(double v) { return (int) Math.floor(v); }
}
