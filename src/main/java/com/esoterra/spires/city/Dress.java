package com.esoterra.spires.city;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What one city is made of: which block stands for each part of it, read from the files under {@code data/esoterra_spires/esoterra_spires}. A land
 * ({@code lands/*.json}) says which stones its cities are built of, what roofs them, what sand buries them, and what may grow on them if it grows there; a
 * stone ({@code stones/*.json}) says which blocks make its walls when they are sound, cracked, mossy or bare. All of the blocks are the game's or other
 * mods'; where one is missing the next in its line is taken. Blocks are told by name here, as the game writes them, so that the offline look shows what
 * the game will.
 */
public final class Dress {
    /** Tells whether a block is there. */
    public interface Stock {
        boolean has(String block);
    }

    /** Tells whether something grows in the land round a place. */
    public interface Grows {
        boolean has(String block);
    }

    /**
     * Answers of {@link #form} that only the land has a block for: leave what is there; the land's own turf, whole or half, and what lies under it; the wood
     * and the leaves of its trees; one of its flowers.
     */
    public static final int LEAVE = -1, TURF = -2, TURF_HALF = -3, EARTH = -4, WOOD = -5, LEAVES = -6, FLOWER = -7;

    /** Blocks by weight. */
    private record Mix(int[] base, double[] upTo) {
        int pick(double u) {
            double v = u * upTo[upTo.length - 1];
            for (int i = 0; i < base.length; i++) if (v < upTo[i]) return base[i];
            return base[base.length - 1];
        }

        /** One of those that a land has, -1 for none. */
        int pick(double u, java.util.function.IntPredicate has) {
            double all = 0;
            for (int i = 0; i < base.length; i++) if (has.test(base[i])) all += upTo[i] - (i == 0 ? 0 : upTo[i - 1]);
            double v = u * all;
            int last = -1;
            for (int i = 0; i < base.length; i++) if (has.test(base[i])) {
                last = base[i];
                if ((v -= upTo[i] - (i == 0 ? 0 : upTo[i - 1])) < 0) break;
            }
            return last;
        }
    }

    /** A stone's blocks, part by part. */
    private static final class Stone {
        final String name;
        /** By {@link Part}'s wear: sound, cracked, mossy, worn. */
        final Mix[] wall = new Mix[4], rough = new Mix[4], base = new Mix[4], floor = new Mix[4], paving = new Mix[4], trim = new Mix[4];
        Mix carved, sign, smooth, column;

        Stone(String name) { this.name = name; }
    }

    /** What stands in for the stairs, slabs and walls that a block has none of. */
    private static final Map<String, String[]> SHAPED = new HashMap<>();

    static {
        String[][] t = {{"minecraft:cut_sandstone", "minecraft:smooth_sandstone", "minecraft:sandstone"}, {"minecraft:chiseled_sandstone", "minecraft:smooth_sandstone", "minecraft:sandstone"}, {"minecraft:smooth_sandstone", "minecraft:sandstone"},
                {"minecraft:cut_red_sandstone", "minecraft:smooth_red_sandstone", "minecraft:red_sandstone"}, {"minecraft:chiseled_red_sandstone", "minecraft:smooth_red_sandstone", "minecraft:red_sandstone"},
                {"minecraft:smooth_red_sandstone", "minecraft:red_sandstone"}, {"minecraft:cracked_stone_bricks", "immersive_weathering:cracked_stone_bricks", "minecraft:stone_bricks"}, {"minecraft:chiseled_stone_bricks", "minecraft:stone_bricks"},
                {"minecraft:calcite", "create:cut_calcite", "minecraft:diorite"}, {"minecraft:tuff", "create:cut_tuff", "minecraft:cobblestone"}, {"minecraft:packed_mud", "minecraft:mud_bricks"}, {"minecraft:dripstone_block", "create:cut_dripstone", "minecraft:brick"},
                {"minecraft:smooth_stone", "minecraft:stone", "minecraft:cobblestone"}, {"minecraft:stone", "minecraft:cobblestone"}, {"immersive_weathering:mossy_stone", "minecraft:mossy_cobblestone"}, {"immersive_weathering:sandy_dirt", "minecraft:sandstone"},
                {"minecraft:cracked_deepslate_bricks", "minecraft:deepslate_bricks"}, {"minecraft:polished_andesite", "minecraft:andesite"}, {"minecraft:polished_diorite", "minecraft:diorite"}, {"minecraft:polished_granite", "minecraft:granite"},
                {"esoterra_depths:glyph_stone", "minecraft:stone_bricks"}, {"esoterra_depths:glyph_sandstone", "minecraft:smooth_sandstone"}, {"esoterra_depths:glyph_red_sandstone", "minecraft:smooth_red_sandstone"},
                {"esoterra_core:polished_anorthosite", "esoterra_core:anorthosite_bricks"}, {"minecraft:gravel", "minecraft:cobblestone"}, {"minecraft:bricks", "minecraft:brick"}, {"minecraft:cobbled_deepslate", "minecraft:deepslate_bricks"},
                {"minecraft:waxed_oxidized_cut_copper", "minecraft:waxed_oxidized_cut_copper"}, {"minecraft:cracked_deepslate_tiles", "minecraft:deepslate_tiles"}, {"minecraft:chiseled_deepslate", "minecraft:polished_deepslate"},
                {"minecraft:cracked_polished_blackstone_bricks", "minecraft:polished_blackstone_bricks"}, {"minecraft:chiseled_polished_blackstone", "minecraft:polished_blackstone"}};
        for (String[] s : t) SHAPED.put(s[0], Arrays.copyOfRange(s, 1, s.length));
    }

    public final String name;
    public final Veil veil;
    /** The great buildings' stone, and the stones of the houses by tint. */
    private final Stone great;
    private final Stone[] common = new Stone[8];
    private final Mix roofs, bronze, bronzePost, slates, lamp, lampOut, glass, moss, mossCarpet, mossFace, creepers, hang, hangTip, tufts, gravel, turf, earth, drift, driftLayer, driftHalf, rock, sculk, veins;
    /** For every {@link Fix} and each of its ways its form; {@link #LEAVE} where there is no such block. */
    private final int[] fixed = new int[256];
    /** The trees people were fond of, by name: Depths' and the game's own. They stand only where the land has such trees. */
    public final List<String> planted, plantedElse;
    private final long seed;
    private final Stock stock;

    /** Every block it may ask for, as the game writes it; the first is air. */
    private final List<String> forms = new ArrayList<>();
    private final Map<String, Integer> formOf = new HashMap<>();
    /** The blocks that mixes are made of, and for each its form for every set of eighths, then those of its other shapes. */
    private final List<String> bases = new ArrayList<>();
    private final Map<String, Integer> baseOf = new HashMap<>();
    private final List<int[]> shapes = new ArrayList<>();
    private static final int POST = 256, ALONG = 257, FACES = 260, LAYERS = 324, SIZE = 333;

    /**
     * @param land   a land's file
     * @param stones the stones' files by name
     */
    public Dress(String name, Map<String, ?> land, Map<String, ? extends Map<String, ?>> stones, Stock stock, long seed) {
        this.name = name;
        this.stock = stock;
        this.seed = seed;
        form("minecraft:air");
        this.veil = Veil.valueOf(String.valueOf(land.get("veil") == null ? "green" : land.get("veil")).toUpperCase(java.util.Locale.ROOT));
        Map<String, Stone> made = new HashMap<>();
        this.great = made.computeIfAbsent(one(land.get("great"), Rand.unit(Rand.hash(seed, 0x7472, 0x696D))), k -> stone(k, stones));
        for (int i = 0; i < 8; i++) common[i] = made.computeIfAbsent(one(land.get("houses"), (i + 0.5) / 8), k -> stone(k, stones));
        this.roofs = or(land, "roofs", great.trim[0]);
        this.bronze = or(land, "bronze", roofs);
        this.bronzePost = or(land, "bronze_post", great.trim[0]);
        this.slates = or(land, "slates", great.wall[0]);
        this.lamp = mix(land, "lamp");
        this.lampOut = mix(land, "lamp_out");
        this.glass = mix(land, "glass");
        this.moss = mix(land, "moss");
        this.mossCarpet = mix(land, "moss_carpet");
        this.mossFace = mix(land, "moss_face");
        this.creepers = mix(land, "creepers");
        this.hang = mix(land, "hang");
        this.hangTip = mix(land, "hang_tip");
        this.tufts = mix(land, "tufts");
        this.gravel = mix(land, "gravel");
        this.turf = mix(land, "turf");
        this.earth = mix(land, "earth");
        this.drift = mix(land, "drift");
        this.driftLayer = mix(land, "drift_layer");
        this.driftHalf = mix(land, "drift_slab");
        this.rock = mix(land, "rock");
        this.sculk = mix(land, "sculk");
        this.veins = mix(land, "veins");
        Arrays.fill(fixed, LEAVE);
        if (rock != null) {
            Map<?, ?> own = land.get("fix") instanceof Map<?, ?> m ? m : Map.of();
            for (Fix f : Fix.values()) {
                Object o = own.get(f.name().toLowerCase(java.util.Locale.ROOT));
                String[] l = f.named(o == null ? List.of() : o instanceof Iterable<?> ? names(o) : List.of(String.valueOf(o)));
                for (int i = 0; i < 4; i++) {
                    String b = first(stock, l[Math.min(i, l.length - 1)]);
                    if (b != null) fixed[f.ordinal() << 2 | i] = form(b);
                }
            }
        }
        this.planted = names(land.get("planted"));
        this.plantedElse = names(land.get("planted_else"));
        this.water = form("minecraft:water");
        this.lily = form(LILY);
        for (int i = 1; i <= 8; i++) snow[i] = form("minecraft:snow[layers=" + i + "]");
        // every shape a block may be asked for is made now, for many threads ask later
        for (Stone s : made.values()) {
            for (Mix[] l : new Mix[][]{s.wall, s.rough, s.base, s.floor, s.paving, s.trim}) for (Mix m : l) ready(m, 1, POST + 1);
            for (Mix m : new Mix[]{s.carved, s.sign, s.smooth}) ready(m, 1, POST + 1);
            ready(s.column, 1, FACES);
        }
        for (Mix m : new Mix[]{roofs, bronze, slates}) ready(m, 1, POST + 1);
        for (Mix m : new Mix[]{lamp, lampOut, glass, moss, mossCarpet, tufts, gravel, turf, earth, drift, hang, hangTip, rock, sculk}) ready(m, Part.FULL, POST);
        ready(bronzePost, Part.FULL, POST + 1);
        for (Mix m : new Mix[]{mossFace, creepers, veins}) ready(m, FACES + 1, LAYERS);
        ready(driftLayer, LAYERS + 1, SIZE);
        ready(driftHalf, Part.SLAB, Part.SLAB + 1);
    }

    private static final String LILY = "minecraft:lily_pad";
    private final int water, lily;
    private final int[] snow = new int[9];

    private void ready(Mix x, int from, int to) { if (x != null) for (int b : x.base) for (int m = from; m < to; m++) if (m >= 256 || Part.SHAPE[m]) make(b, m); }

    // ================================================================================================ reading

    private static List<String> names(Object o) {
        List<String> l = new ArrayList<>();
        if (o instanceof Iterable<?> i) for (Object q : i) l.add(String.valueOf(q));
        return l;
    }

    /** One of an object's names, by the numbers it gives them. */
    private static String one(Object o, double u) {
        if (!(o instanceof Map<?, ?> m) || m.isEmpty()) throw new IllegalArgumentException("no stones named");
        double all = 0;
        for (Object v : m.values()) all += ((Number) v).doubleValue();
        double at = u * all;
        String last = null;
        for (Map.Entry<?, ?> e : m.entrySet()) {
            last = String.valueOf(e.getKey());
            if ((at -= ((Number) e.getValue()).doubleValue()) < 0) break;
        }
        return last;
    }

    private Stone stone(String name, Map<String, ? extends Map<String, ?>> stones) {
        Map<String, ?> f = stones.get(name);
        if (f == null) throw new IllegalArgumentException("no stone " + name);
        Stone s = new Stone(name);
        s.wall[0] = need(f, "wall", name);
        s.wall[1] = or(f, "cracked", s.wall[0]);
        s.wall[2] = or(f, "mossy", s.wall[0]);
        s.wall[3] = or(f, "worn", s.wall[1]);
        s.rough[0] = or(f, "rough", s.wall[1]);
        s.rough[1] = s.rough[0];
        s.rough[2] = or(f, "rough_mossy", s.rough[0]);
        s.rough[3] = or(f, "rough_worn", s.rough[0]);
        s.base[0] = or(f, "base", s.rough[0]);
        s.base[1] = s.base[0];
        s.base[2] = s.rough[2];
        s.base[3] = s.rough[3];
        Arrays.fill(s.trim, or(f, "trim", s.wall[0]));
        s.floor[0] = or(f, "floor", s.wall[0]);
        s.floor[1] = s.floor[3] = or(f, "floor_worn", s.wall[1]);
        s.paving[0] = or(f, "paving", s.floor[0]);
        s.paving[1] = s.paving[3] = or(f, "paving_worn", s.paving[0]);
        s.paving[2] = s.floor[2] = or(f, "paving_mossy", s.paving[0]);
        s.carved = or(f, "carved", s.trim[0]);
        s.sign = or(f, "sign", s.carved);
        s.smooth = or(f, "smooth", s.wall[0]);
        s.column = or(f, "column", s.trim[0]);
        return s;
    }

    private Mix need(Map<String, ?> f, String key, String of) {
        Mix m = mix(f, key);
        if (m == null) throw new IllegalArgumentException("stone " + of + " has no " + key);
        return m;
    }

    private Mix or(Map<String, ?> f, String key, Mix other) {
        Mix m = mix(f, key);
        return m == null ? other : m;
    }

    /** A list of blocks: {@code "3 mod:block | minecraft:block"}, its weight first, then what is taken of the first of them that is there. */
    private Mix mix(Map<String, ?> f, String key) {
        Object o = f.get(key);
        if (o == null) return null;
        List<String> l = o instanceof Iterable<?> ? names(o) : List.of(String.valueOf(o));
        int[] base = new int[l.size()];
        double[] upTo = new double[l.size()];
        int n = 0;
        double sum = 0;
        for (String s : l) {
            String t = s.strip();
            double w = 1;
            int gap = t.indexOf(' ');
            if (gap > 0 && Character.isDigit(t.charAt(0))) {
                w = Double.parseDouble(t.substring(0, gap));
                t = t.substring(gap + 1);
            }
            String b = first(stock, t);
            if (b == null) continue;
            base[n] = base(b);
            upTo[n++] = sum += w;
        }
        return n == 0 ? null : new Mix(Arrays.copyOf(base, n), Arrays.copyOf(upTo, n));
    }

    /** The first of a line of blocks ({@code "mod:block | minecraft:block"}) that is there; null for none. */
    public static String first(Stock stock, String line) {
        for (String b : line.split("\\|")) if (stock.has(bare(b.strip()))) return b.strip();
        return null;
    }

    private static String bare(String state) {
        int i = state.indexOf('[');
        return i < 0 ? state : state.substring(0, i);
    }

    /** A block with more told about it than its name in the file does. */
    private static String with(String state, String more) { return state.endsWith("]") ? state.substring(0, state.length() - 1) + "," + more + "]" : state + "[" + more + "]"; }

    // ================================================================================================ shapes

    private int form(String s) {
        Integer i = formOf.get(s);
        if (i == null) {
            formOf.put(s, i = forms.size());
            forms.add(s);
        }
        return i;
    }

    private int base(String b) {
        Integer i = baseOf.get(b);
        if (i == null) {
            baseOf.put(b, i = bases.size());
            bases.add(b);
            int[] a = new int[SIZE];
            Arrays.fill(a, -9);
            shapes.add(a);
        }
        return i;
    }

    /** A block's stairs, slab or wall ({@code _stairs} and so on): its own, or those of what stands in for it; null for none. */
    public static String shaped(Stock stock, String b, String what) {
        String t = bare(b);
        String own = stem(t) + what;
        if (stock.has(own)) return own;
        String[] others = SHAPED.get(t);
        if (others != null) for (String o : others) if (stock.has(stem(o) + what)) return stem(o) + what;
        // Create's layered stones and pillars lend from the plain cut of the same stone
        if (t.startsWith("create:")) {
            String s = t.substring(7).replace("layered_", "").replace("_pillar", "").replace("polished_", "").replace("cut_", "");
            if (stock.has("create:cut_" + s + what)) return "create:cut_" + s + what;
        }
        return null;
    }

    private static String stem(String b) { return b.endsWith("bricks") || b.endsWith("tiles") || b.endsWith("shingles") ? b.substring(0, b.length() - 1) : b; }

    private static final String[] FACING = {"east", "south", "west", "north"};
    /** For every set of eighths a stair can fill: how it lies. */
    private static final String[] STAIR = new String[256];

    static {
        int[] side = {0b1010, 0b1100, 0b0101, 0b0011};
        for (int pass = 0; pass < 2; pass++) for (int f = 0; f < 4; f++) for (int t = 0; t < 2; t++) for (int s = 0; s < 5; s++) {
            int left = side[f + 3 & 3], right = side[f + 1 & 3], hi = side[f];
            hi = s == 0 ? hi : s == 1 ? hi | left : s == 2 ? hi | right : s == 3 ? hi & left : hi & right;
            int m = t == 0 ? 15 | hi << 4 : 240 | hi;
            // straight ones first, for two of the others fill the same corner
            if ((s == 0) == (pass == 0) && STAIR[m] == null) STAIR[m] = "[facing=" + FACING[f] + ",half=" + (t == 0 ? "bottom" : "top") + ",shape=" + new String[]{"straight", "inner_left", "inner_right", "outer_left", "outer_right"}[s] + "]";
        }
    }

    /** The form of a block in a shape: a set of eighths, or one of the others. */
    private int shape(int b, int m) {
        int f = shapes.get(b)[m];
        return f == -9 ? LEAVE : f;
    }

    private void make(int b, int m) {
        int[] a = shapes.get(b);
        if (a[m] != -9) return;
        String s = bases.get(b), t = null;
        if (m == Part.FULL) t = s;
        else if (m < 256) {
            boolean slab = m == Part.SLAB || m == Part.SLAB_TOP;
            String o = s.contains("_slab") ? bare(s) : shaped(stock, s, slab ? "_slab" : "_stairs");
            t = o == null ? slab ? null : s : slab ? o + "[type=" + (m == Part.SLAB ? "bottom" : "top") + "]" : STAIR[m] == null ? null : o + STAIR[m];
        } else if (m == POST) {
            t = s.endsWith("_wall") || s.contains("rod") ? s : shaped(stock, s, "_wall");
            if (t == null) t = s;
        } else if (m < FACES) t = bare(s).endsWith("_pillar") || bare(s).endsWith("_log") || bare(s).endsWith("_wood") ? bare(s) + "[axis=" + new String[]{"y", "x", "z"}[m - ALONG] + "]" : s;
        else if (m < LAYERS) {
            StringBuilder q = new StringBuilder();
            for (int f = 0; f < 6; f++) if ((m - FACES >> f & 1) != 0) q.append(q.length() == 0 ? "" : ",").append(f < 4 ? FACING[f] : f == 4 ? "up" : "down").append("=true");
            t = q.length() == 0 || q.indexOf("down") >= 0 && bare(s).equals("minecraft:vine") ? null : with(s, q.toString());
        } else t = m == LAYERS ? null : with(s, "layers=" + (m - LAYERS));
        a[m] = t == null ? LEAVE : form(t);
    }

    // ================================================================================================ asking

    /** Every block {@link #form} may answer with, by its number. */
    public List<String> forms() { return forms; }

    /** The great buildings' stone, and those of the houses, for whoever asks what a city is built of. */
    public String stones() {
        java.util.Set<String> l = new java.util.LinkedHashSet<>(List.of(great.name));
        for (Stone s : common) l.add(s.name);
        return String.join(", ", l);
    }

    /** The turf of such a land and what lies under it, for where nobody can tell what the land itself has. */
    public int turf(int x, int z) { return whole(turf, Rand.unit(seed ^ 71, x, z)); }

    public int earth(int x, int y, int z) { return whole(earth, Rand.unit(seed ^ 72, x, y, z)); }

    private int whole(Mix m, double u) { return m == null ? LEAVE : shape(m.pick(u), Part.FULL); }

    /** What may climb on its walls, by name, the likeliest in such a land first. A city has only one of them ({@link Grows}): two together look like a mistake. */
    public List<String> climbers() {
        List<String> l = new ArrayList<>();
        if (creepers != null) for (int b : creepers.base) l.add(bare(bases.get(b)));
        return l;
    }

    /** The one of a list that the land has, for a shape. */
    private int grown(Mix m, double u, Grows land, int shape) {
        int b = m == null ? -1 : m.pick(u, i -> land.has(bare(bases.get(i))));
        return b < 0 ? LEAVE : shape(b, shape);
    }

    /** The number of the block for a part ({@link Part}) at a place, or one of those below 0 that the land has the block for. */
    public int form(int code, int x, int y, int z, Grows land) {
        int part = Part.part(code), kind = Part.kind(code), arg = Part.arg(code), wear = Math.min(3, Part.wear(code)), tint = Part.tint(code);
        double u = Rand.unit(seed, x, y, z);
        // under the ground there is no turf and nothing grows of itself
        if (rock != null) {
            if (part == Part.SOIL || part == Part.EARTH) return whole(gravel == null ? rock : gravel, u);
            if (part == Part.LEAF || part == Part.LOG || part == Part.ROOT || part == Part.TUFT || part == Part.BLOOM || part == Part.TRAIL) return LEAVE;
        }
        switch (part) {
            case Part.VOID: return 0;
            case Part.WATER: return water;
            case Part.LILY: return land.has(LILY) ? lily : LEAVE;
            case Part.SOIL: return kind == Part.OCT && arg == Part.SLAB ? TURF_HALF : TURF;
            case Part.EARTH: return EARTH;
            case Part.DRIFT:
                if (arg >= 8) return whole(drift, u);
                if (driftLayer != null) return shape(driftLayer.base[0], LAYERS + Math.max(1, arg));
                // where no mod has thin layers of sand, what comes nearest
                return arg == 7 ? whole(drift, u) : arg < 3 || driftHalf == null ? LEAVE : shape(driftHalf.base[0], Part.SLAB);
            case Part.SNOW: return snow[Math.max(1, Math.min(8, arg))];
            case Part.LOG, Part.ROOT: return WOOD;
            case Part.LEAF: return LEAVES;
            case Part.TUFT: return grown(tufts, u, land, Part.FULL);
            case Part.BLOOM: return FLOWER;
            case Part.GRAVEL: return whole(gravel, u);
            case Part.MOSS: return kind == Part.CARPET ? whole(mossCarpet, u) : kind == Part.FACES ? mossFace == null ? LEAVE : shape(mossFace.pick(u), FACES + (arg & 63)) : whole(moss, u);
            case Part.LAMP: return whole(wear == Part.CRACKED ? lampOut : lamp, u);
            case Part.IVY: return grown(creepers, 0, land, FACES + (arg & 63));
            case Part.TRAIL: return grown(arg == 1 ? hangTip : hang, 0, land, Part.FULL);
            case Part.FIX: return fixed[arg];
            case Part.NATIVE: return whole(rock, patch(x, y, z, u));
            case Part.SCULK: return whole(sculk, u);
            case Part.VEIN: return veins == null ? LEAVE : shape(veins.pick(u), FACES + (arg & 63));
            case Part.GLASS: return whole(glass, Rand.unit(seed ^ 6, x, y / 2, z));
            case Part.METAL, Part.INLAY: return kind == Part.POST ? shape(bronzePost.pick(u), POST) : shape(bronze.pick(u), kind == Part.OCT ? eighths(arg) : Part.FULL);
            case Part.ROOF: return shape(roofs.pick(patch(x, y, z, u)), kind == Part.OCT ? eighths(arg) : Part.FULL);
            case Part.TILE: return shape(slates.pick(u), kind == Part.OCT ? eighths(arg) : Part.FULL);
            default: break;
        }
        Stone s = tint == 0 ? great : common[Math.min(7, tint - 1)];
        Mix m = switch (part) {
            case Part.CORE, Part.RUBBLE -> s.rough[wear];
            case Part.BASE -> s.base[wear];
            case Part.FLOOR -> s.floor[wear];
            case Part.PAVE -> s.paving[wear];
            case Part.TRIM, Part.RIB, Part.TRACERY -> s.trim[wear];
            case Part.COLUMN -> kind == Part.PILLAR ? s.column : s.trim[wear];
            case Part.ORN -> s.carved;
            case Part.GLYPH -> s.sign;
            case Part.STATUE -> s.smooth;
            default -> s.wall[wear];
        };
        // in walls the stones of one kind lie together, as they came from one cart
        int b = m.pick(part == Part.PAVE || part == Part.FLOOR ? u : patch(x, y, z, u));
        if (part == Part.TRACERY || kind == Part.POST) return shape(b, POST);
        if (kind == Part.PILLAR) return shape(b, ALONG + Math.min(2, arg));
        return shape(b, kind == Part.OCT ? eighths(arg) : Part.FULL);
    }

    private static int eighths(int m) { return Part.SHAPE[m] ? m : Part.NEAREST[m]; }

    /** Chance that holds over a few blocks together, for what weathers in patches. */
    private double patch(int x, int y, int z, double u) { return 0.7 * Rand.unit(seed ^ 8, Math.floorDiv(x + Math.floorDiv(y, 2), 3), Math.floorDiv(y, 2), Math.floorDiv(z - Math.floorDiv(y, 2), 3)) + 0.3 * u; }
}
