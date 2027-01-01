package com.esoterra.spires.city;

import java.util.ArrayList;
import java.util.List;

/**
 * Where in a stretch of land a city would have been founded: on a low hill or a broad level, with room on every side, water in sight if there
 * is any, and no cliffs through its streets.
 */
public final class Site {
    /** Between the places looked at. */
    private static final int STEP = 32;
    /** How far a city looks round itself: its size and the land in sight beyond it. */
    private static final int ROOM = 7, SIGHT = 10;
    /** How many of the best places are asked what land they lie in. */
    private static final int CHOICE = 160;

    public final int x, z;
    /** How far from its middle the city may reach. */
    public final int size;
    public final double score;

    private Site(int x, int z, int size, double score) {
        this.x = x;
        this.z = z;
        this.size = size;
        this.score = score;
    }

    /**
     * The best sites with their middles in a square of land, the best first, none close to another. Empty where there is none.
     *
     * @param x0 the square's corner
     * @param width its side in blocks
     * @param highest the highest the ground may lie under a city's middle, so that its towers stay under the sky's end
     */
    public static List<Site> find(long seed, int x0, int z0, int width, int highest, int most, Land land) {
        int m = Math.max(1, width / STEP), n = m + 2 * SIGHT + 1, sea = land.sea();
        float[] h = new float[n * n];
        boolean[] seen = new boolean[n * n];
        List<Site> all = new ArrayList<>();
        Rand r = new Rand(seed);
        for (int i = 0; i <= m; i++)
            for (int k = 0; k <= m; k++) {
                double luck = r.unit() * 0.6;
                Site s = judge(h, seen, n, i + SIGHT, k + SIGHT, x0 - SIGHT * STEP, z0 - SIGHT * STEP, sea, highest, luck, land);
                if (s != null) all.add(s);
            }
        all.sort((a, b) -> Double.compare(b.score, a.score));
        // among the good ones, what land they lie in counts too
        List<Site> good = new ArrayList<>(all.subList(0, Math.min(CHOICE, all.size())));
        good.replaceAll(s -> new Site(s.x, s.z, s.size, s.score + land.charm(s.x, s.z)));
        good.sort((a, b) -> Double.compare(b.score, a.score));
        for (int k = 0; k < good.size(); k++) all.set(k, good.get(k));
        List<Site> best = new ArrayList<>();
        int asked = 0;
        for (Site s : all) {
            boolean apart = true;
            for (Site o : best) apart &= Math.hypot(s.x - o.x, s.z - o.z) >= 120;
            if (!apart || !welcome(s, land) || !dry(s, land)) {
                if (apart && ++asked > PATIENCE) break;
                continue;
            }
            best.add(s);
            if (best.size() >= most) break;
        }
        return best;
    }

    /** After how many places that would not do no more are asked about. */
    private static final int PATIENCE = 400;
    private static final int[] TURNS = {0, 12, 6, 18, 3, 15, 9, 21, 1, 13, 7, 19, 4, 16, 10, 22, 2, 14, 8, 20, 5, 17, 11, 23};

    /** Whether no water comes nearer than the least of cities reaches. {@link City} looks with more care, but one planned in vain costs far more. */
    private static boolean dry(Site s, Land land) {
        int sea = land.sea();
        for (int q : TURNS) {
            double c = Math.cos(q * Math.PI / 12), n = Math.sin(q * Math.PI / 12);
            for (int d = 28, wet = 0; d <= 100; d += 6) {
                wet = land.ground(s.x + (int) Math.round(c * d), s.z + (int) Math.round(n * d)) < sea + 1 ? wet + 1 : 0;
                if (wet == 3) return false;
            }
        }
        return true;
    }

    /** How much of the land in and round a city has to be of one kind, and how far beyond its walls that counts. */
    private static final double SAME = 0.85;
    private static final int SEEN = 40;

    /** Whether two places are of one kind of land, or one of them of none. */
    static boolean like(int a, int b) { return a == b || a == 0 || b == 0; }

