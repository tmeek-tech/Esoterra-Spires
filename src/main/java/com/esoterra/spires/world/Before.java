package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import com.esoterra.spires.city.Dress;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;

/**
 * Version 0.1.0 built its cities of 262 blocks of its own. There are none any more, so that a world made with it would be left with holes where its
 * cities stood: here each of them becomes the block that stands in its place now, in the land, in chests and in anyone's hands.
 */
public final class Before {
    private Before() {}

    private static final String[] STONES = {"travertine", "bluestone", "hamstone", "rose_sandstone"};
    /** For each stone: bricks, worn bricks, mossy bricks, rubble, mossy rubble, dressed stone, paving, pillar, carved, inscribed. */
    private static final String[][] NOW = {
            {"create:cut_limestone_bricks | minecraft:stone_bricks", "create:small_limestone_bricks | minecraft:cracked_stone_bricks", "minecraft:mossy_stone_bricks", "create:cut_limestone | minecraft:cobblestone",
                    "minecraft:mossy_cobblestone", "create:polished_cut_limestone | minecraft:polished_andesite", "create:small_limestone_bricks | minecraft:stone_bricks", "create:limestone_pillar | minecraft:stone_bricks",
                    "create:layered_limestone | minecraft:chiseled_stone_bricks", "esoterra_depths:glyph_stone | minecraft:chiseled_stone_bricks"},
            {"minecraft:stone_bricks", "minecraft:cracked_stone_bricks", "minecraft:mossy_stone_bricks", "minecraft:cobblestone", "minecraft:mossy_cobblestone", "create:polished_cut_andesite | minecraft:polished_andesite",
                    "minecraft:stone_bricks", "create:andesite_pillar | minecraft:stone_bricks", "minecraft:chiseled_stone_bricks", "esoterra_depths:glyph_stone | minecraft:chiseled_stone_bricks"},
            {"minecraft:cut_sandstone", "minecraft:sandstone", "minecraft:sandstone", "minecraft:sandstone", "minecraft:sandstone", "minecraft:smooth_sandstone", "minecraft:cut_sandstone", "minecraft:cut_sandstone",
                    "minecraft:chiseled_sandstone", "esoterra_depths:glyph_sandstone | minecraft:chiseled_sandstone"},
            {"minecraft:cut_red_sandstone", "minecraft:red_sandstone", "minecraft:red_sandstone", "minecraft:red_sandstone", "minecraft:red_sandstone", "minecraft:smooth_red_sandstone", "minecraft:cut_red_sandstone",
                    "minecraft:cut_red_sandstone", "minecraft:chiseled_red_sandstone", "esoterra_depths:glyph_red_sandstone | minecraft:chiseled_red_sandstone"}};

    public static void listen(MissingMappingsEvent e) {
        int n = 0;
        for (MissingMappingsEvent.Mapping<Block> m : e.getMappings(Registries.BLOCK, Spires.MOD_ID)) {
            String b = now(m.getKey().getPath());
            if (b == null) continue;
            m.remap(ForgeRegistries.BLOCKS.getValue(new ResourceLocation(b)));
            n++;
        }
        for (MissingMappingsEvent.Mapping<Item> m : e.getMappings(Registries.ITEM, Spires.MOD_ID)) {
            String b = now(m.getKey().getPath());
            if (b != null) m.remap(ForgeRegistries.ITEMS.getValue(new ResourceLocation(b)));
        }
        if (n > 0) Spires.LOGGER.info("This world was made with an older version: {} of its blocks are now the game's and other mods'", n);
    }

    /** What one of the old blocks is now. */
    static String now(String old) {
        String shape = "", s = old;
        for (String q : new String[]{"_stairs", "_slab", "_wall"}) if (old.endsWith(q)) s = old.substring(0, old.length() - (shape = q).length());
        String line = null;
        switch (s) {
            case "verdigris" -> line = "create:waxed_oxidized_copper_tiles | minecraft:waxed_oxidized_cut_copper";
            case "verdigris_tiles", "verdigris_tile" -> line = "create:waxed_oxidized_copper_shingles | minecraft:waxed_oxidized_cut_copper";
            case "verdigris_post" -> line = "minecraft:prismarine_wall";
            case "ring_lamp" -> line = "minecraft:ochre_froglight";
            case "dark_ring_lamp" -> line = "minecraft:white_stained_glass";
            case "ruin_ivy" -> line = "minecraft:vine";
            default -> {
                for (int i = 0; i < STONES.length; i++) if (s.contains(STONES[i])) line = s.endsWith("_lattice") ? "minecraft:iron_bars" : NOW[i][cut(s.replace(STONES[i], ""))];
            }
        }
        String b = line == null ? null : Dress.first(Lands::has, line);
        if (b == null || shape.isEmpty()) return b;
        String t = Dress.shaped(Lands::has, b, shape);
        return t == null ? b : t;
    }

    /** Which of the ten cuts a name without its stone is. */
    private static int cut(String s) {
        boolean mossy = s.startsWith("mossy_");
        if (s.startsWith("carved_")) return 8;
        if (s.startsWith("inscribed_")) return 9;
        if (s.endsWith("_pillar")) return 7;
        if (s.endsWith("_rubble")) return mossy ? 4 : 3;
        if (mossy) return 2;
        if (s.endsWith("_paving") || s.contains("_tile")) return 6;
        if (s.startsWith("cracked_") || s.startsWith("weathered_")) return 1;
        return s.contains("_brick") ? 0 : 5;
    }
}
