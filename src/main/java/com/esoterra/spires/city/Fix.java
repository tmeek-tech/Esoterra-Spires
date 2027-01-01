package com.esoterra.spires.city;

/**
 * Small things that stand in the cities below just as the game has them, neither cut stone nor what grows over it: lamps, jars, chests, sculk, and
 * the glowing plants of Depths' gardens. Each comes in up to four ways: turned east, south, west and north, or in four sizes or colours. A land's file
 * may name other blocks for them ({@code "fix": {"lantern": "minecraft:lantern"}}).
 */
public enum Fix {
    LANTERN("minecraft:soul_lantern"),
    HUNG("minecraft:soul_lantern[hanging=true]"),
    /** Upright, along x, along z. */
    CHAIN(Turn.AXIS, "minecraft:chain[axis=y]", "minecraft:chain[axis=x]", "minecraft:chain[axis=z]"),
    /** One to four of them, burning. */
    CANDLES(Turn.NONE, "minecraft:candle[candles=1,lit=true]", "minecraft:candle[candles=2,lit=true]", "minecraft:candle[candles=3,lit=true]", "minecraft:candle[candles=4,lit=true]"),
    FIRE("minecraft:soul_fire"),
    /** What that fire burns on. */
    EMBERS("minecraft:soul_sand"),
    CHEST(Turn.WAY, "esoterra_depths:stone_chest[facing=%] | minecraft:chest[facing=%]"),
    JAR(Turn.WAY, "minecraft:decorated_pot[facing=%]"),
    /** A long bone, upright, along x, along z. */
    BONE(Turn.AXIS, "minecraft:bone_block[axis=y]", "minecraft:bone_block[axis=x]", "minecraft:bone_block[axis=z]"),
    SENSOR("minecraft:sculk_sensor"),
    SHRIEKER("minecraft:sculk_shrieker[can_summon=true]"),
    CATALYST("minecraft:sculk_catalyst"),
    ICE(Turn.NONE, "minecraft:packed_ice", "minecraft:blue_ice", "minecraft:snow_block"),
    /** A stone with a rune of the Blue Reaches in it, in one of four worked stones. */
    RUNE_REACHES(Turn.NONE, "esoterra_depths:blue_reaches_rune_stone[host=deepslate_bricks] | minecraft:deepslate_bricks", "esoterra_depths:blue_reaches_rune_stone[host=deepslate_tiles] | minecraft:deepslate_tiles",
            "esoterra_depths:blue_reaches_rune_stone[host=polished_deepslate] | minecraft:polished_deepslate", "esoterra_depths:blue_reaches_rune_stone[host=cracked_deepslate_bricks] | minecraft:cracked_deepslate_bricks"),
    /** And one of the Deep Gardens in a vent's stone. */
    RUNE_GARDENS(Turn.NONE, "esoterra_depths:deep_gardens_rune_stone[host=blackstone] | minecraft:blackstone"),
    /** Blue vines that hang and glow, and their tips. */
    VINE("esoterra_depths:blue_glow_vines_plant | minecraft:cave_vines_plant"),
    VINE_TIP("esoterra_depths:blue_glow_vines | minecraft:cave_vines"),
    /** What grows out of the stones in the Blue Reaches. */
    SPROUT(Turn.NONE, "esoterra_depths:blue_glow_mushroom | minecraft:warped_fungus", "esoterra_depths:glowbell | minecraft:warped_roots", "minecraft:warped_roots"),
    /** A crystal on the ground, on the ceiling, and on a wall, turned away from it. */
    CRYSTAL(Turn.NONE, "esoterra_depths:sapphire_cluster[facing=up] | minecraft:amethyst_cluster[facing=up]", "esoterra_depths:sapphire_cluster[facing=down] | minecraft:amethyst_cluster[facing=down]",
            "esoterra_depths:medium_sapphire_bud[facing=up] | minecraft:medium_amethyst_bud[facing=up]", "esoterra_depths:medium_sapphire_bud[facing=down] | minecraft:medium_amethyst_bud[facing=down]"),
    CRYSTAL_SIDE(Turn.WAY, "esoterra_depths:sapphire_cluster[facing=%] | minecraft:amethyst_cluster[facing=%]"),