    /**
     * Whether the lands there take a city: the middle's own, and most of those round it, and all but a little of what one sees from its walls is one kind of
     * land. A city is built and buried as the land in its middle asks for, so half of one in another land would look out of place.
     */
    private static boolean welcome(Site s, Land land) {
        if (!land.allowed(s.x, s.z)) return false;
        int ok = 0, kind = land.kind(s.x, s.z), all = 0, other = 0;
        for (int q = 0; q < 8; q++) if (land.allowed(s.x + (int) (Math.cos(q * Math.PI / 4) * 110), s.z + (int) (Math.sin(q * Math.PI / 4) * 110))) ok++;
        if (ok < 5) return false;
        // in rings, with as many places on each as it is long
        for (int g = 1; g <= RINGS; g++) all += 6 * g;
        for (int g = 1; g <= RINGS; g++)
            for (int q = 0; q < 6 * g; q++) {
                double a = (q + 0.5 * (g & 1)) * Math.PI / (3 * g), d = (double) (s.size + SEEN) * g / RINGS;
                int there = land.kind(s.x + (int) Math.round(Math.cos(a) * d), s.z + (int) Math.round(Math.sin(a) * d));
                if (!like(there, kind) && ++other > (1 - SAME) * all) return false;
            }
        return true;
    }

    private static final int RINGS = 6;

    private static float at(float[] h, boolean[] seen, int n, int i, int k, int ox, int oz, Land land) {
        int c = i * n + k;
        if (!seen[c]) {
            seen[c] = true;
            h[c] = land.ground(ox + i * STEP, oz + k * STEP);
        }
        return h[c];
    }

    private static Site judge(float[] h, boolean[] seen, int n, int i, int k, int ox, int oz, int sea, int highest, double luck, Land land) {
        float mid = at(h, seen, n, i, k, ox, oz, land);
        if (mid < sea + 2 || mid > highest) return null;
        // the ground close by first: most places fall out here
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
            float y = at(h, seen, n, i + a, k + b, ox, oz, land);
            if (y < sea + 1 || Math.abs(y - mid) > 26) return null;
        }
        int in = 0, dry = 0;
        double sum = 0, sq = 0, rough = 0, rim = 0;
        int rims = 0, water = 0, looks = 0, high = 0;
        for (int a = -SIGHT; a <= SIGHT; a++)
            for (int b = -SIGHT; b <= SIGHT; b++) {
                double d = Math.hypot(a, b);
                if (d > SIGHT + 0.3) continue;
                float y = at(h, seen, n, i + a, k + b, ox, oz, land);
                if (d <= ROOM) {
                    in++;
                    if (y >= sea + 1) {
                        dry++;
                        sum += y;
                        sq += y * y;
                        float e = at(h, seen, n, i + a + (a < SIGHT ? 1 : -1), k + b, ox, oz, land), s = at(h, seen, n, i + a, k + b + (b < SIGHT ? 1 : -1), ox, oz, land);
                        rough += Math.max(0, Math.hypot(y - e, y - s) / STEP - 0.12);
                    }
                    if (d > 4) {
                        rim += y;
                        rims++;
                    }
                } else {
                    looks++;
                    if (y < sea) water++;
                    if (y > mid + 45) high++;
                }
            }
        double share = dry / (double) in, mean = sum / Math.max(1, dry), spread = Math.sqrt(Math.max(0, sq / Math.max(1, dry) - mean * mean));
        if (share < 0.72) return null;
        double rise = mid - rim / rims;
        double s = 3 * share - 0.055 * spread - 9 * rough / dry + 0.07 * Math.max(-8, Math.min(14, rise)) + 1.6 * Math.min(0.35, water / (double) looks) + 0.9 * Math.min(0.4, high / (double) looks) + luck;
        if (s < 0.6) return null;
        int x = ox + i * STEP, z = oz + k * STEP;
        return new Site(x, z, share > 0.9 ? 232 : share > 0.8 ? 215 : 200, s);
    }
}
