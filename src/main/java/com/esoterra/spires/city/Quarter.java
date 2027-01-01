package com.esoterra.spires.city;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.esoterra.spires.city.Part.*;

/**
 * One level of a city below, and the houses that fill what its lanes leave free. As in the cities on the land they began wherever there was room and
 * grew until they met a lane, the rock or a neighbour's wall, so they stand wall to wall, no two alike; and where a lane is narrow, rooms were built over it.
 */
final class Quarter {
    /** What a column is: rock, or somebody else's; ground to build on; a lane, a street, a court or square, a stair; water; built on. From LANE to STAIR one walks. */
    static final byte ROCK = 0, FREE = 1, LANE = 2, STREET = 3, COURT = 4, STAIR = 5, WET = 6, TAKEN = 7;

    /** One house's ground, its walls counted in. */
    static final class Plot {
        int x0, z0, x1, z1;
        final int mostX, mostZ;
        House house;
        int floor, top, kin, tint;
        double harm;

        Plot(int x, int z, int mostX, int mostZ) {
            x0 = x1 = x;
            z0 = z1 = z;
            this.mostX = mostX;
            this.mostZ = mostZ;
        }

        int w() { return x1 - x0 + 1; }

        int d() { return z1 - z0 + 1; }

        int least() { return Math.min(w(), d()); }

        double mx() { return (x0 + x1 + 1) / 2.0; }

        double mz() { return (z0 + z1 + 1) / 2.0; }

        /** The column just outside a side, {@code u} from its left end as one sees it from there. */
        int px(int f, int u) { return f == 0 ? x1 + 1 : f == 1 ? x0 + u : f == 2 ? x0 - 1 : x1 - u; }

        int pz(int f, int u) { return f == 0 ? z1 - u : f == 1 ? z1 + 1 : f == 2 ? z0 + u : z0 - 1; }

        int len(int f) { return (f & 1) == 0 ? d() : w(); }
    }

    /** What the city says of the houses at a place. */
    interface Ways {
        /** How ruined they are, 0 to 1. */
        double harm(double x, double z);

        /** How tall they were built, in storeys. */
        double storeys(double x, double z);

        /** How common rooms over the lanes are, 0 to 1. */
        double rooms();

        /** In how many of the houses there a lamp still burns, 0 to 1. */
        double lit(double x, double z);
    }

    /** Places by a wall on a floor that still holds, with room over them: column, row, the way one looks from the wall. */
    final List<int[]> corners = new ArrayList<>();

    final Vox v;
    final int w, d, look;
    final byte[] use;
    /** The row the ground tops out in, and the highest row that is free under the rock. */
    final short[] y, roof;
    /** The number of the plot a column belongs to and one; nothing for none. */
    final short[] own;
    final List<Plot> plots = new ArrayList<>();
    private final Rand r;
    private final long seed;
    private final Noise quarter;

    Quarter(Vox v, int look, Rand r) {
        this.v = v;
        this.w = v.w;
        this.d = v.d;
        this.look = look;
        this.r = r;
        this.seed = r.next();
        this.quarter = new Noise(r.next());
        use = new byte[w * d];
        y = new short[w * d];
        roof = new short[w * d];
        own = new short[w * d];
    }

    int g(int x, int z) { return x * d + z; }

    boolean on(int x, int z) { return x >= 0 && z >= 0 && x < w && z < d; }

    byte use(int x, int z) { return on(x, z) ? use[g(x, z)] : ROCK; }

    int y(int x, int z) { return on(x, z) ? y[g(x, z)] : 0; }

    static boolean trodden(byte u) { return u >= LANE && u <= STAIR; }

    boolean walked(int x, int z) { return trodden(use(x, z)); }

    /** The plot a column belongs to, or null. */
    Plot at(int x, int z) {
        int o = on(x, z) ? own[g(x, z)] : 0;
        return o > 0 ? plots.get(o - 1) : null;
    }

    // ================================================================================================ plots

    /** Lets houses spring up wherever ground is free and grow until nothing is left between them. */
    void pack(int apart, int most) {
        sow(1, apart, most);
        grow(60, false);
        grow(4, true);
        for (int k = look == 2 ? 3 : 1; k > 0; k--) {
            sow(look == 2 ? 1 : 0.8, 5, 8);
            grow(40, false);
            grow(4, true);
        }
        for (int k = 0; k < plots.size(); k++) {
            Plot p = plots.get(k);
            if (p.least() >= 4 && Math.max(p.w(), p.d()) >= 5) continue;
            for (int x = p.x0; x <= p.x1; x++) for (int z = p.z0; z <= p.z1; z++) own[g(x, z)] = 0;
            plots.set(k, null);
        }
    }

