package com.esoterra.spires.city;

import java.util.ArrayList;
import java.util.List;

import static com.esoterra.spires.city.Part.*;

/**
 * A city under the ground. Unlike those on the land it is one great drawing, worked out whole before any of it is built: what is rock in it and what is
 * open, every street, house and lamp. A place of the drawing with nothing in it is left as the land has it.
 */
public abstract class Deep {
    /** The land round a city below, as far as it can be told before it is made. */
    public interface Hollow {
        /** Whether there is rock at a place in the world. */
        boolean rock(int x, int y, int z);
    }

    /** How far a city reaches, as far as its seed alone says it: known long before the city is planned. */
    public interface Outline {
        /** Whether a place in the world belongs to the city, or lies no farther than some blocks outside it. */
        boolean within(int x, int y, int z, int out);
    }

    /** Makes something of the lowest and the highest place of a box. */
    public interface Box<T> {
        T of(int x0, int y0, int z0, int x1, int y1, int z1);
    }

    /** A chest and the loot table it is filled from. */
    public record Chest(int x, int y, int z, String loot) {}

    /** A live vent somebody's den is built round, and the chimney spider that has made its home in it: colour as {@link Fix}'s neon ones, {@code seat} 1 for one that sits in the mouth. */
    public record Den(double x, double z, int foot, int mouth, double flue, int colour, double dx, double dz) {}

    public final long seed;
    /** The drawing's own size; turned by odd quarter turns its width and depth change places in the world. */
    protected final Vox v;
    /** How it is turned (quarter turns clockwise), and where in the world its corner and its row 0 lie. */
    public final int turn;
    public int x0, y0, z0;
    /** Its size in the world. */
    public final int w, d;
    protected final Rand r;
    protected final List<Chest> chests = new ArrayList<>();
    protected final List<Den> dens = new ArrayList<>();
    protected final Noise rough, wide, patch;

    protected Deep(long seed, int w, int d, int lo, int hi, int turn) {
        this.seed = seed;
        this.r = new Rand(seed);
        this.v = new Vox(w, d, lo, hi);
        this.turn = turn & 3;
        this.w = (turn & 1) == 0 ? w : d;
        this.d = (turn & 1) == 0 ? d : w;
        this.rough = new Noise(r.next());
        this.wide = new Noise(r.next());
        this.patch = new Noise(r.next());
    }

    /** The noise that bends a city's edge ({@link #wide}). */
    static Noise edge(long seed) {
        Rand r = new Rand(seed);
        r.next();
        return new Noise(r.next());
    }

    // ------------------------------------------------------------------------------------------------ from the drawing to the world and back

    /** Where a column of the drawing lies, turned but not yet moved. */
    protected int tx(int x, int z) { return turn == 0 ? x : turn == 1 ? v.d - 1 - z : turn == 2 ? v.w - 1 - x : z; }

    protected int tz(int x, int z) { return turn == 0 ? z : turn == 1 ? x : turn == 2 ? v.d - 1 - z : v.w - 1 - x; }

    public int worldX(int x, int z) { return x0 + tx(x, z); }

    public int worldZ(int x, int z) { return z0 + tz(x, z); }

    /** Lays the drawing in the world so that one of its columns comes to lie at a place. */
    protected void lay(int x, int z, int atX, int atZ) {
        x0 = atX - tx(x, z);
        z0 = atZ - tz(x, z);
    }

    /** The drawing's column at a place in the world. */
    final int bx(int i, int k) { return turn == 0 ? i : turn == 1 ? k : turn == 2 ? v.w - 1 - i : v.w - 1 - k; }

    final int bz(int i, int k) { return turn == 0 ? k : turn == 1 ? v.d - 1 - i : turn == 2 ? v.d - 1 - k : i; }

    public boolean covers(int x, int z) { return x >= x0 && z >= z0 && x < x0 + w && z < z0 + d; }

    public int lo() { return y0 + v.lo; }

    public int hi() { return y0 + v.hi; }

