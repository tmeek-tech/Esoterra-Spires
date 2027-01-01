package com.esoterra.spires.city;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import static com.esoterra.spires.city.Lot.Kind.*;

/**
 * One city, planned whole from its seed and the land it lies on, the same every time. It is planned the way it grew: a great building on a hill, gates
 * in a wall round it, ways trodden between them, halls and towers along those, lanes to wherever nobody could get yet, and houses in all that was
 * left, wall to wall and at last over the lanes. Nothing here knows the game.
 */
public final class City {
    /** What a column of the city's ground is used for. */
    public static final byte WILD = 0, AVENUE = 1, STREET = 2, LANE = 3, SQUARE = 4, YARD = 5, FLOOR = 6, TERRACE = 7, STAIR = 8, POOL = 9, GAP = 10;

    /** A place where the city's people planted a tree. The woods that came after them are the land's ({@link #roots}). */
    public record Tree(int x, int z, int y, int size) {}

    record Rect(int x0, int z0, int x1, int z1) {
        int w() { return x1 - x0 + 1; }

        int d() { return z1 - z0 + 1; }

        double cx() { return (x0 + x1 + 1) / 2.0; }

        double cz() { return (z0 + z1 + 1) / 2.0; }

        Rect in(int by) { return new Rect(x0 + by, z0 + by, x1 - by, z1 - by); }
    }

    private static final int DIRS = 180;

    public final long seed;
    /** The middle of the city, where its greatest building stands. */
    public final int cx, cz;
    /** The farthest any of it reaches from there. */
    public final int radius;
    /** How damp the land is on the whole, 0 to 1: what sort of city was built there. For how damp a part of it is see {@link #cover}. */
    public final double lush;
    /** What lies over most of it, and what it was built for: thick walls and flat roofs in the desert, steep ones where it snows. */
    public final Veil veil;
    final Survey survey;
    /** The land under each part of it. */
    final Cover cover;
    /** How far the limits lie from the middle in each direction, and how far along the wall each direction is. */
    private final double[] edge = new double[DIRS], along = new double[DIRS + 1];
    /** The way the great avenue runs out from the middle. */
    final int axis;
    public final List<Lot> lots = new ArrayList<>();
    public final List<Tree> trees = new ArrayList<>();
    private final Rand r;
    final Noise harm, worn, drift;
    final Mantle mantle;

    // the ground, column by column: x first
    private final int gx, gz, gn;
    private final byte[] use;
    private final float[] level;
    /** How far a street's column lies from the middle of the street, as a share of half its breadth. */
    private final float[] aside;
    /** What each column belongs to while the city is laid out ({@link Plots}). */
    private short[] own;
    private int terrace;
    private Rect citadel;
    /** Where the ways out meet the wall, and on which side each lies. */
    final List<int[]> gates = new ArrayList<>();
    private Ways ways;
    /** What lies outside the walls, on the land as that is. */
    private Outskirts outskirts;

    /** Plans a city round a place; null where the land has no room for one. */
    public static City plan(long seed, int cx, int cz, int size, double lush, Veil veil, Land land) {
        Survey s = new Survey(land, cx, cz, size + 110);
        City c = new City(seed, cx, cz, size, lush, veil, s, land);
        return c.radius < 90 ? null : c;
    }

    private City(long seed, int cx, int cz, int size, double lush, Veil veil, Survey survey, Land land) {
        this.seed = seed;
        this.cx = cx;
        this.cz = cz;
        this.lush = lush;
        this.veil = veil;
        this.survey = survey;
        this.r = new Rand(seed);
        this.harm = new Noise(r.next());
        this.worn = new Noise(r.next());
        this.drift = new Noise(r.next());
        limits(size, land);
        double far = 0, sum = 0, least = 1e9;
        for (double e : edge) {
            far = Math.max(far, e);
            least = Math.min(least, e);
            sum += e;
        }
        boolean fits = sum / DIRS >= 112 && least >= 84;
        this.radius = fits ? (int) Math.ceil(far) + 14 : 0;
        this.gn = fits ? 2 * (radius + 34) + 1 : 1;
        this.gx = cx - gn / 2;
        this.gz = cz - gn / 2;
        this.use = new byte[gn * gn];
        this.level = new float[gn * gn];
        this.aside = new float[gn * gn];
        this.own = new short[gn * gn];
        this.cover = fits ? new Cover(land, cx, cz, radius + 34, lush, veil) : null;
        this.mantle = new Mantle(this, r.next(), land.wind());
        // the great avenue runs where the city reaches farthest, if it can
        int best = 0;
        for (int q = 1; q < 4; q++) if (edge(q * Math.PI / 2) + r.unit() * 30 > edge(best * Math.PI / 2) + 15) best = q;
        this.axis = best;
        if (fits) lay();
        this.own = null;
        // last of all, and with nothing of it asked for by what was laid before
        if (fits) this.outskirts = new Outskirts(this, land);
    }

    // ================================================================================================ the limits

    /** How far the city reaches in a direction (radians, 0 east, a quarter south). */
    public double edge(double a) {
        double u = a / (2 * Math.PI) * DIRS;
        int i = (int) Math.floor(u);
        double f = u - i;
        f = f * f * (3 - 2 * f);
        return edge[Math.floorMod(i, DIRS)] * (1 - f) + edge[Math.floorMod(i + 1, DIRS)] * f;
    }

    /** How far a place lies outside the limits (less than nothing inside). */
    public double outside(double x, double z) {
        double dx = x - cx, dz = z - cz;
        return Math.hypot(dx, dz) - edge(Math.atan2(dz, dx));
    }

    /** 0 in the middle, 1 at the limits. */
    double share(double x, double z) {
        double dx = x - cx, dz = z - cz;
        return Math.hypot(dx, dz) / Math.max(1, edge(Math.atan2(dz, dx)));
    }

    /** How wide a strip of another kind of land may be for a city to run on across it. */
    private static final double STRIP = 40;

    /** Runs out from the middle in every direction until water, a cliff, another kind of land or the city's size stops it, then evens the line out. */
    private void limits(int size, Land land) {
        Noise q = new Noise(r.next());
        int kind = land.kind(cx, cz);
        for (int i = 0; i < DIRS; i++) {
            double a = i * 2 * Math.PI / DIRS, c = Math.cos(a), s = Math.sin(a), want = size * (0.9 + 0.16 * q.rough(c * 1.4 + 3, s * 1.4 - 7)), to = want;
            int bad = 0;
            // where the other land begins, if it is in one
            double other = -1;
            for (double d = 24; d < want + STRIP; d += 4) {
                double x = cx + c * d, z = cz + s * d;
                if (Site.like(land.kind((int) Math.floor(x), (int) Math.floor(z)), kind)) other = -1;
                else if (other < 0) other = d;
                else if (d - other >= STRIP) {
                    to = Math.min(to, other - 6);
                    break;
                }
                if (d >= want) {
                    if (other < 0) break;
                    continue;
                }
                boolean wet = survey.raw(x, z) < survey.sea + 0.5, steep = Math.abs(survey.ground(x, z) - survey.raw(x, z)) > 11;
                bad = wet || steep ? bad + 1 : 0;
                if (bad >= 4) {
                    to = d - 18;
                    break;
                }
            }
            edge[i] = Math.max(20, to);
        }
        // no sliver of city runs out alone between two bays: each direction reaches little farther than its neighbours
        for (int pass = 0; pass < 3; pass++)
            for (int i = 0; i < 2 * DIRS; i++) {
                int k = i % DIRS;
                edge[k] = Math.min(edge[k], Math.min(edge[(k + 1) % DIRS], edge[(k + DIRS - 1) % DIRS]) + 7);
                int b = DIRS - 1 - k;
                edge[b] = Math.min(edge[b], Math.min(edge[(b + 1) % DIRS], edge[(b + DIRS - 1) % DIRS]) + 7);
            }
        for (int pass = 0; pass < 6; pass++) {
            double[] e = edge.clone();
            for (int i = 0; i < DIRS; i++) edge[i] = (e[(i + DIRS - 1) % DIRS] + 2 * e[i] + e[(i + 1) % DIRS]) / 4;
        }
        for (int i = 0; i < DIRS; i++) {
            double a = i * 2 * Math.PI / DIRS, b = (i + 1) * 2 * Math.PI / DIRS, e = edge[i], f = edge[(i + 1) % DIRS];
            along[i + 1] = along[i] + Math.hypot(Math.cos(a) * e - Math.cos(b) * f, Math.sin(a) * e - Math.sin(b) * f);
        }
    }

    // ================================================================================================ the ground

    int g(int x, int z) { return (x - gx) * gn + (z - gz); }

    boolean on(int x, int z) { return x >= gx && z >= gz && x < gx + gn && z < gz + gn; }

    int size() { return gn; }

    int x0() { return gx; }

    int z0() { return gz; }

    byte useAt(int s) { return use[s]; }

    /** Leaves a column between two walls to whatever falls into it. */
    void gap(int s) { use[s] = GAP; }

    /** Whether people walked there. */
    static boolean trodden(byte u) { return u >= AVENUE && u <= SQUARE; }

    /** What a column is used for. */
    public byte use(int x, int z) { return on(x, z) ? use[g(x, z)] : WILD; }

    /** The top of the city's ground at a column, as the block it lies in (5.5: a half block over block 5). */
    public double level(int x, int z) { return on(x, z) ? level[g(x, z)] : survey.ground(x + 0.5, z + 0.5); }

    /** How far a street's column lies from its middle, 0 there and 1 at the houses. */
    double aside(int x, int z) { return on(x, z) ? aside[g(x, z)] : 1; }

    /**
     * How firmly the city's ground takes the place of the land's: 1 within the limits, less and less over some thirty blocks outside them, where
     * the land runs on as it was.
     */
    public double hold(int x, int z) {
        double o = outside(x + 0.5, z + 0.5);
        if (o >= 32) return 0;
        double t = Math.max(0, Math.min(1, 1 - (o - 2) / 30));
        // the sea and its bed stay as they are
        double deep = survey.sea - survey.raw(x + 0.5, z + 0.5);
        if (deep > 0) t *= Math.max(0, 1 - deep / 5);
        return t * t * (3 - 2 * t);
    }

    /** The ground the land is drawn toward there. */
    public double drawn(int x, int z) { return survey.ground(x + 0.5, z + 0.5); }

    /** Where the ground lies once the city has had its way with the land, outside what it built. */
    public double land(int x, int z) {
        double raw = survey.raw(x + 0.5, z + 0.5);
        return raw + (drawn(x, z) - raw) * hold(x, z);
    }

    /** How hard time was on a place, 0 to 1. Dry air is kinder to walls than rain and roots. */
    double harm(double x, double z) { return Math.max(0.04, Math.min(0.94, (0.2 + 0.4 * share(x, z) + 0.34 * harm.rough(x / 70, z / 70)) * (veil.buries() ? 0.8 : 1))); }

    /** How much grows on a place's walls, 0 to 1. Under {@link Age#DRY} there is no moss, for in a dry land there is none. */
    double green(double x, double z) {
        double g = 0.66 * cover.lush(x, z) + 0.25 * drift.rough(x / 60, z / 60);
        return dry(x, z) ? Math.max(0, Math.min(Age.DRY - 0.01, 0.1 + g)) : Math.max(Age.DRY, Math.min(1, 0.34 + g));
    }