    private void sow(double share, int apart, int most) {
        int total = 0;
        int[] spot = new int[w * d];
        for (int k = 0; k < spot.length; k++) if (use[k] == FREE && own[k] == 0) spot[total++] = k;
        boolean[] near = new boolean[w * d];
        for (int k = total - 1; k >= 0; k--) {
            int o = r.below(k + 1), s = spot[o];
            spot[o] = spot[k];
            if (near[s]) continue;
            int x = s / d, z = s % d, a = apart + r.between(-1, 2);
            for (int i = Math.max(0, x - a); i <= Math.min(w - 1, x + a); i++) for (int j = Math.max(0, z - a); j <= Math.min(d - 1, z + a); j++) near[g(i, j)] = true;
            if (share < 1 && !r.chance(share)) continue;
            plots.add(new Plot(x, z, r.between(apart - 1, most), r.between(apart - 1, most)));
            own[s] = (short) plots.size();
        }
    }

    /** {@code close}: only into gaps too narrow for anything else. */
    private void grow(int rounds, boolean close) {
        int[] order = new int[plots.size()];
        for (int k = 0; k < order.length; k++) order[k] = k;
        for (int round = 0; round < rounds; round++) {
            boolean grew = false;
            shuffle(order);
            for (int id : order) {
                int first = r.below(4);
                for (int q = 0; q < 4; q++) grew |= widen(plots.get(id), (short) (id + 1), first + q & 3, close);
            }
            if (!grew) break;
        }
    }

    private void shuffle(int[] a) {
        for (int k = a.length - 1; k > 0; k--) {
            int o = r.below(k + 1), t = a[k];
            a[k] = a[o];
            a[o] = t;
        }
    }

    private boolean widen(Plot p, short id, int way, boolean close) {
        boolean x = (way & 1) == 0;
        int len = x ? p.w() : p.d(), across = x ? p.d() : p.w(), most = (x ? p.mostX : p.mostZ) + (close ? 3 : 0);
        if (len >= most || !close && len + 1 > 2.1 * across + 3) return false;
        int x0 = way == 0 ? p.x1 + 1 : way == 2 ? p.x0 - 1 : p.x0, x1 = way == 0 ? x0 : way == 2 ? x0 : p.x1;
        int z0 = way == 1 ? p.z1 + 1 : way == 3 ? p.z0 - 1 : p.z0, z1 = way == 1 ? z0 : way == 3 ? z0 : p.z1;
        int level = y(p.x0, p.z0), shut = 0, all = 0;
        for (int a = x0; a <= x1; a++) for (int b = z0; b <= z1; b++) {
            if (use(a, b) != FREE || own[g(a, b)] != 0 || Math.abs(y(a, b) - level) > (look == 2 ? 2 : 1)) return false;
            all++;
            for (int k = 1; k <= 2 && close; k++) if (at(a + DX[way] * k, b + DZ[way] * k) != null || use(a + DX[way] * k, b + DZ[way] * k) == ROCK) {
                shut++;
                break;
            }
        }
        if (close && shut * 3 < all * 2) return false;
        p.x0 = Math.min(p.x0, x0);
        p.x1 = Math.max(p.x1, x1);
        p.z0 = Math.min(p.z0, z0);
        p.z1 = Math.max(p.z1, z1);
        for (int a = x0; a <= x1; a++) for (int b = z0; b <= z1; b++) own[g(a, b)] = id;
        return true;
    }

    // ================================================================================================ houses

