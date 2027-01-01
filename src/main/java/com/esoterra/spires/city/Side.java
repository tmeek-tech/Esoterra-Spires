package com.esoterra.spires.city;

/**
 * One side of a building, drawn on as it is seen from outside: {@code u} blocks from its left end, rows up from the ground, and {@code out}
 * blocks out from its face (less than nothing: into the wall).
 */
public final class Side {
    final Vox v;
    /** The way it faces, and where its left end stands. */
    public final int face, x0, z0, len;
    private final int right;

    public Side(Vox v, int face, int x0, int z0, int len) {
        this.v = v;
        this.face = face & 3;
        this.x0 = x0;
        this.z0 = z0;
        this.len = len;
        this.right = face + 3 & 3;
    }

    /** The four sides of a box: east, south, west and north. */
    public static Side[] round(Vox v, int x0, int z0, int x1, int z1) {
        return new Side[]{new Side(v, 0, x1, z1, z1 - z0 + 1), new Side(v, 1, x0, z1, x1 - x0 + 1), new Side(v, 2, x0, z0, z1 - z0 + 1),
                new Side(v, 3, x1, z0, x1 - x0 + 1)};
    }

    public int x(int u, int out) { return x0 + Part.DX[right] * u + Part.DX[face] * out; }

    public int z(int u, int out) { return z0 + Part.DZ[right] * u + Part.DZ[face] * out; }

    /** Turns a block drawn on a wall that faces south the way this side faces. */
    int turned(int code) {
        for (int k = face - 1 & 3; k > 0; k--) code = Part.turn(code);
        return code;
    }

    public void set(int u, int y, int out, int code) {
        if (code == Pieces.KEEP) return;
        v.set(x(u, out), y, z(u, out), code == Pieces.OPEN ? 0 : turned(code));
    }

    public int get(int u, int y, int out) { return v.get(x(u, out), y, z(u, out)); }

    /** Sets one letter ({@link Pieces#letter}). */
    public void set(int u, int y, int out, char c) { set(u, y, out, Pieces.letter(c)); }

    /** A wall's face and what lies behind it: rows y0 to y1, {@code t} thick. */
    public void wall(int u0, int u1, int y0, int y1, int t, int part) {
        for (int u = Math.max(0, u0); u <= Math.min(len - 1, u1); u++) for (int y = y0; y <= y1; y++) for (int k = 0; k < t; k++) v.put(x(u, -k), y, z(u, -k), part);
    }

    /** Draws a hand-drawn piece, its left foot at (u, y). */
    public void piece(Pieces.Face p, int u, int y) {
        for (int l = 0; l < p.layers().length; l++)
            for (int j = 0; j < p.h(); j++) for (int k = 0; k < p.w(); k++) if (u + k >= 0 && u + k < len) set(u + k, y + j, p.layers()[l], p.at()[l][j][k]);
    }

    public void piece(String name, int u, int y) { piece(Pieces.face(name), u, y); }

    /**
     * Repeats a piece along the side, as many as fit between {@code from} and {@code to} with {@code gap} blocks between them, set in the middle.
     *
     * @return the left end of each
     */
    public int[] row(String name, int from, int to, int y, int gap) {
        Pieces.Face p = Pieces.face(name);
        int[] at = spread(from, to, p.w(), gap);
        for (int u : at) piece(p, u, y);
        return at;
    }

    /** Where things {@code w} wide with {@code gap} between them lie from {@code from} to {@code to}, set in the middle. */
    public static int[] spread(int from, int to, int w, int gap) {
        int room = to - from + 1, n = Math.max(0, (room + gap) / (w + gap));
        int used = n * w + (n - 1) * gap, u = from + (room - used) / 2;
        int[] at = new int[n];
        for (int i = 0; i < n; i++) at[i] = u + i * (w + gap);
        return at;
    }

    /**
     * A course of stones along the side: {@code pattern}'s letters over and over, {@code out} blocks out from the face, from {@code over} blocks
     * before its left end to as many past its right (so that courses that stand out meet at the corners).
     */
    public void course(String pattern, int y, int out, int over) {
        int n = pattern.length(), start = (len / 2) % n;
        for (int u = -over; u < len + over; u++) set(u, y, out, Pieces.letter(pattern.charAt(Math.floorMod(u - start, n))));
    }

    /** A flat pier that stands out from the wall, {@code w} wide, from its foot to a cap at {@code y1}. */
    public void pier(int u, int w, int y0, int y1, int part) {
        for (int k = 0; k < w; k++) {
            set(u + k, y0, 1, Part.of(Part.BASE));
            for (int y = y0 + 1; y < y1; y++) set(u + k, y, 1, Part.of(part));
            set(u + k, y1, 1, Part.stair(Part.TRIM, 3));
        }
    }
}