    /** Whether sand will lie at a column, half a block deep or more. */
    public boolean sandy(int x, int z) { return mantle.sand(x + 0.5, z + 0.5) >= 0.5; }

    /** Whether next to nothing grows on stone there. */
    boolean dry(double x, double z) { return cover.lush(x, z) < 0.2; }

    /** Whether moss lies there, in patches: all over in lands that have beds of it themselves, less in a damp wood, none in the open. There it is no more than a green film on the stones ({@link #damp}). */
    boolean mossy(double x, double z) {
        double m = 2 * cover.moss(x, z) - 1;
        return m > 0.02 && 0.5 + 0.85 * drift.rough(x / 9 + 31, z / 9 - 57) < m;
    }

    /** Whether stones wear moss there. More of them do than the ground has moss, but none in a land without any. */
    boolean damp(double x, double y, double z) {
        double m = cover.moss(x, z);
        return m > 0.02 && 0.5 + 0.85 * worn.rough(x / 8 - 13, y / 8, z / 8 + 71) < 0.35 + 0.65 * m;
    }

    // ================================================================================================ laying it out

    private void lay() {
        // the greatest building, and the terrace it stands on
        Lot.Kind hero = new Lot.Kind[]{RINGS, DOME, MOUNT}[r.pick(6, 4, lush > 0.75 || lush < 0.2 ? 5 : 2)];
        double room = radius / 215.0;
        int a = hero == RINGS ? (int) Math.round(r.between(92, 104) * Math.min(1, 0.55 + 0.45 * room)) : hero == DOME ? (int) Math.round(18 + 4 * Math.min(1, room)) : (room > 0.8 ? 61 : 53);
        int b = hero == MOUNT ? (a >= 61 ? 5 : 4) : 0;
        int[] hs = size(hero, a, b, 0);
        swell();
        int side = Math.max(hs[0], hs[1]) / 2 + 8, fore = 28;
        int[] out = {side, side, side, side};
        out[axis] += fore;
        citadel = new Rect(cx - out[2], cz - out[3], cx + out[0], cz + out[1]);
        double mid = 0;
        int m = 0;
        for (int x = citadel.x0; x <= citadel.x1; x += 6) for (int z = citadel.z0; z <= citadel.z1; z += 6) {
            mid += survey.ground(x, z);
            m++;
        }
        double base = mid / m + 1.5;
        survey.level(citadel.cx(), citadel.cz(), citadel.w() / 2.0 + 6, citadel.d() / 2.0 + 6, base, 40);
        terrace = (int) Math.round(base) + 5;
        for (int x = 0; x < gn; x++) for (int z = 0; z < gn; z++) {
            int k = x * gn + z;
            level[k] = (float) survey.ground(gx + x + 0.5, gz + z + 0.5);
            double o = outside(gx + x + 0.5, gz + z + 0.5);
            if (o < -3) use[k] = YARD;
            if (o > -4.5) own[k] = Plots.SHUT;
        }
        citadel(hero, a, b, hs);
        gates();
        watch();
        ways = new Ways(this, r.fork(11));
        survey();
        aqueduct();
        roads();
        halls();
        towers();
        lanes();
        corners();
        for (int k = 0; k < use.length; k++) if (use[k] != YARD) own[k] = own[k] > 0 ? own[k] : Plots.SHUT;
        Plots plots = new Plots(this, r.fork(12), own);
        plots.grand((int) Math.round(radius / 12.0));
        plots.fill();
        plots.rest();
        houses(plots);
        avenue();
        lights();
        settle();
        relics();
        plant();
    }

    static Rect rect(int xa, int za, int xb, int zb) { return new Rect(Math.min(xa, xb), Math.min(za, zb), Math.max(xa, xb), Math.max(za, zb)); }

    /** A city stands on its own rubble: the longer people built on the same spot, the higher that spot lay. Least where it was a hill to begin with. */
    private void swell() {
        double rim = 0;
        for (int q = 0; q < 24; q++) {
            double a = q * Math.PI / 12, e = edge(a) * 0.94;
            rim += survey.ground(cx + Math.cos(a) * e, cz + Math.sin(a) * e) / 24;
        }
        double by = Math.max(5, Math.min(15, 15 - 0.6 * (survey.ground(cx, cz) - rim)));
        survey.raise((x, z) -> {
            double t = Math.max(0, 1 - share(x, z) / 0.96);
            return by * t * t * (3 - 2 * t);
        });
    }

    /** Whether nothing stands or runs at a column yet. */
    private boolean bare(int x, int z) { return on(x, z) && use[g(x, z)] == YARD && own[g(x, z)] == Plots.FREE; }

    private boolean bare(Rect q) {
        // its corners first: most places fall out there
        if (!bare(q.x0, q.z0) || !bare(q.x1, q.z1) || !bare(q.x0, q.z1) || !bare(q.x1, q.z0)) return false;
        for (int x = q.x0; x <= q.x1; x++) for (int z = q.z0; z <= q.z1; z++) if (!bare(x, z)) return false;
        return true;
    }

    /** Keeps everybody else off the ground a building stands on: its drawing's, less {@code in} blocks all round it, or the oval in that. */
    private void shut(Lot l, int in, boolean oval) {
        for (int x = l.x0 + in; x < l.x0 + l.w - in; x++)
            for (int z = l.z0 + in; z < l.z0 + l.d - in; z++) {
                if (!on(x, z)) continue;
                if (oval && Solid.sq((x + 0.5 - l.x0 - l.w / 2.0) / (l.w / 2.0 - in)) + Solid.sq((z + 0.5 - l.z0 - l.d / 2.0) / (l.d / 2.0 - in)) > 1) continue;
                own[g(x, z)] = Plots.SHUT;
            }
    }

    /** Lays open ground at one height, wherever nothing is yet. */
    private void open(Rect q, float y) {
        for (int x = Math.max(gx, q.x0); x <= Math.min(gx + gn - 1, q.x1); x++)
            for (int z = Math.max(gz, q.z0); z <= Math.min(gz + gn - 1, q.z1); z++) {
                if (!bare(x, z)) continue;
                int k = g(x, z);
                use[k] = SQUARE;
                level[k] = y;
                aside[k] = 0.5f;
            }
    }

