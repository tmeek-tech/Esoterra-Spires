package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraftforge.fml.ModList;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/** The ground a city stands on, as the land round it has it: its turf or its sand, what lies under that, and the half blocks of it. */
final class Soil {
    private Soil() {}

    /**
     * What gathers in the streets of a land, by what lies on top of it there: its turf, its podzol, its sand.
     *
     * @param top  its top block
     * @param over what lies on that
     * @return null where nothing grows in it: no rock comes to lie on a street, nor bare dirt that something else had covered
     */
    @Nullable
    static BlockState own(BlockState top, BlockState over) {
        Block under = Halves.WHOLE.get(over.getBlock());
        if (under != null) top = under.defaultBlockState();
        if (!top.is(BlockTags.SAND) && !top.is(Blocks.SNOW_BLOCK) && (!top.is(BlockTags.DIRT) || top.is(Blocks.DIRT) || top.is(Blocks.ROOTED_DIRT))) return null;
        return top.hasProperty(BlockStateProperties.SNOWY) ? top.setValue(BlockStateProperties.SNOWY, false) : top;
    }

    /** What lies under such ground; null for whatever does so in that land. */
    @Nullable
    static BlockState under(BlockState top) {
        return top.is(Blocks.RED_SAND) ? Blocks.RED_SANDSTONE.defaultBlockState() : top.is(BlockTags.SAND) ? Blocks.SANDSTONE.defaultBlockState() : null;
    }

    /** Half a block of such ground; null where no mod has one. */
    @Nullable
    static BlockState half(BlockState ground) {
        BlockState s = Halves.HALF.get(ground.getBlock());
        return s != null && s.hasProperty(BlockStateProperties.SNOWY) && ground.hasProperty(BlockStateProperties.SNOWY) ? s.setValue(BlockStateProperties.SNOWY, ground.getValue(BlockStateProperties.SNOWY)) : s;
    }

    /** What the half blocks are of: Terrain Slabs' own list of them, if that mod is there. */
    private static final class Halves {
        /** By the whole block, how its half lies on the ground; by the half block, the whole one. */
        static final Map<Block, BlockState> HALF = new HashMap<>();
        static final Map<Block, Block> WHOLE = new HashMap<>();

        static {
            if (ModList.get().isLoaded("terrain_slabs")) try {
                java.lang.reflect.Method m = Class.forName("net.countered.terrainslabs.block.ModSlabsMap").getMethod("getSlabForBlock", Block.class);
                for (Block b : BuiltInRegistries.BLOCK) if (m.invoke(null, b) instanceof Block s) put(b, s);
            } catch (ReflectiveOperationException | LinkageError e) {
                Spires.LOGGER.warn("Terrain Slabs does not tell its half blocks as it did, so only the common ones are used: {}", e.toString());
                String[][] some = {{"grass_block", "grass_slab"}, {"podzol", "podzol_slab"}, {"coarse_dirt", "coarse_slab"}, {"mycelium", "mycelium_slab"}, {"mud", "mud_slab"}, {"moss_block", "moss_slab"}, {"sand", "sand_slab"},
                        {"red_sand", "red_sand_slab"}, {"gravel", "gravel_slab"}};
                for (String[] n : some) put(BuiltInRegistries.BLOCK.get(new ResourceLocation(n[0])), BuiltInRegistries.BLOCK.get(new ResourceLocation("terrain_slabs", n[1])));
            }
        }

        private static void put(Block whole, Block half) {
            BlockState s = half.defaultBlockState();
            if (whole == half || whole instanceof SlabBlock || !s.hasProperty(BlockStateProperties.SLAB_TYPE)) return;
            s = s.setValue(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM);
            // the mark of those the land was made with
            for (Property<?> p : s.getProperties()) if (p instanceof BooleanProperty q && p.getName().equals("generated")) s = s.setValue(q, true);
            HALF.put(whole, s);
            WHOLE.putIfAbsent(half, whole);
        }
    }
}