    /** Works out what each house is, then what it has beside it, for that is where its windows can be, and sets them all down. */
    void build(Ways ways) {
        int n = plots.size();
        int[] front = new int[n], door = new int[n];
        for (int k = 0; k < n; k++) if (plots.get(k) != null) plots.get(k).kin = k;
        for (int k = 0; k < n; k++) {
            Plot p = plots.get(k);
            if (p == null || !r.chance(0.5)) continue;
            int f = r.below(4), u = r.below(p.len(f)), o = on(p.px(f, u), p.pz(f, u)) ? own[g(p.px(f, u), p.pz(f, u))] - 1 : -1;
            if (o >= 0 && plots.get(o).kin == o && p.kin == k && Math.abs(y(p.x0, p.z0) - y(p.px(f, u), p.pz(f, u))) <= 1) (o > k ? plots.get(o) : p).kin = Math.min(o, k);
        }
        for (int k = 0; k < n; k++) {
            Plot p = plots.get(k);
            if (p == null) continue;
            front(p, k, front, door);
            int high = Integer.MIN_VALUE, rock = Integer.MAX_VALUE;
            for (int x = p.x0; x <= p.x1; x++) for (int z = p.z0; z <= p.z1; z++) {
                high = Math.max(high, y(x, z));
                rock = Math.min(rock, roof[g(x, z)]);
            }
            p.floor = door[k] >= 0 ? Math.max(high - 1, Math.min(high + 1, y(p.px(front[k], door[k]), p.pz(front[k], door[k])))) : high;
            if (p.kin != k && Math.abs(plots.get(p.kin).floor - p.floor) <= 1 && door[k] < 0) p.floor = plots.get(p.kin).floor;
            Rand q = new Rand(Rand.hash(seed, p.kin, 0x6B69));
            int rise = q.chance(0.55) ? 5 : 6, room = rock - p.floor - 2;
            p.harm = Math.max(0, Math.min(1, ways.harm(p.mx(), p.mz()) + 0.16 * (r.unit() - 0.5)));
            double want = ways.storeys(p.mx(), p.mz()) + r.range(-0.8, 1) + (p.least() < 6 ? -0.4 : 0);
            int m = Math.max(1, Math.min((room - 1) / rise, (int) Math.round(want)));
            if (room < rise + 1) {
                rise = Math.max(3, room - 1);
                m = 1;
            }
            p.house = new House(p.w(), p.d(), m, rise, Rand.hash(seed, p.kin, 0x484FL));
            p.house.look = look;
            p.top = p.floor + p.house.tall();
            p.tint = 1 + (int) Math.max(0, Math.min(7, 8 * (0.6 * Rand.unit(Rand.hash(seed, p.kin, 0x7469L)) + 0.4 * (0.5 + 0.5 * quarter.at(p.mx() / 40, p.mz() / 40)))));
        }
        for (int k = 0; k < n; k++) if (plots.get(k) != null) shape(plots.get(k), front[k], door[k]);
        for (int k = 0; k < n; k++) if (plots.get(k) != null) joined(plots.get(k), k);
        List<int[]> spans = links(ways.rooms());
        for (Plot p : plots) if (p != null) lay(p);
        for (int[] s : spans) span(s);
        for (Plot p : plots) if (p != null) furnish(p, ways.lit(p.mx(), p.mz()));
    }

    /** Finds the side of a plot that lies on the best way, and the middle of the longest open stretch of it. */
    private void front(Plot p, int k, int[] front, int[] door) {
        double best = 0;
        front[k] = door[k] = -1;
        int level = y(p.x0, p.z0);
        for (int f = 0; f < 4; f++) {
            int len = p.len(f), run = 0, end = -1, most = 0;
            double value = 0;
            for (int u = 0; u < len; u++) {
                int x = p.px(f, u), z = p.pz(f, u);
                byte s = use(x, z);
                double q = Math.abs(y(x, z) - level) > 1 ? 0 : s == COURT ? 3 : s == STREET ? 2.6 : s == LANE ? 1.6 : 0;
                value += q;
                run = q > 0 ? run + 1 : 0;
                if (run > most) {
                    most = run;
                    end = u;
                }
            }
            if (most < 3) value *= 0.1;
            if (value > best) {
                best = value;
                front[k] = f;
                int from = Math.max(1, end - most + 1), to = Math.min(len - 2, end);
                door[k] = to - from < 2 ? -1 : to - from < 5 ? (from + to) / 2 : r.between(from + 2, to - 2);
            }
        }
    }

