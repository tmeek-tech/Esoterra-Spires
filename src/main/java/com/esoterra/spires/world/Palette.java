package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import com.esoterra.spires.city.Dress;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

/** Makes the game's blocks of a city's parts, as its {@link Dress} says. */
final class Palette {
    final Dress dress;
    /** The game's own states of the blocks the dress asks for, by its numbers. */
    private final BlockState[] states;

    Palette(Dress dress) {
        this.dress = dress;
        List<String> f = dress.forms();
        states = new BlockState[f.size()];
        for (int i = 0; i < states.length; i++) states[i] = state(f.get(i));
    }

    private static BlockState state(String s) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), s, false).blockState();
        } catch (CommandSyntaxException e) {
            // a block that has not the shape another version of its mod had: as it comes, then
            Spires.LOGGER.debug("No such state: {}", s);
            int b = s.indexOf('[');
            return BuiltInRegistries.BLOCK.get(new ResourceLocation(b < 0 ? s : s.substring(0, b))).defaultBlockState();
        }
    }

    /** The block for a part ({@link com.esoterra.spires.city.Part}) at a place, null to leave what is there, or to ask {@code land} where only the land can tell. */
    @Nullable
    BlockState state(int code, int x, int y, int z, Dress.Grows grows, IntFunction<BlockState> land) {
        int f = dress.form(code, x, y, z, grows);
        return f >= 0 ? states[f] : f == Dress.LEAVE ? null : land.apply(f);
    }

    /** The turf of such a land, for where the land itself has none that grass would grow in. */
    BlockState turf(int x, int z) {
        int f = dress.turf(x, z);
        return f >= 0 ? states[f] : Blocks.GRASS_BLOCK.defaultBlockState();
    }

    /** What lies under some turf. */
    BlockState earth(BlockState turf, int x, int y, int z) {
        BlockState s = Soil.under(turf);
        if (s != null) return s;
        int f = dress.earth(x, y, z);
        // under the grass in a desert's court there is no sandstone
        return f >= 0 && states[f].is(BlockTags.DIRT) ? states[f] : Blocks.DIRT.defaultBlockState();
    }

    /** The trees its people were fond of: Depths' where that mod is there, and the game's own. */
    List<ConfiguredFeature<?, ?>> fond(Registry<ConfiguredFeature<?, ?>> all) {
        List<ConfiguredFeature<?, ?>> l = new ArrayList<>();
        for (String n : dress.planted) add(l, all, new ResourceLocation("esoterra_depths", "tree/" + n));
        for (String n : dress.plantedElse) add(l, all, ResourceLocation.tryParse(n));
        return l;
    }

    private static void add(List<ConfiguredFeature<?, ?>> to, Registry<ConfiguredFeature<?, ?>> all, @Nullable ResourceLocation id) {
        ConfiguredFeature<?, ?> f = id == null ? null : all.get(id);
        if (f != null) to.add(f);
    }
}
