package com.esoterra.spires.city;

/** A shape in space: how far a point lies from its skin, less than nothing inside. Coordinates in blocks. */
@FunctionalInterface
public interface Solid {
    double at(double x, double y, double z);

    static Solid box(double x0, double y0, double z0, double x1, double y1, double z1) {
        double cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, cz = (z0 + z1) / 2, hx = (x1 - x0) / 2, hy = (y1 - y0) / 2, hz = (z1 - z0) / 2;
        return (x, y, z) -> Math.max(Math.abs(x - cx) - hx, Math.max(Math.abs(y - cy) - hy, Math.abs(z - cz) - hz));
    }

    /** An upright round body from y0 to y1, {@code r0} wide at its foot and {@code r1} at its head. */
    static Solid cone(double cx, double cz, double y0, double y1, double r0, double r1) {
        return (x, y, z) -> {
            double t = Math.max(0, Math.min(1, (y - y0) / (y1 - y0)));
            return Math.max(Math.hypot(x - cx, z - cz) - (r0 + (r1 - r0) * t), Math.max(y0 - y, y - y1));
        };
    }

    static Solid drum(double cx, double cz, double y0, double y1, double r) { return cone(cx, cz, y0, y1, r, r); }

    /** An upright eight-sided body, {@code r} from its middle to its flats. */
    static Solid octagon(double cx, double cz, double y0, double y1, double r0, double r1) {
        return (x, y, z) -> {
            double t = Math.max(0, Math.min(1, (y - y0) / (y1 - y0)));
            return Math.max(oct(x - cx, z - cz) - (r0 + (r1 - r0) * t), Math.max(y0 - y, y - y1));
        };
    }

    /** How far out a point lies as eight-sided bodies measure it. */
    static double oct(double dx, double dz) {
        double ax = Math.abs(dx), az = Math.abs(dz);
        return Math.max(Math.max(ax, az), (ax + az) * 0.70710678);
    }

    static Solid ball(double cx, double cy, double cz, double r) {
        return (x, y, z) -> Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz)) - r;
    }

    /** A ball drawn out or pressed flat. */
    static Solid egg(double cx, double cy, double cz, double rx, double ry, double rz) {
        double m = Math.min(rx, Math.min(ry, rz));
        return (x, y, z) -> (Math.sqrt(sq((x - cx) / rx) + sq((y - cy) / ry) + sq((z - cz) / rz)) - 1) * m;
    }

    static double sq(double v) { return v * v; }

    /** A ring of thickness {@code t} (half), its axis along x (0), y (1) or z (2). */
    static Solid ring(double cx, double cy, double cz, double r, double t, int axis) {
        return (x, y, z) -> {
            double a = x - cx, b = y - cy, c = z - cz;
            double along = axis == 0 ? a : axis == 1 ? b : c, p = axis == 0 ? b : a, q = axis == 2 ? b : c;
            return Math.max(Math.abs(Math.hypot(p, q) - r), Math.abs(along)) - t;
        };
    }

    /**
     * The room under an arch: {@code half} wide to either side of (cx, cz), upright from y0 to the springing at y1 and then curved: pointed
     * by {@code point} (0 round, 1 sharp). It runs {@code deep} to either side along the other axis; {@code alongX}: one walks through it along x.
     */
    static Solid arch(double cx, double cz, double y0, double y1, double half, double point, double deep, boolean alongX) {
        double shift = half * point, r = half + shift;
        return (x, y, z) -> {
            double u = Math.abs(alongX ? z - cz : x - cx), w = Math.abs(alongX ? x - cx : z - cz) - deep;
            double d = y <= y1 ? Math.max(u - half, y0 - y) : Math.hypot(u + shift, y - y1) - r;
            return Math.max(d, w);
        };
    }

    /**
     * An opening through a round or eight-sided wall: looking out from (cx, cz) along {@code turn} (radians, 0 east, a quarter south), {@code half}
     * wide to either side, from {@code from} to {@code to} blocks out, upright from y0 to y1 and arched above.
     */
    static Solid port(double cx, double cz, double turn, double from, double to, double y0, double y1, double half, double point) {
        double c = Math.cos(turn), s = Math.sin(turn), shift = half * point, r = half + shift;
        return (x, y, z) -> {
            double dx = x - cx, dz = z - cz, out = dx * c + dz * s, u = Math.abs(dz * c - dx * s);
            double d = y <= y1 ? Math.max(u - half, y0 - y) : Math.hypot(u + shift, y - y1) - r;
            return Math.max(d, Math.max(from - out, out - to));
        };
    }

    default Solid and(Solid o) { return (x, y, z) -> Math.max(at(x, y, z), o.at(x, y, z)); }

    default Solid or(Solid o) { return (x, y, z) -> Math.min(at(x, y, z), o.at(x, y, z)); }

    default Solid less(Solid o) { return (x, y, z) -> Math.max(at(x, y, z), -o.at(x, y, z)); }

    default Solid grow(double by) { return (x, y, z) -> at(x, y, z) - by; }
}