    private void shape(Plot p, int front, int door) {
        House o = p.house;
        Rand q = new Rand(o.kin);
        for (int f = 0; f < 4; f++) {
            int on = 0;
            for (int u = 0; u < o.cover[f].length; u++) {
                int x = p.px(f, u), z = p.pz(f, u);
                Plot b = at(x, z);
                byte s = use(x, z);
                int c = b != null ? b.top - p.floor : s == ROCK || s == TAKEN ? 60 : y(x, z) - p.floor;
                o.cover[f][u] = (short) Math.max(-99, Math.min(99, c));
                if (trodden(s)) on++;
            }
            if (on * 2 > o.cover[f].length) o.streets |= 1 << f;
        }
        o.front = front;
        o.door = door;
        o.rough = q.chance(look == 1 ? 0.3 : 0.2);
        o.floors = q.chance(0.72);
        int least = p.least();
        boolean square = Math.max(o.w, o.d) < 1.45 * least && least >= 6, low = roof[g((int) p.mx(), (int) p.mz())] - p.top < least / 2 + 2;
        o.top = low ? House.Top.FLAT : look == 1 ? House.Top.values()[r.pick(0.8, 0, 5, square ? 1 : 0, least >= 6 ? 1.1 : 0, 0)] : House.Top.values()[r.pick(0.6, 0, 3.4, square ? 2.6 : 0, least >= 6 ? 1.2 : 0, 0)];
        if (front >= 0) {
            byte s = use(p.px(front, Math.max(0, door)), p.pz(front, Math.max(0, door)));
            o.shops = s == COURT || s == STREET && q.chance(0.6) || s == LANE && q.chance(0.15);
        }
        // upper rooms pushed out over the lane wherever it is broad enough to bear that
        if (o.storeys >= 2 && q.chance(look == 1 ? 0.25 : 0.5)) for (int f = 0; f < 4; f++) {
            int free = 0;
            for (int u = 0; u < o.cover[f].length; u++) {
                int x = p.px(f, u), z = p.pz(f, u);
                if (walked(x, z) && walked(x + DX[f], z + DZ[f]) && walked(x + 2 * DX[f], z + 2 * DZ[f]) && use(x, z) != STAIR) free++;
            }
            if (free == o.cover[f].length) o.jut |= 1 << f;
        }
    }

    /** Doors through the walls between houses that belong together, and into those no lane reaches. */
    private void joined(Plot p, int k) {
        House o = p.house;
        boolean shut = o.door < 0;
        for (int f = 0; f < 4; f++) {
            Plot had = null;
            for (int u = 2; u < o.cover[f].length - 2; u++) {
                int x = p.px(f, u), z = p.pz(f, u);
                Plot b = at(x, z);
                if (b == null || b == had || !shut && (b.kin != p.kin && !r.chance(0.12) || own[g(x, z)] - 1 < k)) continue;
                if (at(p.px(f, u - 1), p.pz(f, u - 1)) != b || at(p.px(f, u + 1), p.pz(f, u + 1)) != b) continue;
                // the same place seen from the other house
                int s = f == 0 ? z - b.z0 : f == 1 ? b.x1 - x : f == 2 ? b.z1 - z : x - b.x0;
                if (s < 2 || s > b.len(f + 2 & 3) - 3 || Math.abs(b.floor - p.floor) > 3) continue;
                int sill = Math.max(b.floor, p.floor);
                o.through = also(o.through, new int[]{f, u, sill - p.floor});
                b.house.through = also(b.house.through, new int[]{f + 2 & 3, s, sill - b.floor});
                had = b;
            }
        }
    }

    private static int[][] also(int[][] a, int[] b) {
        a = Arrays.copyOf(a, a.length + 1);
        a[a.length - 1] = b;
        return a;
    }

    // ================================================================================================ rooms over the lanes