    /** The block at a place in the world ({@link Part}); nothing where the land is left as it is. */
    public int at(int x, int y, int z) {
        int i = x - x0, k = z - z0;
        if (i < 0 || k < 0 || i >= w || k >= d) return 0;
        int c = v.get(bx(i, k), y - y0, bz(i, k));
        for (int t = turn; t > 0 && c != 0; t--) c = Part.turn(c);
        return c;
    }

    /** Whether a place in the world belongs to the city, its streets, its houses, the air over them and its walls, or lies no farther than some blocks outside it. */
    public abstract boolean within(int x, int y, int z, int out);

    public final boolean within(int x, int y, int z) { return within(x, y, z, 0); }

    public List<Chest> chests() { return chests.stream().map(c -> new Chest(worldX(c.x, c.z), y0 + c.y, worldZ(c.x, c.z), c.loot)).toList(); }

    /** The dens of its spiders, in the world. */
    public List<Den> dens() {
        List<Den> l = new ArrayList<>();
        for (Den q : dens) {
            double x = q.x, z = q.z, dx = q.dx, dz = q.dz, W = v.w, D = v.d;
            for (int t = 0; t < turn; t++) {
                double nx = D - z, nz = x, ndx = -dz, ndz = dx, s = W;
                x = nx;
                z = nz;
                dx = ndx;
                dz = ndz;
                W = D;
                D = s;
            }
            l.add(new Den(x0 + x, z0 + z, y0 + q.foot, y0 + q.mouth, q.flue, q.colour, dx, dz));
        }
        return l;
    }

    // ------------------------------------------------------------------------------------------------ drawing

    protected final double unit(int salt, int x, int y, int z) { return Rand.unit(seed ^ salt * 0x9E3779B9L, x, y, z); }

    /** Whether something solid stands at a place of the drawing, or the rock does. */
    protected final boolean solid(int x, int y, int z) {
        int c = v.get(x, y, z), p = part(c);
        return c != 0 && (stone(c) && kind(c) != POST || p == NATIVE || p == MOSS || p == SCULK || p == SOIL || p == GRAVEL || p == EARTH);
    }

    /** Whether something fills its whole place, so that a thin thing can lie on it or hang from it. */
    protected final boolean whole(int x, int y, int z) {
        int c = v.get(x, y, z), p = part(c);
        return p == NATIVE || p == SCULK || stone(c) && kind(c) == OCT && arg(c) == FULL || p == GRAVEL;
    }

    protected final boolean air(int x, int y, int z) { return part(v.get(x, y, z)) == VOID; }

    protected final void clear(int x, int y, int z) { v.put(x, y, z, VOID); }

    /** Empties a box. */
    protected final void hollow(int x0, int y0, int z0, int x1, int y1, int z1) { v.box(x0, y0, z0, x1, y1, z1, VOID); }

    /** Sets a small thing where nothing stands. */
    protected final boolean stand(int x, int y, int z, int code) {
        if (!air(x, y, z)) return false;
        v.set(x, y, z, code);
        return true;
    }

    /** How a worked stone out of the weather wears: cracked in patches. */
    protected final int aged(int code, int x, int y, int z, double much) {
        double n = patch.rough(x / 4.5, y / 4.5, z / 4.5), u = unit(9, x, y, z);
        return n > 0.62 - much && u < 0.85 || u < 0.04 ? worn(code, CRACKED) : code;
    }

    /** Copies a drawing in; whatever it leaves open stays as it is, its {@link Part#VOID}s are emptied. */
    protected final void stamp(Vox o, int x, int y, int z) {
        for (int i = 0; i < o.w; i++) for (int k = 0; k < o.d; k++) for (int j = o.lo; j <= o.hi; j++) {
            int c = o.get(i, j, k);
            if (c != 0) v.set(x + i, y + j, z + k, c);
        }
    }

    /** A chain down from what is over a place, with a lantern at its end. */
    protected final boolean chandelier(int x, int y, int z, int longest) {
        if (!air(x, y, z)) return false;
        int top = y;
        while (top < v.hi && air(x, top, z)) top++;
        if (top - y > longest || !whole(x, top, z)) return false;
        for (int k = y + 1; k < top; k++) v.set(x, k, z, Fix.CHAIN.of());
        v.set(x, y, z, Fix.HUNG.of());
        return true;
    }
}