    private void survey() {
        ways.survey(k -> {
            int x = ways.x(k), z = ways.z(k);
            if (outside(x + 0.5, z + 0.5) > -7) return true;
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) if (own[g(x + i, z + j)] == Plots.SHUT || use[g(x + i, z + j)] >= TERRACE) return true;
            return false;
        });
    }

    /** Takes a street into the ground: every column of it at the height of the middle beside it. */
    void tread(Ways.Way w) {
        int lo = (w.wide() - 1) / 2, hi = w.wide() / 2;
        float half = Math.max(1, w.wide() / 2f);
        for (int k = 0; k < w.length(); k++)
            for (int i = -lo; i <= hi; i++) for (int j = -lo; j <= hi; j++) {
                // broad ones are rounded off, so that their bends are no staircase
                if (w.wide() > 4 && Math.abs(i) + Math.abs(j) > lo + hi - 1) continue;
                int x = w.x()[k] + i, z = w.z()[k] + j;
                if (!on(x, z)) continue;
                int s = g(x, z);
                byte u = use[s];
                if (u != YARD && !trodden(u) || own[s] == Plots.SHUT && !trodden(u)) continue;
                float off = Math.max(Math.abs(i), Math.abs(j)) / half;
                if (trodden(u) && (u != SQUARE && aside[s] <= off || u == SQUARE)) {
                    if (u != SQUARE && w.use() < u) use[s] = w.use();
                    continue;
                }
                use[s] = w.use();
                level[s] = w.y()[k];
                aside[s] = off;
            }
    }

    // ------------------------------------------------------------------------------------------------ the citadel

    /** How much of the terrace has slipped away at its edge, in blocks. */
    private double bitten(int x, int z) { return Math.max(0, 1.6 + 4.2 * worn.rough(x / 15.0 + 31, z / 15.0 - 8)); }

    private boolean raised(int x, int z) {
        int ex = Math.min(x - citadel.x0, citadel.x1 - x), ez = Math.min(z - citadel.z0, citadel.z1 - z);
        if (ex < 0 || ez < 0) return false;
        // the ways up stand firm
        boolean way = Math.abs(x - cx) <= 11 || Math.abs(z - cz) <= 11;
        return way || Math.min(Math.min(ex, ez), (ex + ez) * 0.7 - 4) >= bitten(x, z);
    }

    private void citadel(Lot.Kind hero, int a, int b, int[] hs) {
        for (int x = citadel.x0; x <= citadel.x1; x++) for (int z = citadel.z0; z <= citadel.z1; z++) {
            if (!raised(x, z)) continue;
            use[g(x, z)] = TERRACE;
            level[g(x, z)] = terrace;
            own[g(x, z)] = Plots.SHUT;
        }
        double g = green(cx, cz);
        Age.Fate f = switch (hero) {
            case RINGS -> new Age.Fate(0.28, 1, 0, 0, 8, g * 0.8);
            case DOME -> new Age.Fate(0.3, 1, 0, 1, 7, g * 0.8, 0.22);
            default -> new Age.Fate(0.35, 1, 0, 0, 10, g, 0.25);
        };
        addAt(hero, cx - hs[0] / 2, cz - hs[1] / 2, hs[0], hs[1], terrace, 0, f, a, b, 0, null);
        // steps up to it on every side
        for (int q = 0; q < 4; q++) {
            int half = q == axis ? 8 : 4;
            for (int k = 1; k <= 40; k++) {
                boolean any = false;
                for (int u = -half; u <= half; u++) {
                    int x = q == 0 ? citadel.x1 + k : q == 2 ? citadel.x0 - k : cx + u, z = q == 1 ? citadel.z1 + k : q == 3 ? citadel.z0 - k : cz + u;
                    if (!on(x, z)) continue;
                    double y = terrace - k * 0.5;
                    if (y <= level[g(x, z)] + 0.25) continue;
                    use[g(x, z)] = STAIR;
                    level[g(x, z)] = (float) y;
                    own[g(x, z)] = Plots.SHUT;
                    any = true;
                }
                if (!any) break;
                foot[q] = k;
            }
        }
        // the forecourt: a long still pool between two rows of trees, figures and lamps at its corners
        int px = Part.DX[axis], pz = Part.DZ[axis], hh = Math.max(hs[0], hs[1]) / 2, near = hh + 6, far = inner(axis) - 5;
        for (int k = near; k <= far; k++)
            for (int u = -4; u <= 4; u++) {
                int x = cx + px * k + pz * u, z = cz + pz * k + px * u;
                boolean rim = k == near || k == far || Math.abs(u) == 4;
                use[g(x, z)] = rim ? TERRACE : POOL;
            }
        for (int k = near + 2; k <= far; k += 8) for (int s = -1; s <= 1; s += 2) trees.add(new Tree(cx + px * k + pz * s * 10, cz + pz * k + px * s * 10, terrace, 1));
        for (int s = -1; s <= 1; s += 2) {
            int x = cx + px * (far - 1) + pz * s * 20, z = cz + pz * (far - 1) + px * s * 20;
            if (raised(x + 4, z + 4) && raised(x - 4, z - 4) && raised(x + 4, z - 4) && raised(x - 4, z + 4)) figure(x, z, axis, r.between(26, 34), g);
            lamp(cx + px * (far + 3) + pz * s * 9, cz + pz * (far + 3) + px * s * 9, true);
            lamp(cx + px * (near - 3) + pz * s * 7, cz + pz * (near - 3) + px * s * 7, true);
        }
    }

    /** How far the steps up to the terrace reach out from it on each side. */
    private final int[] foot = new int[4];

    /** How far the terrace reaches from the middle on a side. */
    private int inner(int q) { return q == 0 ? citadel.x1 - cx : q == 1 ? citadel.z1 - cz : q == 2 ? cx - citadel.x0 : cz - citadel.z0; }

    private void figure(int x, int z, int face, int half, double g) {
        int[] s = size(FIGURE, half, 1, 0);
        shut(add(FIGURE, x - s[0] / 2, z - s[1] / 2, s[0], s[1], face - 1 & 3, new Age.Fate(0.2, r.chance(0.8) ? 1 : 0.8, 0.5, 0, r.chance(0.4) ? 1 : 0, g * 0.8), half, r.chance(0.6) ? 1 : 0, 0, null), 0, false);
    }

    private void lamp(int x, int z, boolean lit) {
        boolean stands = r.chance(0.75);
        String name = lit ? "lamp" : r.chance(0.5) ? "lamp_out" : "lamp_dark";
        Vox v = Pieces.thing(name);
        add(THING, x - 1, z - 1, v.w, v.d, 0, stands ? Age.Fate.worn(0) : new Age.Fate(0.5, r.range(0.3, 0.7), 0, 0, 0, 0), 0, 0, 0, name);
    }

    // ------------------------------------------------------------------------------------------------ gates and the wall

    /** A gate where each of the four ways out meets the wall, looking out over the land. */
    private void gates() {
        int[] gs = size(GATE, 0, 0, 0);
        for (int q = 0; q < 4; q++) {
            int to = (int) edge(q * Math.PI / 2), px = Part.DX[q], pz = Part.DZ[q];
            if (to - inner(q) - foot[q] < 34) continue;
            boolean great = q == axis;
            int t = q - 1 & 3, w = (t & 1) == 0 ? gs[0] : gs[1], d = (t & 1) == 0 ? gs[1] : gs[0], mx = cx + px * to, mz = cz + pz * to;
            double h = harm(mx, mz);
            Lot l = add(GATE, mx - w / 2, mz - d / 2, w, d, t, great ? new Age.Fate(h * 0.6, r.range(0.88, 1), 0.2, 0, 4, green(mx, mz)) : new Age.Fate(h, r.range(0.55, 0.95), r.range(0.1, 0.5), r.below(2), 5, green(mx, mz)), 0, 0, 0, null);
            gates.add(new int[]{mx, mz, q});
            shut(l, 2, false);
            // the way through it, and room before it on the inside
            int half = great ? 4 : 3;
            for (int k = to - 17; k <= to + 8; k++) for (int u = -half; u <= half; u++) {
                int x = mx + px * (k - to) + pz * u, z = mz + pz * (k - to) + px * u;
                if (!on(x, z) || outside(x + 0.5, z + 0.5) > -3) continue;
                int s = g(x, z);
                use[s] = great ? AVENUE : STREET;
                level[s] = (float) survey.ground(mx + px * (k - to) + 0.5, mz + pz * (k - to) + 0.5);
                aside[s] = Math.abs(u) / (float) half;
                own[s] = Plots.FREE;
            }
        }
    }

    /** Towers along the wall; the wall itself is drawn from {@link #wall}. */
    private void watch() {
        double len = along[DIRS], each = 44;
        int n = (int) Math.round(len / each);
        for (int k = 0; k < n; k++) {
            double at = (k + r.range(0.3, 0.7)) * len / n;
            int i = 0;
            while (i < DIRS - 1 && along[i + 1] < at) i++;
            double a = (i + (at - along[i]) / Math.max(0.01, along[i + 1] - along[i])) * 2 * Math.PI / DIRS, e = edge(a);
            int x = (int) Math.floor(cx + Math.cos(a) * e), z = (int) Math.floor(cz + Math.sin(a) * e);
            boolean near = false;
            for (int[] g : gates) near |= Math.max(Math.abs(g[0] - x), Math.abs(g[1] - z)) < 30;
            if (near) continue;
            double h = harm(x, z);
            // its door looks in
            int t = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? (Math.cos(a) > 0 ? 3 : 1) : Math.sin(a) > 0 ? 0 : 2;
            shut(addAt(WATCH, x - 9, z - 9, 19, 19, (int) Math.round(land(x, z)), t, new Age.Fate(h, Math.min(1, r.range(0.25, 1.15)), r.range(0.2, 0.9), r.chance(0.35) ? 1 : 0, 3, green(x, z)), r.chance(0.7) ? 1 : 0, 0, 0, null), 2, true);
        }
    }

    /** How the wall stands at a column: rows over the ground ({@link Double#NaN} where there is none), and how far out from its middle line. */
    public double[] wall(int x, int z) {
        double dx = x + 0.5 - cx, dz = z + 0.5 - cz, q = Math.hypot(dx, dz), a = Math.atan2(dz, dx), e = edge(a);
        if (Math.abs(q - e) > 6) return null;
        double slope = (edge(a + 0.02) - edge(a - 0.02)) / 0.04 / e, off = (q - e) / Math.sqrt(1 + slope * slope);
        if (Math.abs(off) > 3) return null;
        for (int[] g : gates) if (Math.max(Math.abs(g[0] - x), Math.abs(g[1] - z)) < 12) return null;
        if (water != null && x >= water.x0 && x <= water.x1 && z >= water.z0 && z <= water.z1) return null;
        double u = (a < 0 ? a + 2 * Math.PI : a) / (2 * Math.PI) * DIRS;
        int i = Math.min(DIRS - 1, (int) u);
        double s = along[i] + (along[i + 1] - along[i]) * (u - i);
        double left = 0.62 + 0.75 * worn.rough(s / 26, 3.3) - 0.3 * (harm(x, z) - 0.5) + 0.12 * worn.rough(s / 5, 9.1);
        left = Math.max(0, Math.min(1, left * 1.25));
        double top = 11 * left - (left < 0.98 ? Math.abs(off) * 0.5 + 0.8 * worn.rough(x / 3.0, z / 3.0) : 0);
        return new double[]{top, off, s, left};
    }

    // ------------------------------------------------------------------------------------------------ the aqueduct

    Rect water;

    /** A line of tall arches from the hills to the citadel's cistern, over the houses' heads. None where the land gives it no way. */
    private void aqueduct() {
        boolean along = axis % 2 == 1;
        int back = axis + 2 & 3, side = r.chance(0.5) ? 1 : -1, w = 9;
        int at = along ? (side > 0 ? citadel.x1 + 5 : citadel.x0 - 4 - w) : side > 0 ? citadel.z1 + 5 : citadel.z0 - 4 - w;
        double a = Math.atan2(along ? Part.DZ[back] * edge(back * Math.PI / 2) : at + w / 2.0 - cz, along ? at + w / 2.0 - cx : Part.DX[back] * edge(back * Math.PI / 2)), far = edge(a);
        int inner = 0, outer = (int) Math.sqrt(Math.max(0, far * far - Solid.sq((along ? citadel.w() : citadel.d()) / 2.0 + 10))) + 78;
        Rect s = along ? (back == 3 ? new Rect(at, cz - outer, at + w - 1, cz - inner) : new Rect(at, cz + inner, at + w - 1, cz + outer))
                : back == 2 ? new Rect(cx - outer, at, cx - inner, at + w - 1) : new Rect(cx + inner, at, cx + outer, at + w - 1);
        int channel = terrace + 21, n = (along ? s.d() : s.w()) / 11, first = lots.size();
        for (int k = 0; k < n; k++) {
            int off = k * 11;
            int x = along ? s.x0 : back == 2 ? s.x1 - off - 10 : s.x0 + off, z = along ? (back == 3 ? s.z1 - off - 10 : s.z0 + off) : s.z0;
            int bw = along ? 9 : 11, bd = along ? 11 : 9;
            double mx = x + bw / 2.0, mz = z + bd / 2.0, o = outside(mx, mz), lo = 1e9;
            for (int i = 0; i <= 2; i++) lo = Math.min(lo, land((int) (along ? mx : x + i * 5), (int) (along ? z + i * 5 : mz)));
            int y = (int) Math.floor(lo), tall = channel - y;
            if (tall < 18) break;
            if (tall > 60 || survey.wet(mx, mz) && survey.raw(mx, mz) < survey.sea - 9) continue;
            // whole for long stretches near the city, then gaps, then lone piers out in the land
            double h = 0.3 * share(mx, mz) + (o > 0 ? 0.008 * o : 0) + 0.45 * harm.rough(k / 3.1, 40.5), u = r.unit();
            Age.Fate f = h < 0.42 ? new Age.Fate(0.25, 1, 0, 0, u < 0.4 ? 1 : 0, green(mx, mz) * 0.8) : h < 0.72 ? new Age.Fate(0.4, r.range(0.8, 0.97), r.range(0.3, 1.2), 0, 1, green(mx, mz) * 0.8)
                    : new Age.Fate(0.6, r.range(0.25, 0.7), r.range(0.4, 1.2), 0, 1, green(mx, mz) * 0.8);
            addAt(AQUEDUCT, x, z, bw, bd, y, along ? 1 : 0, f, tall, 7, 0, null);
        }
        if (lots.size() == first) return;
        water = s;
        // people walked under it, and nobody built there
        for (int x = Math.max(gx, s.x0); x <= Math.min(gx + gn - 1, s.x1); x++) for (int z = Math.max(gz, s.z0); z <= Math.min(gz + gn - 1, s.z1); z++) if (bare(x, z)) {
            int k = g(x, z);
            use[k] = LANE;
            aside[k] = Math.abs((along ? x - s.x0 : z - s.z0) - 4) / 4f;
        }
    }

    // ------------------------------------------------------------------------------------------------ the ways

    /** Every street, in the order in which they were trodden. */
    List<Ways.Way> streets() { return ways.ways; }

    /** The ways from the gates to the citadel, the great one first, and those from one of them to the next. */
    private void roads() {
        gates.sort(Comparator.comparingInt(g -> g[2] == axis ? 0 : 1));
        Ways.Way[] by = new Ways.Way[4];
        for (int[] g : gates) {
            int q = g[2], px = Part.DX[q], pz = Part.DZ[q], k = inner(q) + foot[q] + 3;
            boolean great = q == axis;
            int from = ways.node(g[0] - px * 15, g[1] - pz * 15), to = ways.node(cx + px * k, cz + pz * k), wide = great ? 9 : r.between(5, 6);
            // round something that stood in its way once and that nobody remembers
            double part = r.range(0.4, 0.62), aside = (r.chance(0.5) ? 1 : -1) * (great ? r.range(9, 17) : r.range(12, 32));
            int mid = ways.node((int) (ways.x(from) + (ways.x(to) - ways.x(from)) * part + pz * aside), (int) (ways.z(from) + (ways.z(to) - ways.z(from)) * part + px * aside));
            double wander = great ? 0.7 : 2.4, stiff = great ? 3 : 1.5;
            int[] w = ways.find(from, s -> s == mid, wide, wander, stiff, 500), v = w == null ? null : ways.find(mid, s -> s == to, wide, wander, stiff, 500);
            if (v == null) {
                w = ways.find(from, s -> s == to, wide, wander, stiff, 1e6);
                if (w == null) continue;
            } else {
                int n = w.length;
                w = Arrays.copyOf(w, n + v.length - 1);
                System.arraycopy(v, 1, w, n, v.length - 1);
            }
            by[q] = ways.tread(w, wide, great ? AVENUE : STREET, CLIMB);
            ways.measure();
        }
        // from quarter to quarter, without going up to the citadel and down again
        for (int q = 0; q < 4; q++) {
            int o = q;
            do o = o + 1 & 3; while (o != q && by[o] == null);
            Ways.Way a = by[q], b = by[o];
            if (a == null || o == q) continue;
            int i = (int) (a.length() * r.range(0.3, 0.68)), k = (int) (b.length() * r.range(0.3, 0.68));
            int from = ways.node(a.x()[i], a.z()[i]), to = ways.node(b.x()[k], b.z()[k]);
            int[] w = ways.find(from, s -> s == to, 5, 2.4, 1.4, 600);
            if (w == null) continue;
            ways.tread(w, r.between(4, 5), STREET, CLIMB);
            ways.measure();
        }
    }

    /** The steepest a street climbs: a half step every other stride. Lanes go up steps. */
    static final float CLIMB = 0.26f, STEPS = 0.5f;

    // ------------------------------------------------------------------------------------------------ the great halls' places

    private record Want(Lot.Kind kind, double near, int fore, int a, int b, int c) {}

    /** Finds places for the halls beside the ways, each with open ground before its door. */
    private void halls() {
        List<Want> want = new ArrayList<>();
        double room = radius / 215.0;
        want.add(new Want(NAVE, 0.55, r.between(9, 14), room > 0.8 ? r.between(6, 7) : 5, 0, 0));
        want.add(new Want(null, 0.5, 0, r.between(38, 46), r.between(28, 34), 0));
        if (room > 0.75) want.add(new Want(THEATRE, 0.74, 5, 34, 28, 0));
        want.add(new Want(BATHS, 0.6, 4, 33, 0, 0));
        if (room > 0.65) want.add(new Want(TEMPLE, 0.58, r.between(7, 11), 7, 5, 10));
        want.add(new Want(ROTUNDA, 0.66, 3, 14, 9, 0));
        want.add(new Want(null, 0.72, 0, r.between(22, 30), r.between(17, 24), 0));
        List<Ways.Way> main = new ArrayList<>(ways.ways);
        if (main.isEmpty()) return;
        for (Want w : want) {
            int[] s = w.kind == null ? new int[]{w.a, w.b} : size(w.kind, w.a, w.b, w.c);
            Rect best = null;
            int look = 0;
            float y = 0;
            double score = 1e9;
            for (int tries = 0; tries < 900; tries++) {
                Ways.Way way = main.get(r.below(main.size()));
                int k = r.below(way.length()), f = r.below(4);
                // its door side is this drawing's west one, whatever the kind
                boolean turned = (f & 1) == 1;
                int deep = s[0], broad = s[1];
                if (w.kind == null && r.chance(0.5)) {
                    deep = s[1];
                    broad = s[0];
                }
                int near = way.wide() / 2 + 1 + w.fore, slip = r.between(-broad / 3, broad / 3);
                int fx = way.x()[k] - Part.DX[f] * near, fz = way.z()[k] - Part.DZ[f] * near;
                Rect q = turned ? rect(fx + slip - broad / 2, fz, fx + slip - broad / 2 + broad - 1, fz - Part.DZ[f] * (deep - 1)) : rect(fx, fz + slip - broad / 2, fx - Part.DX[f] * (deep - 1), fz + slip - broad / 2 + broad - 1);
                double v = Math.abs(share(q.cx(), q.cz()) - w.near) * 3 + r.unit() * 0.6;
                if (v >= score) continue;
                double o = Math.max(Math.max(outside(q.x0, q.z0), outside(q.x1, q.z0)), Math.max(outside(q.x0, q.z1), outside(q.x1, q.z1)));
                if (o > -9 || !bare(w.kind == null ? q : q.in(2))) continue;
                double lo = 1e9, hi = -1e9;
                for (int i = 0; i <= 4; i++) for (int j = 0; j <= 4; j++) {
                    double g = survey.ground(q.x0 + i * (q.w() - 1) / 4.0, q.z0 + j * (q.d() - 1) / 4.0);
                    lo = Math.min(lo, g);
                    hi = Math.max(hi, g);
                }
                v += (hi - lo) * 0.09;
                if (v >= score) continue;
                score = v;
                best = q;
                look = f;
                y = way.y()[k];
            }
            if (best == null) continue;
            if (w.kind == null) square(best, look, y);
            else hall(w, best, look, y);
            survey();
        }
    }

    /** A hall, its door toward the way it was built by, and open ground before it. */
    private void hall(Want w, Rect q, int look, float y) {
        int t = w.kind == NAVE || w.kind == TEMPLE ? look - 2 & 3 : look & 1;
        double h = harm(q.cx(), q.cz()), g = green(q.cx(), q.cz());
        Age.Fate f = switch (w.kind) {
            case NAVE -> new Age.Fate(h * 0.8, 1, 0, h > 0.45 ? 1 : 0, 5 + (int) (h * 6), g, 0.8);
            case THEATRE -> new Age.Fate(h, r.range(0.9, 1), 0.28, r.between(1, 2), 6, g, 0);
            case TEMPLE -> new Age.Fate(h, r.range(0.75, 0.95), r.range(0.2, 0.5), r.below(2), 4, g, 0.4);
            case ROTUNDA -> new Age.Fate(h * 0.7, 1, 0, 0, 2, g, r.range(0.3, 0.75));
            default -> new Age.Fate(h, r.range(0.85, 1), 0.1, 1, 6, g, 0.5);
        };
        shut(addAt(w.kind, q.x0, q.z0, q.w(), q.d(), Math.round(y), t, f, w.a, w.b, w.c, null), w.kind == BATHS ? 3 : 2, w.kind == THEATRE || w.kind == ROTUNDA);
        // the ground between it and the way, a little ragged
        int px = Part.DX[look], pz = Part.DZ[look], broad = px == 0 ? q.w() : q.d();
        for (int k = -1; k <= w.fore + 2; k++) {
            int cut = Math.max(0, (int) (2 + 5 * worn.rough(q.cx() / 9 + k / 5.0, q.cz() / 9)));
            int a = px > 0 ? q.x1 + k : px < 0 ? q.x0 - k : q.x0 + cut, b = pz > 0 ? q.z1 + k : pz < 0 ? q.z0 - k : q.z0 + cut;
            open(px != 0 ? new Rect(a, b, a, b + broad - 1 - 2 * cut) : new Rect(a, b, a + broad - 1 - 2 * cut, b), Math.round(y));
        }
        if (w.kind == NAVE && w.fore >= 11) {
            int mx = (int) (px > 0 ? q.x1 + 6 : px < 0 ? q.x0 - 6 : q.cx()), mz = (int) (pz > 0 ? q.z1 + 6 : pz < 0 ? q.z0 - 6 : q.cz());
            centred(THING, new Rect(mx - 4, mz - 4, mx + 4, mz + 4), 0, Age.Fate.worn(g), 0, 0, 0, "fountain");
        }
    }

    /** An open square: a row of arches down one side, a fountain, a tall column, a figure. Houses have crept out into its corners. */
    private void square(Rect q, int look, float y) {
        double h = harm(q.cx(), q.cz()), g = green(q.cx(), q.cz());
        List<Rect> crept = new ArrayList<>();
        for (int e = 0; e < 4; e++) if (r.chance(0.6)) {
            int w = r.between(6, Math.max(7, q.w() / 3)), d = r.between(6, Math.max(7, q.d() / 3)), x = (e & 1) == 0 ? q.x0 : q.x1 - w + 1, z = (e & 2) == 0 ? q.z0 : q.z1 - d + 1;
            crept.add(new Rect(x, z, x + w - 1, z + d - 1));
        }
        for (int x = q.x0; x <= q.x1; x++) for (int z = q.z0; z <= q.z1; z++) {
            boolean taken = false;
            for (Rect c : crept) taken |= x >= c.x0 && x <= c.x1 && z >= c.z0 && z <= c.z1;
            if (!taken) open(new Rect(x, z, x, z), Math.round(y));
        }
        boolean wide = q.w() >= q.d(), big = q.w() * q.d() > 900;
        centred(THING, new Rect((int) q.cx() - 4, (int) q.cz() - 4, (int) q.cx() + 4, (int) q.cz() + 4), 0, Age.Fate.worn(g), 0, 0, 0, "fountain");
        int o = (wide ? q.w() : q.d()) / 4 + 1;
        int px = (int) q.cx() - (wide ? o : 0), pz = (int) q.cz() - (wide ? 0 : o), qx = (int) q.cx() + (wide ? o : 0), qz = (int) q.cz() + (wide ? 0 : o);
        if (big) centred(PILLAR, new Rect(px - 6, pz - 6, px + 6, pz + 6), 0, r.chance(0.6) ? Age.Fate.worn(g) : new Age.Fate(0.4, r.range(0.4, 0.8), 0.3, 0, 0, g), r.between(20, 27), 0, 0);
        else trees.add(new Tree(px, pz, 0, 2));
        figure(qx, qz, r.below(4), big ? r.between(20, 28) : r.between(16, 20), g);
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) posts.add(new Post((int) q.cx() + sx * 8, (int) q.cz() + sz * 8, 0.6));
        plazas.add(q);
    }

    private final List<Rect> plazas = new ArrayList<>();

    // ------------------------------------------------------------------------------------------------ towers

    /** The tall buildings: many near the middle, few toward the limits, none close to another. The houses come later and crowd round their feet. */
    private void towers() {
        int want = (int) Math.round(radius / 8.6), tries = 1400;
        double[][] at = new double[tries][];
        for (int k = 0; k < tries; k++) {
            double a = r.unit() * 2 * Math.PI, q = Math.sqrt(r.unit()) * 0.9, e = edge(a), x = cx + Math.cos(a) * e * q, z = cz + Math.sin(a) * e * q;
            at[k] = new double[]{x, z, Math.exp(-Solid.sq(q / 0.62)) * r.range(0.45, 1), q};
        }
        Arrays.sort(at, (p, q) -> Double.compare(q[2], p[2]));
        List<double[]> made = new ArrayList<>();
        int next = r.below(6);
        for (int k = 0; k < tries && made.size() < want; k++) {
            boolean apart = true;
            for (double[] o : made) apart &= Math.hypot(o[0] - at[k][0], o[1] - at[k][1]) > (at[k][3] < 0.55 ? 36 : 44);
            if (apart && tower((int) at[k][0], (int) at[k][1], at[k][3], next + made.size() * 3)) made.add(at[k]);
        }
        survey();
    }

    /** Raises a tower round a place if there is room for its foot; no two that follow each other are alike. */
    private boolean tower(int x, int z, double s, int n) {
        double tall = 40 + 58 * Math.exp(-Solid.sq(s / 0.5)) * r.range(0.8, 1.12);
        Lot.Kind k = new Lot.Kind[]{BELFRY, TIERS, TWINS, BELFRY, RAMP, TIERS, TERRACES, BELFRY, TIERS, NEEDLE}[n % 10];
        int a = 0, b = (int) Math.round(tall);
        switch (k) {
            case BELFRY -> {
                a = r.odd(9, 13);
                b = (int) (tall * 0.78);
            }
            case TIERS -> a = r.between(15, 20);
            case RAMP -> {
                a = r.between(16, 19);
                b = (int) (tall * 0.85);
            }
            case TERRACES -> {
                a = r.odd(23, 29);
                b = (int) (tall * 0.8);
            }
            case NEEDLE -> {
                a = 7;
                b = (int) (tall * 0.75);
            }
            default -> {}
        }
        int[] z0 = size(k, a, b, 0);
        // the side its door is in: where a street is nearest
        int face = -1;
        double best = 1e9;
        for (int f = 0; f < 4; f++) {
            int half = ((f & 1) == 1 ? z0[1] : z0[0]) / 2, ox = x + Part.DX[f] * (half + 3), oz = z + Part.DZ[f] * (half + 3);
            if (!bare(ox, oz) || !bare(ox + Part.DX[f] * 3, oz + Part.DZ[f] * 3)) continue;
            double v = ways.off(ways.node(ox, oz)) + r.unit() * 3;
            if (v < best) {
                best = v;
                face = f;
            }
        }
        if (face < 0) return false;
        int t = k == RAMP ? face : k == TIERS || k == NEEDLE ? 0 : face - 1 & 3, w = (t & 1) == 0 ? z0[0] : z0[1], d = (t & 1) == 0 ? z0[1] : z0[0];
        Rect q = new Rect(x - w / 2, z - d / 2, x - w / 2 + w - 1, z - d / 2 + d - 1);
        if (!bare(q.in(2))) return false;
        double h = harm(x, z), g = green(x, z), roll = r.unit();
        Age.Fate f;
        if (roll < 0.52 - 0.35 * h) f = new Age.Fate(h * 0.5, 1, 0, 0, 2 + (int) (h * 4), g);
        else if (roll < 0.82 - 0.3 * h) f = new Age.Fate(h * 0.8, r.range(0.76, 0.93), r.range(0.2, 0.7), 0, 3 + (int) (h * 4), g);
        else f = new Age.Fate(0.3 + h * 0.6, r.range(0.5, 0.76), r.range(0.5, 1.2), 1, 3 + (int) (h * 5), g);
        shut(add(k, q.x0, q.z0, w, d, t, f, a, b, 0, null), 3, k == TIERS || k == RAMP);
        int half = ((face & 1) == 1 ? d : w) / 2;
        doors.add(new int[]{x + Part.DX[face] * (half + 1), z + Part.DZ[face] * (half + 1), 4});
        return true;
    }

    /** Places that somebody has to be able to get to: x, z and how broad the way there is. */
    private final List<int[]> doors = new ArrayList<>();

    // ------------------------------------------------------------------------------------------------ lanes

    /** Lanes to every door that has none yet, then to the middle of whatever ground lies too far from a street, until none does. */
    private void lanes() {
        for (int[] d : doors) {
            int from = ways.node(d[0], d[1]);
            if (ways.net[from]) continue;
            int[] w = ways.find(from, k -> ways.net[k], 3, 1.6, 1.2, 400);
            if (w == null) continue;
            ways.tread(w, d[2], LANE, STEPS);
            ways.measure();
        }
        int n = ways.n;
        for (int guard = 0; guard < 320; guard++) {
            int far = -1;
            double most = 0;
            for (int k = 0; k < n * n; k++) {
                if (ways.room(k) < 2) continue;
                int off = ways.off(k);
                if (off < 4) continue;
                double v = off - 1.2 * share(ways.x(k), ways.z(k));
                if (v > most) {
                    most = v;
                    far = k;
                }
            }
            if (far < 0 || most * Ways.G < 12) break;
            int[] w = ways.find(far, k -> ways.net[k], 3, 2.2, 1.3, 400);
            if (w == null) {
                // shut in on every side: whoever lived there climbed over somebody's roof
                ways.lose(far);
                continue;
            }
            int end = w[w.length - 1], from = far;
            ways.tread(w, r.pick(3, 13, 4) + 2, LANE, STEPS);
            // often it goes on to another street; else it ends in a small yard
            int[] on = r.chance(0.62) ? ways.find(from, k -> ways.net[k] && Math.max(Math.abs(k / n - end / n), Math.abs(k % n - end % n)) > 6 && !in(w, k), 3, 2.2, 1.3, 34) : null;
            if (on != null) ways.tread(on, r.pick(3, 13, 3) + 2, LANE, STEPS);
            else if (r.chance(0.5)) {
                int x = ways.x(from), z = ways.z(from), a = r.between(2, 4), b = r.between(2, 4);
                open(new Rect(x - a, z - b, x + r.between(2, 4), z + r.between(2, 4)), (float) level(x, z));
            }
            ways.measure();
        }
    }

    private static boolean in(int[] w, int k) {
        for (int v : w) if (v == k) return true;
        return false;
    }

    /** Where streets meet, people stood about: here and there a corner is a small square with a well, a tree or a lamp in it. */
    private void corners() {
        List<int[]> had = new ArrayList<>();
        for (Ways.Way w : new ArrayList<>(ways.ways)) {
            if (w.length() < 24) continue;
            for (int k = r.between(10, 40); k < w.length() - 8; k += r.between(30, 70)) {
                int x = w.x()[k], z = w.z()[k];
                boolean near = false;
                for (int[] o : had) near |= Math.hypot(o[0] - x, o[1] - z) < 40;
                for (Rect q : plazas) near |= x > q.x0 - 14 && x < q.x1 + 14 && z > q.z0 - 14 && z < q.z1 + 14;
                if (near || r.chance(0.3)) continue;
                int a = r.between(3, 8), b = r.between(3, 8), c = r.between(3, 8), d = r.between(3, 8);
                open(new Rect(x - a, z - b, x + c, z + d), w.y()[k]);
                had.add(new int[]{x, z});
                int mx = x + (c - a) / 2, mz = z + (d - b) / 2;
                double g = green(mx, mz);
                switch (r.below(5)) {
                    case 0 -> centred(THING, new Rect(mx - 2, mz - 2, mx + 2, mz + 2), 0, Age.Fate.worn(g), 0, 0, 0, "well");
                    case 1, 2 -> trees.add(new Tree(mx, mz, 0, 2));
                    case 3 -> posts.add(new Post(mx, mz, 0.7));
                    default -> figure(mx, mz, r.below(4), r.between(14, 18), g);
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ houses

    /** Builds on every plot: first what each house is, then what it has beside it, for that is where its windows can be. */
    private void houses(Plots plots) {
        List<Plots.Plot> all = plots.plots;
        int n = all.size();
        House[] house = new House[n];
        int[] y = new int[n], top = new int[n], kin = new int[n], storeys = new int[n];
        for (int k = 0; k < n; k++) kin[k] = k;
        // neighbours that were one household
        for (int k = 0; k < n; k++) {
            Plots.Plot p = all.get(k);
            if (p == null || p.grand || !r.chance(0.5)) continue;
            int f = r.below(4), x = f == 0 ? p.x1 + 1 : f == 2 ? p.x0 - 1 : r.between(p.x0 + 1, p.x1 - 1), z = f == 1 ? p.z1 + 1 : f == 3 ? p.z0 - 1 : r.between(p.z0 + 1, p.z1 - 1);
            int o = at(x, z);
            if (o >= 0 && !all.get(o).grand && kin[o] == o && kin[k] == k) kin[Math.max(o, k)] = Math.min(o, k);
        }
        int[] front = new int[n], door = new int[n];
        float[] rich = new float[n];
        for (int k = 0; k < n; k++) {
            Plots.Plot p = all.get(k);
            if (p == null) continue;
            front(p, k, front, door);
            if (p.grand) front[k] = p.face;
            double mx = (p.x0 + p.x1) / 2.0, mz = (p.z0 + p.z1) / 2.0, s = share(mx, mz);
            y[k] = floor(p, front[k], door[k]);
            if (kin[k] != k && Math.abs(y[k] - y[kin[k]]) <= 1) y[k] = y[kin[k]];
            rich[k] = (float) (1 - s + 0.35 * drift.rough(mx / 45 - 20, mz / 45));
        }
        for (int k = 0; k < n; k++) {
            Plots.Plot p = all.get(k);
            if (p == null) continue;
            double mx = (p.x0 + p.x1) / 2.0, mz = (p.z0 + p.z1) / 2.0, s = share(mx, mz);
            if (p.grand) {
                storeys[k] = s < 0.35 ? r.between(3, 5) : s < 0.65 ? r.between(3, 4) : r.between(2, 3);
                top[k] = y[k] + 9 + (storeys[k] - 1) * 7 + 3;
                continue;
            }
            Rand q = new Rand(Rand.hash(seed, kin[k], 0x6B696EL));
            int rise = q.chance(0.55) ? 5 : 6;
            // one more storey where the sand has taken the first
            double want = 1.35 + 2.3 * rich[k] + 0.75 * cover.sand(p.x0, p.z0) + r.range(-1, 1.1) + (p.least() < 6 ? -0.5 : 0);
            int m = Math.max(1, Math.min(6, (int) Math.round(want)));
            // here and there a family that wanted to be seen
            if (p.least() >= 6 && p.least() <= 10 && s < 0.85 && r.chance(0.055)) m = r.between(6, 9);
            storeys[k] = m;
            house[k] = new House(p.w(), p.d(), m, rise, Rand.hash(seed, kin[k], 0x484FL));
            top[k] = y[k] + house[k].tall();
        }
        this.all = all;
        this.house = house;
        this.floorOf = y;
        this.topOf = top;
        // the great houses first, so that the small ones' walls stand against theirs
        for (int k = 0; k < n; k++) {
            Plots.Plot p = all.get(k);
            if (p == null || !p.grand) continue;
            int t = p.face - 1 & 3, w = (t & 1) == 0 ? p.w() : p.d(), d = (t & 1) == 0 ? p.d() : p.w();
            double mx = (p.x0 + p.x1) / 2.0, mz = (p.z0 + p.z1) / 2.0, h = harm(mx, mz);
            Age.Fate f = new Age.Fate(h, Math.max(0.25, Math.min(1, 1.25 - 0.85 * h + 0.3 * (r.unit() - 0.5))), r.range(0.05, 0.45), r.chance(h + 0.1) ? 1 : 0, 2 + (int) (h * 6), green(mx, mz), 0.5);
            Lot l = addAt(PALACE, p.x0 - 3, p.z0 - 3, p.w() + 6, p.d() + 6, y[k], t, f, w, d, storeys[k], null);
            l.tint = tint(kin[k], mx, mz);
        }
        int first = lots.size();
        for (int k = 0; k < n; k++) {
            Plots.Plot p = all.get(k);
            if (p == null || p.grand) continue;
            double mx = (p.x0 + p.x1) / 2.0, mz = (p.z0 + p.z1) / 2.0, h = harm(mx, mz), g = green(mx, mz);
            House o = house[k];
            sides(p, k, o);
            shape(p, o, front[k], door[k], rich[k], h, g);
            boolean tower = o.storeys > 5;
            double keep = tower ? 1.36 - 0.7 * h : 1.4 - 0.98 * h;
            Age.Fate f = new Age.Fate(h, Math.max(0.14, Math.min(1, keep + 0.42 * (r.unit() - 0.5))), r.range(0.05, tower ? 0.9 : 0.5), r.chance(h * 0.8) ? 1 : 0, 1 + (int) (h * 4), g, 0.06 + 0.52 * h + 0.2 * r.unit());
            int pad = o.pad();
            Lot l = new Lot(HOUSE, p.x0 - pad, p.z0 - pad, p.w() + 2 * pad, p.d() + 2 * pad, y[k], 0, Rand.hash(seed, lots.size(), 0x107L), f, 0, 0, 0, null);
            l.house = o;
            l.tint = tint(kin[k], mx, mz);
            lotOf.put(k, lots.size());
            lots.add(l);
        }
        joined(first);
        links();
    }

    // while the houses are built
    private List<Plots.Plot> all;
    private House[] house;
    private int[] floorOf, topOf;
    private final java.util.Map<Integer, Integer> lotOf = new java.util.HashMap<>();

    /** The plot a column belongs to, or -1. */
    private int at(int x, int z) { return on(x, z) ? own[g(x, z)] - 1 : -1; }

    /** Which of the land's stones a house is built of, 1 to 8: mostly its quarter's, sometimes its own. */
    int tint(int kin, double x, double z) {
        double q = 0.5 + 0.5 * drift.at(x / 38 + 70, z / 38 - 20), u = Rand.unit(Rand.hash(seed, kin, 0x74696E74L));
        return 1 + (int) Math.max(0, Math.min(7, 8 * (0.55 * u + 0.45 * Math.max(0, Math.min(1, q)))));
    }

    /** Finds the side of a plot that lies on the best street, and the middle of the longest open stretch of it. */
    private void front(Plots.Plot p, int k, int[] front, int[] door) {
        double best = 0;
        front[k] = door[k] = -1;
        for (int f = 0; f < 4; f++) {
            int len = (f & 1) == 0 ? p.d() : p.w(), run = 0, end = -1, most = 0;
            double v = 0;
            for (int u = 0; u < len; u++) {
                byte s = use(px(p, f, u), pz(p, f, u));
                double w = s == AVENUE ? 4 : s == SQUARE ? 3 : s == STREET ? 2.6 : s == LANE ? 1.6 : s == YARD ? 0.35 : 0;
                v += w;
                run = w > 0 ? run + 1 : 0;
                if (run > most) {
                    most = run;
                    end = u;
                }
            }
            if (most < 3) v *= 0.1;
            if (v > best) {
                best = v;
                front[k] = f;
                int from = Math.max(1, end - most + 1), to = Math.min(len - 2, end);
                door[k] = to - from < 2 ? -1 : to - from < 5 ? (from + to) / 2 : r.between(from + 2, to - 2);
            }
        }
    }

    /** The column just outside a plot's side, {@code u} from its left end as one sees it from there. */
    private static int px(Plots.Plot p, int f, int u) { return f == 0 ? p.x1 + 1 : f == 1 ? p.x0 + u : f == 2 ? p.x0 - 1 : p.x1 - u; }

    private static int pz(Plots.Plot p, int f, int u) { return f == 0 ? p.z1 - u : f == 1 ? p.z1 + 1 : f == 2 ? p.z0 + u : p.z0 - 1; }

    /** The row a house's floor lies in: level with the street before its door, or with the ground it has. */
    private int floor(Plots.Plot p, int front, int door) {
        double m = 0, hi = -1e9;
        int n = 0;
        for (int i = 0; i <= 2; i++) for (int j = 0; j <= 2; j++) {
            double g = survey.ground(p.x0 + (p.w() - 1) * i / 2.0, p.z0 + (p.d() - 1) * j / 2.0);
            m += g;
            hi = Math.max(hi, g);
            n++;
        }
        m /= n;
        if (front < 0 || door < 0) return (int) Math.round(m + (hi - m) * 0.3);
        double at = level(px(p, front, door), pz(p, front, door)) - 0.1;
        return (int) Math.round(Math.max(m - 2, Math.min(m + 3, at)));
    }

    /** What stands against each side of a house. */
    private void sides(Plots.Plot p, int k, House o) {
        int y = floorOf[k];
        for (int f = 0; f < 4; f++)
            for (int u = 0; u < o.cover[f].length; u++) {
                int x = px(p, f, u), z = pz(p, f, u), other = at(x, z);
                double c;
                if (other >= 0) c = topOf[other] - y;
                else if (!on(x, z) || use[g(x, z)] == TERRACE) c = terrace - y;
                else if (own[g(x, z)] == Plots.SHUT && !trodden(use[g(x, z)]) && use[g(x, z)] != STAIR) c = 60;
                else c = Math.ceil(level[g(x, z)] - y) + (use[g(x, z)] == GAP ? 3 : 0);
                o.cover[f][u] = (short) Math.max(-99, Math.min(99, c));
            }
    }

    /** What a house looks like: by its quarter, by what it is worth, and by whom it was built together with. */
    private void shape(Plots.Plot p, House o, int front, int door, double rich, double h, double g) {
        Rand q = new Rand(o.kin);
        o.front = front;
        o.door = door;
        o.rough = q.chance(rich > 0.75 ? 0.15 : 0.45);
        o.floors = q.chance(veil.buries() ? 0.6 : 0.4);
        boolean dry = o.dry = veil.buries();
        double least = o.w < o.d ? o.w : o.d, most = Math.max(o.w, o.d);
        boolean square = most / least < 1.45 && least >= 6;
        o.top = House.Top.values()[dry ? r.pick(1.2, 0, 4, square ? 2.6 : 0, least >= 6 ? 1 : 0, 0) : r.pick(2, 1.8, 2.4, square ? 1.5 : 0, least >= 6 ? 0.9 : 0, least >= 6 ? 1.8 : 0)];
        if (o.storeys > 5) o.top = r.chance(0.5) ? House.Top.FLAT : dry ? House.Top.DOME : House.Top.SLATES;
        if (front >= 0) {
            byte u = use(px(p, front, Math.max(0, door)), pz(p, front, Math.max(0, door)));
            o.shops = u == AVENUE || u == SQUARE || u == STREET && q.chance(0.6);
        }
        for (int f = 0; f < 4; f++) {
            int on = 0;
            for (int u = 0; u < o.cover[f].length; u++) if (trodden(use(px(p, f, u), pz(p, f, u)))) on++;
            if (on * 2 > o.cover[f].length) o.streets |= 1 << f;
        }
        // upper rooms pushed out over the street wherever it is broad enough to bear that
        if (o.storeys >= 2 && q.chance(0.42)) for (int f = 0; f < 4; f++) {
            int len = o.cover[f].length, free = 0;
            for (int u = 0; u < len; u++) {
                int x = px(p, f, u), z = pz(p, f, u);
                if (trodden(use(x, z)) && trodden(use(x + Part.DX[f], z + Part.DZ[f])) && trodden(use(x + 2 * Part.DX[f], z + 2 * Part.DZ[f]))) free++;
            }
            if (free == len) o.jut |= 1 << f;
        }
        // trees: in rooms that lie open, and on the heads of walls
        if (!dry && veil != Veil.SNOW && !dry(p.x0, p.z0) && o.storeys < 5) {
            boolean roofless = o.top == House.Top.BARE || o.top == House.Top.GABLES;
            if (roofless && least >= 6 && r.chance(0.7 * g + 0.3 * h)) o.tree = 1;
            else if (least >= 6 && r.chance(0.3 * g)) o.tree = 2;
        }
    }

    /** Doors through the walls between houses that belong together, and into those no street reaches. */
    private void joined(int first) {
        for (int k = 0; k < all.size(); k++) {
            Plots.Plot p = all.get(k);
            if (p == null || p.grand) continue;
            House o = house[k];
            boolean shut = o.door < 0;
            List<int[]> ways = new ArrayList<>();
            int[] had = new int[4];
            Arrays.fill(had, -1);
            for (int f = 0; f < 4; f++) {
                int len = o.cover[f].length;
                for (int u = 2; u < len - 2; u++) {
                    int x = px(p, f, u), z = pz(p, f, u), b = at(x, z);
                    if (b < 0 || b == had[f] || all.get(b).grand || !shut && (b < k || house[b].kin != o.kin && !r.chance(0.12))) continue;
                    if (at(px(p, f, u - 1), pz(p, f, u - 1)) != b || at(px(p, f, u + 1), pz(p, f, u + 1)) != b) continue;
                    Plots.Plot q = all.get(b);
                    // the same place seen from the other house
                    int v = f == 0 ? z - q.z0 : f == 1 ? q.x1 - x : f == 2 ? q.z1 - z : x - q.x0, len2 = house[b].cover[f + 2 & 3].length;
                    if (v < 2 || v > len2 - 3 || Math.abs(floorOf[b] - floorOf[k]) > 3) continue;
                    int sill = Math.max(floorOf[b], floorOf[k]);
                    ways.add(new int[]{f, u, sill - floorOf[k]});
                    House t = house[b];
                    t.through = Arrays.copyOf(t.through, t.through.length + 1);
                    t.through[t.through.length - 1] = new int[]{f + 2 & 3, v, sill - floorOf[b]};
                    had[f] = b;
                }
            }
            if (ways.isEmpty()) continue;
            int from = o.through.length;
            o.through = Arrays.copyOf(o.through, from + ways.size());
            for (int[] w : ways) o.through[from++] = w;
        }
    }

    /** Rooms built over the lanes from one house to the one across, and arches that keep two leaning walls apart. */
    private void links() {
        List<int[]> had = new ArrayList<>();
        int[] order = new int[all.size()];
        for (int k = 0; k < order.length; k++) order[k] = k;
        for (int k = order.length - 1; k > 0; k--) {
            int o = r.below(k + 1), t = order[k];
            order[k] = order[o];
            order[o] = t;
        }
        int most = (int) (radius / 3.2);
        for (int k : order) {
            Plots.Plot p = all.get(k);
            if (p == null || p.grand || had.size() >= most) continue;
            for (int f = 0; f < 2; f++) {
                int len = (f & 1) == 0 ? p.d() : p.w();
                // the longest stretch that faces one house across a gap of one breadth
                int bestU = -1, bestLen = 0, bestGap = 0, bestTo = -1, from = 0, lastGap = -1, lastTo = -1;
                for (int u = 0; u <= len; u++) {
                    int gap = -1, to = -1;
                    if (u < len) {
                        int x = px(p, f, u), z = pz(p, f, u), g = 0, lane = 0;
                        for (byte s = use(x, z); g < 8 && at(x, z) < 0 && (trodden(s) && s != AVENUE || s == YARD || s == GAP); s = use(x, z)) {
                            if (s <= LANE) lane++;
                            x += Part.DX[f];
                            z += Part.DZ[f];
                            g++;
                        }
                        if (g >= 2 && g <= 7 && lane >= 2 && at(x, z) >= 0 && !all.get(at(x, z)).grand) {
                            gap = g;
                            to = at(x, z);
                        }
                    }
                    if (gap != lastGap || to != lastTo) {
                        if (lastGap > 0 && u - from > bestLen) {
                            bestLen = u - from;
                            bestU = from;
                            bestGap = lastGap;
                            bestTo = lastTo;
                        }
                        from = u;
                        lastGap = gap;
                        lastTo = to;
                    }
                }
                if (bestLen < 3 || bestTo == k) continue;
                boolean room = bestLen >= 4 && r.chance(0.66), made = false;
                for (int tries = 0; tries < 6 && !made; tries++) {
                    if (tries == 4) room = false;
                    int l = room ? r.between(4, Math.min(10, bestLen)) : r.between(1, 2), u0 = bestU + r.below(bestLen - l + 1);
                    made = span(p, k, f, u0, l, bestGap, bestTo, room, had);
                }
                if (made) break;
            }
        }
    }

    private boolean span(Plots.Plot p, int k, int f, int u0, int l, int gap, int to, boolean room, List<int[]> had) {
        // the lane's highest place under it, and the lower of the two houses
        int lane = -999;
        for (int u = u0; u < u0 + l; u++) for (int g = 0; g < gap; g++) lane = Math.max(lane, (int) Math.ceil(level(px(p, f, u) + Part.DX[f] * g, pz(p, f, u) + Part.DZ[f] * g)));
        int low = Math.min(topOf[k], topOf[to]), clear = Works.clear(gap);
        int storeys = room ? Math.min(2, (low - lane - clear) / 5) : 0, high = room ? clear + storeys * 5 : clear + (low - lane > clear + 5 ? r.between(1, 4) : 0);
        if (room && storeys < 1 || lane + high > low) return false;
        House a = house[k], b = house[to];
        if (a.front == f && a.door >= u0 - 2 && a.door <= u0 + l + 1) return false;
        Plots.Plot q = all.get(to);
        int x0 = px(p, f, f == 0 ? u0 + l - 1 : u0), z0 = pz(p, f, f == 0 ? u0 + l - 1 : u0), v0 = f == 0 ? z0 - q.z0 : q.x1 - (x0 + l - 1);
        if (b.front == (f + 2 & 3) && b.door >= v0 - 2 && b.door <= v0 + l + 1) return false;
        double mx = x0 + (f == 0 ? gap : l) / 2.0, mz = z0 + (f == 0 ? l : gap) / 2.0;
        for (int[] o : had) if (Math.hypot(o[0] - mx, o[1] - mz) < 11) return false;
        had.add(new int[]{(int) mx, (int) mz});
        // a block of each house's wall belongs to it, and one more on either side for what stands out
        int w = gap + 2, d = l + 2, x = x0 - 1, z = z0 - 1;
        double h = harm(mx, mz);
        Lot lot = addAt(SPAN, x, z, f == 0 ? w : d, f == 0 ? d : w, lane, f, new Age.Fate(h * 0.6, 1, 0, 0, r.chance(h * 0.6) ? 1 : 0, green(mx, mz), 0.3 + 0.4 * h), gap, l, room ? storeys : -(high - clear), null);
        lot.tint = lots.get(lotOf.get(k)).tint;
        // whoever carries it still stands
        lots.get(lotOf.get(k)).braced(high + lane - floorOf[k]);
        lots.get(lotOf.get(to)).braced(high + lane - floorOf[to]);
        return true;
    }

    // ------------------------------------------------------------------------------------------------ setting things down

    private void centred(Lot.Kind k, Rect q, int t, Age.Fate f, int a, int b, int c) { centred(k, q, t, f, a, b, c, null); }

    private void centred(Lot.Kind k, Rect q, int t, Age.Fate f, int a, int b, int c, String thing) {
        int[] s = k == THING ? new int[]{Pieces.thing(thing).w, Pieces.thing(thing).d} : size(k, a, b, c);
        int w = (t & 1) == 0 ? s[0] : s[1], d = (t & 1) == 0 ? s[1] : s[0];
        add(k, (int) Math.floor(q.cx() - w / 2.0), (int) Math.floor(q.cz() - d / 2.0), w, d, t, f, a, b, c, thing);
    }

    private Lot add(Lot.Kind k, int x, int z, int w, int d, int t, Age.Fate f, int a, int b, int c, String thing) {
        // it stands on the ground at its middle, a little toward its higher side
        double m = 0, hi = -1e9;
        for (int i = 0; i <= 4; i++) for (int j = 0; j <= 4; j++) {
            double y = level(x + (w - 1) * i / 4, z + (d - 1) * j / 4);
            m += y / 25;
            hi = Math.max(hi, y);
        }
        return addAt(k, x, z, w, d, (int) Math.round(m + (hi - m) * 0.25), t, f, a, b, c, thing);
    }

    Lot addAt(Lot.Kind k, int x, int z, int w, int d, int y, int t, Age.Fate f, int a, int b, int c, String thing) {
        Lot l = new Lot(k, x, z, w, d, y, t, Rand.hash(seed, lots.size(), 0x107L), f, a, b, c, thing);
        lots.add(l);
        return l;
    }

    // ------------------------------------------------------------------------------------------------ along the ways

    /** Where the city's lamps stood, and how likely each is to burn yet. */
    private record Post(int x, int z, double lit) {}

    private final List<Post> posts = new ArrayList<>();

    /** Rows of columns wherever the great avenue runs straight for long enough, and an arch over it. */
    private void avenue() {
        for (Ways.Way w : ways.ways) {
            if (w.use() != AVENUE) continue;
            boolean arch = false;
            for (int k = 0; k < w.length(); ) {
                int e = k + 1;
                int sx = e < w.length() ? w.x()[e] - w.x()[k] : 0, sz = e < w.length() ? w.z()[e] - w.z()[k] : 0;
                while (e + 1 < w.length() && w.x()[e + 1] - w.x()[e] == sx && w.z()[e + 1] - w.z()[e] == sz) e++;
                if ((sx == 0) != (sz == 0) && e - k >= 20) {
                    int len = e - k, n = Math.min(7, (len - 5) / 5 + 1), run = (n - 1) * 5 + 3;
                    boolean x = sx != 0;
                    for (int at = k + 3; at + run <= e - 1; at += run + 6) for (int s = -1; s <= 1; s += 2) {
                        int a = at + run / 2, mx = w.x()[a] + (x ? 0 : s * 4), mz = w.z()[a] + (x ? s * 4 : 0);
                        double h = harm(mx, mz);
                        add(COLONNADE, x ? mx - run / 2 : mx - 1, x ? mz - 1 : mz - run / 2, x ? run : 3, x ? 3 : run, x ? 0 : 1,
                                new Age.Fate(h, Math.max(0.35, 1.15 - h * 0.7 + 0.3 * (r.unit() - 0.5)), r.range(0.15, 0.6), 0, 1 + r.below(3), green(mx, mz) * 0.7), n, r.between(7, 9), 0, null);
                        if (!arch) posts.add(new Post(w.x()[at + run] + (x ? 2 : s * 4), w.z()[at + run] + (x ? s * 4 : 2), 0.6));
                    }
                    arch = !arch;
                }
                k = Math.max(e, k + 1);
            }
        }
    }

    /** Lamps along the avenues, round the squares and at the corners of the streets. Some fell, most went out, a few burn to this day. */
    private void lights() {
        Rand l = new Rand(Rand.hash(seed, 0x4C41, 0x4D50));
        for (Ways.Way w : ways.ways) {
            if (w.length() < 20) continue;
            for (int k = l.between(8, 24); k < w.length() - 4; k += w.use() == LANE ? l.between(34, 60) : l.between(20, 34)) {
                int a = Math.min(k + 1, w.length() - 1), dx = w.x()[a] - w.x()[k], dz = w.z()[a] - w.z()[k], s = l.chance(0.5) ? 1 : -1, off = Math.max(1, (w.wide() - 1) / 2);
                if (dx != 0 && dz != 0) continue;
                posts.add(new Post(w.x()[k] + dz * s * off, w.z()[k] + dx * s * off, w.use() == LANE ? 0.35 : 0.45));
            }
        }
        List<int[]> had = new ArrayList<>();
        for (Lot o : lots) if (o.kind == THING && o.thing.startsWith("lamp")) had.add(new int[]{o.x0 + 1, o.z0 + 1});
        for (Post p : posts) {
            double lost = l.unit(), burns = l.unit(), left = l.range(0.3, 0.7);
            boolean room = lost > 0.15 && trodden(use(p.x, p.z));
            for (int[] o : had) room &= Math.max(Math.abs(o[0] - p.x), Math.abs(o[1] - p.z)) > 9;
            for (Lot o : lots) if (room && (o.kind == THING || o.kind == FIGURE || o.kind == PILLAR || o.kind == COLONNADE || o.kind == AQUEDUCT)) room = p.x < o.x0 - 1 || p.x > o.x0 + o.w || p.z < o.z0 - 1 || p.z > o.z0 + o.d;
            if (!room) continue;
            had.add(new int[]{p.x, p.z});
            add(THING, p.x - 1, p.z - 1, 3, 3, 0, lost > 0.33 ? Age.Fate.worn(0) : new Age.Fate(0.5, left, 0, 0, 0, 0), 0, 0, 0,
                    burns < p.lit ? "lamp" : burns < 0.5 + p.lit / 2 ? "lamp_out" : "lamp_dark");
        }
    }

    private static final String[] RELICS = {"basin", "bench", "sundial", "tomb", "stele", "urn", "glyph_stone", "plinth", "urn", "bench", "stele"};

    /** What people set down in their courts and at the edges of their squares, and what nobody ever took away again. */
    private void relics() {
        Rand q = new Rand(Rand.hash(seed, 0x5245, 0x4C49));
        List<int[]> had = new ArrayList<>();
        for (Lot l : lots) if (l.kind == THING || l.kind == FIGURE || l.kind == PILLAR || l.kind == COLONNADE || l.kind == AQUEDUCT) had.add(new int[]{l.x0, l.z0, l.x0 + l.w, l.z0 + l.d});
        for (int tries = 0, made = 0; tries < 5000 && made < radius / 5; tries++) {
            double a = q.unit() * 2 * Math.PI, e = Math.sqrt(q.unit()) * radius;
            String name = RELICS[q.below(RELICS.length)];
            Vox v = Pieces.thing(name);
            int t = q.below(4), w = (t & 1) == 0 ? v.w : v.d, d = (t & 1) == 0 ? v.d : v.w, x = (int) (cx + Math.cos(a) * e) - w / 2, z = (int) (cz + Math.sin(a) * e) - d / 2;
            // room for it and to walk round it, on ground that is all but level
            boolean room = true;
            double lo = 1e9, hi = -1e9;
            for (int i = x - 1; i <= x + w && room; i++) for (int k = z - 1; k <= z + d && room; k++) {
                byte u = use(i, k);
                room = u == YARD || u == SQUARE;
                lo = Math.min(lo, level(i, k));
                hi = Math.max(hi, level(i, k));
            }
            if (!room || hi - lo > (name.equals("basin") ? 0.3 : 1)) continue;
            for (int[] o : had) room &= x > o[2] + 6 || x + w < o[0] - 6 || z > o[3] + 6 || z + d < o[1] - 6;
            if (!room) continue;
            had.add(new int[]{x, z, x + w, z + d});
            double h = harm(x, z);
            addAt(THING, x, z, w, d, Paint.row(hi), t, q.chance(0.35 + 0.5 * h) ? new Age.Fate(h, q.range(0.5, 1), 0.2, 0, 0, green(x, z)) : Age.Fate.worn(green(x, z)), 0, 0, 0, name);
            made++;
        }
    }

    // ================================================================================================ settling the ground

    /** Floors lie level under every building, and the ground beside them slopes to meet them. */
    private void settle() {
        boolean[] fixed = new boolean[use.length];
        for (Lot l : lots) {
            if (l.kind == AQUEDUCT || l.kind == COLONNADE || l.kind == SPAN || l.kind == THING) continue;
            int pad = l.kind == HOUSE ? l.house.pad() : l.kind == PALACE ? 3 : 2;
            boolean round = l.kind == THEATRE || l.kind == WATCH || l.kind == TIERS || l.kind == RAMP || l.kind == ROTUNDA || l.kind == RINGS;
            for (int x = l.x0 + pad; x < l.x0 + l.w - pad; x++)
                for (int z = l.z0 + pad; z < l.z0 + l.d - pad; z++) {
                    if (!on(x, z)) continue;
                    int k = g(x, z);
                    if (use[k] == TERRACE || use[k] == STAIR || use[k] == POOL) continue;
                    // a street that runs close by a tower's foot stays a street
                    if (l.kind != HOUSE && l.kind != PALACE && (use[k] == FLOOR || trodden(use[k]) && l.kind != FIGURE && l.kind != PILLAR && l.kind != GATE)) continue;
                    if (round && Solid.sq((x + 0.5 - l.x0 - l.w / 2.0) / (l.w / 2.0 - 1)) + Solid.sq((z + 0.5 - l.z0 - l.d / 2.0) / (l.d / 2.0 - 1)) > 1) continue;
                    if (l.kind != FIGURE && l.kind != PILLAR && l.kind != WATCH && l.kind != GATE) use[k] = FLOOR;
                    level[k] = l.y;
                    fixed[k] = true;
                }
        }
        // the wall's foot follows the land, and so does all that is wild
        for (int x = 0; x < gn; x++) for (int z = 0; z < gn; z++) if (use[x * gn + z] == WILD) level[x * gn + z] = (float) land(gx + x, gz + z);
        // slopes of a block for a block between a floor and the street, no more
        float[] was = level.clone();
        for (int pass = 0; pass < 2; pass++) {
            for (int x = 1; x < gn; x++) for (int z = 1; z < gn; z++) {
                near(x * gn + z, (x - 1) * gn + z, fixed, was);
                near(x * gn + z, x * gn + z - 1, fixed, was);
            }
            for (int x = gn - 2; x >= 0; x--) for (int z = gn - 2; z >= 0; z--) {
                near(x * gn + z, (x + 1) * gn + z, fixed, was);
                near(x * gn + z, x * gn + z + 1, fixed, was);
            }
        }
    }

    /** How far the ground is heaped up against a floor that lies over it; past that the floor stands on a wall. */
    private static final float HEAPED = 2.5f;

    private void near(int k, int o, boolean[] fixed, float[] was) {
        if (fixed[k] || use[k] >= TERRACE && use[k] != GAP || use[o] >= TERRACE && use[o] != GAP) return;
        // a street gives way to nothing but another street
        boolean s = trodden(use[k]);
        if (s && !trodden(use[o])) return;
        float d = level[k] - level[o], lim = s ? 0.5f : 1f;
        if (d > lim) level[k] = level[o] + lim;
        else if (d < -lim) level[k] = Math.max(level[k], Math.min(level[o] - lim, was[k] + HEAPED));
    }

    /** Which of the trees that were planted still have a place, now that the ground lies. Where sand buries the streets few of them do. */
    private void plant() {
        List<Tree> l = new ArrayList<>();
        for (Tree t : trees) {
            if (!on(t.x, t.z)) continue;
            byte u = use(t.x, t.z);
            if (u == FLOOR || u == STAIR || u == POOL || u == WILD || u == GAP || t.y == 0 && u == TERRACE) continue;
            if (u != TERRACE && !r.chance(1 - 0.65 * Math.min(1, cover.sand(t.x, t.z)))) continue;
            l.add(new Tree(t.x, t.z, Paint.row(level(t.x, t.z)), t.size));
        }
        trees.clear();
        trees.addAll(l);
    }

    /**
     * Whether a tree of the land's own may come up at a column: in the courts, in the squares, in the middle of lesser streets, wherever it has light
     * and in some such places only, and in the open land up to the foot of the wall.
     *
     * @param low for a bush, which needs less room
     */
    public boolean roots(int x, int z, boolean low) {
        byte u = use(x, z);
        if (u == WILD) {
            for (int q = 0; q < 4; q++) if (wall(x + 2 * Part.DX[q], z + 2 * Part.DZ[q]) != null) return false;
            return wall(x, z) == null && clear(x, z) && !road(x, z);
        }
        double p = u == YARD ? 0.7 : u == SQUARE ? 0.18 : u == LANE ? 0.06 : u == STREET ? 0.08 : 0;
        return Rand.unit(seed ^ 0x526F6F74, Math.floorDiv(x, 5), Math.floorDiv(z, 5)) < p && open(x, z, u == YARD || low ? 1 : 2) && clear(x, z);
    }

    /** What lies outside the walls. */
    Outskirts outskirts() { return outskirts; }

    /** Whether anything of what lies outside the walls is in a square of land, be it no more than a path. */
    public boolean beyond(int ax, int az, int bx, int bz) { return outskirts.any(ax, az, bx, bz); }

    /** Whether stones of what lies outside the walls are in a square of land: a ruin, a piece of the outer wall, what came off it. */
    public boolean ruined(int ax, int az, int bx, int bz) { return outskirts.stones(ax, az, bx, bz); }

    /** What lies outside the walls and where, line by line. */
    public String ruins() { return outskirts.list(); }

    /** Whether one of the old roads outside the walls runs over a column. */
    public boolean road(int x, int z) { return (outskirts.at(x, z) & Outskirts.WHAT) == Outskirts.ROAD; }

    /** Whether nothing that people set up out of doors stands at a column: no well, no column, no figure, no arch. */
    private boolean clear(int x, int z) {
        for (Lot b : lots)
            if ((b.kind == THING || b.kind == FIGURE || b.kind == PILLAR || b.kind == COLONNADE || b.kind == AQUEDUCT) && x > b.x0 - 2 && x < b.x0 + b.w + 1 && z > b.z0 - 2 && z < b.z0 + b.d + 1) return false;
        return true;
    }

    private boolean open(int x, int z, int by) {
        for (int k = -by; k <= by; k++) {
            if (shutIn(x + k, z - by) || shutIn(x + k, z + by) || shutIn(x - by, z + k) || shutIn(x + by, z + k)) return false;
        }
        return true;
    }

    private boolean shutIn(int x, int z) {
        byte u = use(x, z);
        return u == FLOOR || u == TERRACE || u == STAIR || u == WILD;
    }

    // ================================================================================================ what lies on the ground

    /**
     * How much is left of the paving at a column, by what it is used for: over 0.12 the stones lie whole, over 0 they lie cracked and mossy,
     * under that the turf has them.
     */
    public double paved(int x, int z) {
        double s = share(x + 0.5, z + 0.5), p = switch (use(x, z)) {
            case AVENUE -> 0.62 - 0.35 * s;
            case STREET -> 0.42 - 0.4 * s;
            case LANE -> 0.3 - 0.35 * s;
            case SQUARE -> 0.48 - 0.35 * s;
            case TERRACE -> 0.48;
            case STAIR -> 0.95;
            default -> 0;
        };
        if (p <= 0) return -1;
        return p - 0.24 * cover.lush(x, z) - 0.5 - 0.62 * worn.rough(x / 9.0, z / 9.0) - 0.16 * (aside(x, z) - 0.5) + 0.42;
    }

    /** The size of a kind's drawing before it is turned: along x, along z. Kept beside the drawings by a test. */
    static int[] size(Lot.Kind k, int a, int b, int c) {
        return switch (k) {
            case RINGS -> new int[]{57, 57};
            case DOME -> new int[]{2 * (a + 19) + 1, 2 * (a + 19) + 1};
            case MOUNT -> new int[]{a + 12, a + 12};
            case BELFRY, TERRACES -> new int[]{a + 8, a + 8};
            case TIERS -> new int[]{2 * ((int) Math.ceil(a / 2.0) + 4) + 1, 2 * ((int) Math.ceil(a / 2.0) + 4) + 1};
            case RAMP -> new int[]{2 * ((int) Math.ceil(a / 2.0) + 6) + 1, 2 * ((int) Math.ceil(a / 2.0) + 6) + 1};
            case TWINS -> new int[]{35, 17};
            case NEEDLE -> new int[]{a + 10, a + 10};
            case NAVE -> new int[]{35 + 7 * a, 37};
            case TEMPLE -> new int[]{(a - 1) * 4 + 12, (b - 1) * 4 + 12};
            case ROTUNDA -> new int[]{2 * ((int) (a / 2.0) + 5) + 1, 2 * ((int) (a / 2.0) + 5) + 1};
            case THEATRE -> new int[]{2 * (a + 4) + 1, 2 * (b + 4) + 1};
            case BATHS -> new int[]{a + 8, a + 8};
            case PALACE -> new int[]{a + 6, b + 6};
            case GATE -> new int[]{41, 17};
            case WATCH -> new int[]{19, 19};
            case AQUEDUCT -> new int[]{11, 9};
            case PILLAR -> new int[]{13, 13};
            case FIGURE -> {
                int n = 2 * ((int) Math.ceil(3.2 * (a / 2.0) / 10) + 2) + 1;
                yield new int[]{n, n};
            }
            case COLONNADE -> new int[]{(a - 1) * 5 + 3, 3};
            case SPAN -> new int[]{a + 2, b + 2};
            case REMAIN -> Remains.size(Remains.shape(a), b, c);
            case HOUSE, THING -> new int[]{0, 0};
        };
    }
}