    /** Where rooms go over a lane from one house to the one across: {plot, side, from, length, gap, plot across, the lane's row, storeys or less than none for an arch}. */
    private List<int[]> links(double share) {
        List<int[]> all = new ArrayList<>(), had = new ArrayList<>();
        int[] order = new int[plots.size()];
        for (int k = 0; k < order.length; k++) order[k] = k;
        shuffle(order);
        for (int k : order) {
            Plot p = plots.get(k);
            if (p == null || !r.chance(share)) continue;
            for (int f = 0; f < 2; f++) {
                int len = p.len(f), bestU = -1, bestLen = 0, bestGap = 0, bestTo = -1, from = 0, lastGap = -1, lastTo = -1;
                for (int u = 0; u <= len; u++) {
                    int gap = -1, to = -1;
                    if (u < len) {
                        int x = p.px(f, u), z = p.pz(f, u), n = 0;
                        while (n < 8 && walked(x, z) && use(x, z) != COURT) {
                            x += DX[f];
                            z += DZ[f];
                            n++;
                        }
                        if (n >= 2 && n <= 7 && at(x, z) != null) {
                            gap = n;
                            to = own[g(x, z)] - 1;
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
                boolean room = bestLen >= 4 && r.chance(0.75), made = false;
                for (int tries = 0; tries < 6 && !made; tries++) {
                    if (tries == 4) room = false;
                    int l = room ? r.between(4, Math.min(9, bestLen)) : r.between(1, 2), u0 = bestU + r.below(bestLen - l + 1);
                    made = spans(p, k, f, u0, l, bestGap, bestTo, room, had, all);
                }
                if (made) break;
            }
        }
        return all;
    }

    private boolean spans(Plot p, int k, int f, int u0, int l, int gap, int to, boolean room, List<int[]> had, List<int[]> all) {
        Plot q = plots.get(to);
        int lane = -999, low = Math.min(p.top, q.top), clear = Works.clear(gap);
        for (int u = u0; u < u0 + l; u++) for (int n = 0; n < gap; n++) lane = Math.max(lane, y(p.px(f, u) + DX[f] * n, p.pz(f, u) + DZ[f] * n));
        int storeys = room ? Math.min(2, (low - lane - clear) / 5) : 0, high = room ? clear + storeys * 5 : clear + (low - lane > clear + 5 ? r.between(1, 4) : 0);
        if (room && storeys < 1 || lane + high > low) return false;
        if (p.house.front == f && p.house.door >= u0 - 2 && p.house.door <= u0 + l + 1) return false;
        int x0 = p.px(f, f == 0 ? u0 + l - 1 : u0), z0 = p.pz(f, f == 0 ? u0 + l - 1 : u0), v0 = f == 0 ? z0 - q.z0 : q.x1 - (x0 + l - 1);
        if (q.house.front == (f + 2 & 3) && q.house.door >= v0 - 2 && q.house.door <= v0 + l + 1) return false;
        double mx = x0 + (f == 0 ? gap : l) / 2.0, mz = z0 + (f == 0 ? l : gap) / 2.0;
        for (int[] o : had) if (Math.hypot(o[0] - mx, o[1] - mz) < 10) return false;
        had.add(new int[]{(int) mx, (int) mz});
        all.add(new int[]{k, f, x0, z0, l, gap, to, lane, room ? storeys : -(high - clear)});
        p.house.braced = Math.max(p.house.braced, high + lane - p.floor);
        q.house.braced = Math.max(q.house.braced, high + lane - q.floor);
        return true;
    }

    private void span(int[] s) {
        int f = s[1], gap = s[5], l = s[4];
        Plot p = plots.get(s[0]);
        double h = Math.min(p.harm, plots.get(s[6]).harm);
        Vox o = Works.span(new Rand(Rand.hash(seed, s[2], s[3])), gap, l, s[8]).turn(f);
        Age.Ruin u = Age.ruin(o, r.fork(s[2] * 1000L + s[3]), new Age.Fate(h * 0.6, 1, 0, 0, r.chance(h * 0.6) ? 1 : 0, 0, 0.3 + 0.4 * h), null);
        set(u.v(), s[2] - 1, s[7], s[3] - 1, p.tint);
    }

    // ================================================================================================ setting them down

    private void lay(Plot p) {
        House o = p.house;
        double h = p.harm, keep = Math.max(1.32 - 0.9 * h + 0.4 * (r.unit() - 0.5), (o.braced + 7.0) / Math.max(8, o.tall()));
        Age.Fate f = new Age.Fate(h, Math.max(0.2, Math.min(1, keep)), o.braced > 0 ? Math.min(0.2, r.range(0.05, 0.5)) : r.range(0.05, 0.5), o.braced > 0 ? 0 : r.chance(h * 0.8) ? 1 : 0,
                (o.braced > 0 ? 0 : 1) + (int) (h * 4), 0, 0.05 + 0.5 * h + 0.2 * r.unit() * h);
        Age.Ruin u = Age.ruin(Houses.draw(r.fork(p.x0 * 1000L + p.z0), o), r.fork(p.x0 * 1000L + p.z0 + 7), f, o);
        int pad = o.pad();
        // the ground made even under it, and its rooms emptied
        for (int x = p.x0; x <= p.x1; x++) for (int z = p.z0; z <= p.z1; z++) {
            for (int k = Math.max(v.lo, y(x, z)); k < p.floor; k++) v.put(x, k, z, CORE);
            for (int k = p.floor + 1; k <= Math.min(roof[g(x, z)], p.top + 1); k++) v.put(x, k, z, VOID);
        }
        set(u.v(), p.x0 - pad, p.floor, p.z0 - pad, p.tint);
        heaps(u, p.x0 - pad, p.floor, p.z0 - pad, p.tint);
    }

    private boolean free(int x, int y, int z) { return part(v.get(x, y, z)) == VOID; }

    private boolean firm(int x, int y, int z) {
        int c = v.get(x, y, z);
        return stone(c) && kind(c) == OCT && arg(c) == FULL;
    }

    /** What the people left in their rooms: jars by the walls, candles, in some a lamp. */
    private void furnish(Plot p, double lit) {
        House o = p.house;
        for (int s = 0; s < o.storeys; s++) {
            int row = p.floor + s * o.rise + 1;
            List<int[]> spots = new ArrayList<>();
            for (int x = p.x0 + 1; x < p.x1; x++) for (int z = p.z0 + 1; z < p.z1; z++) {
                if (!firm(x, row - 1, z) || !free(x, row, z) || !free(x, row + 1, z)) continue;
                for (int f = 0; f < 4; f++) if (firm(x + DX[f], row, z + DZ[f]) && firm(x + DX[f], row + 1, z + DZ[f]) && free(x - DX[f], row, z - DZ[f])) {
                    spots.add(new int[]{x, row, z, f + 2 & 3});
                    break;
                }
            }
            if (spots.isEmpty()) continue;
            if (r.chance(lit)) {
                int[] at = spots.remove(r.below(spots.size()));
                v.set(at[0], at[1], at[2], look == 1 ? r.chance(0.65) ? Fix.CANDLES.of(r.between(1, 3)) : Fix.CRYSTAL.of() : of(LAMP));
            }
            for (int[] at : spots) {
                double u = r.unit();
                if (u < 0.03) v.set(at[0], at[1], at[2], Fix.JAR.of(at[3]));
                else if (u < 0.045) v.set(at[0], at[1], at[2], Fix.CANDLES.of(r.below(4)));
                else corners.add(at);
            }
        }
    }

    /** Draws a building into the level: nothing of it goes into the rock. */
    void set(Vox o, int x0, int y0, int z0, int tint) {
        for (int i = 0; i < o.w; i++) for (int k = 0; k < o.d; k++) {
            int x = x0 + i, z = z0 + k;
            if (!on(x, z) || use(x, z) == ROCK) continue;
            int most = roof[g(x, z)];
            for (int j = o.lo; j <= o.hi; j++) {
                int c = o.get(i, j, k), row = y0 + j;
                if (c == 0 || row > most) continue;
                // what stands out over a lane does not go into another's wall
                if (j <= 0 && trodden(use(x, z))) continue;
                v.set(x, row, z, part(c) == VOID ? c : tinted(c, tint));
            }
        }
    }

    /** What came down lies at the foot; in the lanes people went on walking for a while, and there is less of it. */
    void heaps(Age.Ruin u, int x0, int y0, int z0, int tint) {
        int m = u.margin(), dd = u.v().d + 2 * m;
        for (int i = 0; i < u.v().w + 2 * m; i++) for (int k = 0; k < dd; k++) {
            int heap = u.heap()[i * dd + k], x = x0 + i - m, z = z0 + k - m;
            if (heap <= 0 || !on(x, z)) continue;
            byte s = use(x, z);
            if (s == ROCK || s == WET || s == STAIR || s == TAKEN) continue;
            Plot b = at(x, z);
            if (trodden(s)) heap = Math.min(heap / 2, Rand.unit(seed ^ 9, x, z) < 0.7 ? 1 : 2);
            int foot = b != null ? b.floor : y(x, z), row = foot + 1;
            if (heap <= 0 || !open(v.get(x, row, z))) continue;
            for (int j = 0; j < heap; j += 2, row++) {
                if (!open(v.get(x, row, z))) break;
                double q = Rand.unit(seed ^ 41, x, row, z);
                v.set(x, row, z, tinted(of(q < 0.12 ? TRIM : q < 0.3 ? WALL : RUBBLE, heap - j == 1 ? SLAB : FULL), tint));
            }
        }
    }
}