    // the Deep Gardens' own, each in four colours: magenta, violet, lime, light blue
    MAT(Turn.NEON, "esoterra_depths:glow_mat[neon=%] | minecraft:warped_nylium"),
    THIN_MAT(Turn.NEON, "esoterra_depths:thin_glow_mat[neon=%] | minecraft:warped_nylium"),
    CAP(Turn.NEON, "esoterra_depths:glow_cap[neon=%,gills=0,rim=false] | minecraft:shroomlight"),
    CAP_RIM(Turn.NEON, "esoterra_depths:glow_cap[neon=%,gills=0,rim=true] | minecraft:shroomlight"),
    CROWN(Turn.NEON, "esoterra_depths:vent_crown[neon=%] | minecraft:crying_obsidian"),
    BEADS(Turn.NEON, "esoterra_depths:vent_beads[neon=%] | minecraft:crying_obsidian"),
    GRASS(Turn.NEON, "esoterra_depths:filament_grass[neon=%] | minecraft:warped_roots"),
    TUFT(Turn.NEON, "esoterra_depths:filament_tuft[neon=%] | minecraft:nether_sprouts"),
    TALL_FOOT(Turn.NEON, "esoterra_depths:tall_filament_grass[neon=%,half=lower]"),
    TALL_HEAD(Turn.NEON, "esoterra_depths:tall_filament_grass[neon=%,half=upper]"),
    MUSHROOMS(Turn.NEON, "esoterra_depths:neon_mushrooms[neon=%,mushrooms=2] | minecraft:crimson_fungus"),
    WORMS(Turn.NEON, "esoterra_depths:tube_worms[neon=%]"),
    STEM("esoterra_depths:pale_stem | minecraft:mushroom_stem"),
    /** Glowworms under a ceiling, few or many, and the threads they let down. */
    GLOWWORMS(Turn.NONE, "esoterra_depths:glowworms[worms=1]", "esoterra_depths:glowworms[worms=2]", "esoterra_depths:glowworms[worms=3]"),
    THREAD("esoterra_depths:glowworm_threads_plant"),
    THREAD_TIP("esoterra_depths:glowworm_threads"),
    /** Black dripstone that hangs, from its foot to its tip, and that stands. */
    SPIKE(Turn.NONE, "esoterra_depths:pointed_black_dripstone[vertical_direction=down,thickness=tip] | minecraft:pointed_dripstone[vertical_direction=down,thickness=tip]",
            "esoterra_depths:pointed_black_dripstone[vertical_direction=down,thickness=frustum] | minecraft:pointed_dripstone[vertical_direction=down,thickness=frustum]",
            "esoterra_depths:pointed_black_dripstone[vertical_direction=down,thickness=middle] | minecraft:pointed_dripstone[vertical_direction=down,thickness=middle]",
            "esoterra_depths:pointed_black_dripstone[vertical_direction=down,thickness=base] | minecraft:pointed_dripstone[vertical_direction=down,thickness=base]"),
    TOOTH(Turn.NONE, "esoterra_depths:pointed_black_dripstone[vertical_direction=up,thickness=tip] | minecraft:pointed_dripstone[vertical_direction=up,thickness=tip]",
            "esoterra_depths:pointed_black_dripstone[vertical_direction=up,thickness=frustum] | minecraft:pointed_dripstone[vertical_direction=up,thickness=frustum]",
            "esoterra_depths:pointed_black_dripstone[vertical_direction=up,thickness=base] | minecraft:pointed_dripstone[vertical_direction=up,thickness=base]");

    /** What its four ways are, and how the game names them. */
    private enum Turn {
        NONE, AXIS, WAY("east", "south", "west", "north"), NEON("magenta", "violet", "lime", "light_blue");

        final String[] names;

        Turn(String... names) { this.names = names; }
    }

    private static final Fix[] ALL = values();

    private final Turn turn;
    /** Lines of blocks ({@link Dress#first}), one for each way it comes in. */
    final String[] lines;

    Fix(String line) { this(Turn.NONE, line); }

    Fix(Turn turn, String... lines) {
        this.turn = turn;
        this.lines = turn == Turn.WAY || turn == Turn.NEON ? ways(turn, lines[0]) : lines;
    }

    private static String[] ways(Turn t, String line) {
        String[] l = new String[4];
        for (int i = 0; i < 4; i++) l[i] = line.replace("%", t.names[i]);
        return l;
    }

    /** A land's own lines for it: one for all its ways, with a {@code %} for the way, or one for each. */
    String[] named(java.util.List<String> own) {
        if (own.isEmpty()) return lines;
        if (own.size() == 1 && (turn == Turn.WAY || turn == Turn.NEON)) return ways(turn, own.get(0));
        return own.toArray(new String[0]);
    }

    public int of() { return Part.of(Part.FIX, Part.THING, ordinal() << 2); }

    /** @param way the way it is turned (0 east, 1 south, 2 west, 3 north), its size or its colour */
    public int of(int way) { return Part.of(Part.FIX, Part.THING, ordinal() << 2 | way & 3); }

    public static boolean is(int code, Fix f) { return Part.part(code) == Part.FIX && Part.arg(code) >> 2 == f.ordinal(); }

    /** Whether something of this kind fills its whole place. */
    static boolean fills(int code) {
        return switch (ALL[Part.arg(code) >> 2]) {
            case EMBERS, CATALYST, ICE, RUNE_REACHES, RUNE_GARDENS, BONE, MAT, THIN_MAT, CAP, CAP_RIM, CROWN, BEADS, STEM -> true;
            default -> false;
        };
    }

    /** The same thing a quarter turn clockwise. */
    static int turned(int c) {
        int a = Part.arg(c), way = a & 3;
        return switch (ALL[a >> 2].turn) {
            case WAY -> c & ~3 | way + 1 & 3;
            case AXIS -> way == 0 ? c : c & ~3 | 3 - way;
            default -> c;
        };
    }

    static int mirrored(int c) { return ALL[Part.arg(c) >> 2].turn == Turn.WAY && (c & 1) == 0 ? c ^ 2 : c; }
}
