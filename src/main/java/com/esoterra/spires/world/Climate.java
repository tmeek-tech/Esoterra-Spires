package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import com.esoterra.spires.city.Veil;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.common.Tags;

import javax.annotation.Nullable;

/** What the land gives a city: which of the lands it counts as, how much grows there, and what has laid itself over the streets. */
final class Climate {
    private Climate() {}

    private static final String[] LANDS = {"cherry", "wetland", "jungle", "badlands", "savanna", "desert", "cold", "woodland"};
    private static final TagKey<Biome>[] TAGS = tags();
    private static final TagKey<Biome> ANY = TagKey.create(Registries.BIOME, new ResourceLocation(Spires.MOD_ID, "grows/any"));

    @SuppressWarnings("unchecked")
    private static TagKey<Biome>[] tags() {
        TagKey<Biome>[] t = new TagKey[LANDS.length];
        for (int i = 0; i < t.length; i++) t[i] = TagKey.create(Registries.BIOME, new ResourceLocation(Spires.MOD_ID, "grows/" + LANDS[i]));
        return t;
    }

    /** The land a biome counts as: what its tag {@code esoterra_spires:grows/<land>} says, or else what its weather does. */
    static String land(Holder<Biome> b) {
        for (int i = 0; i < TAGS.length; i++) if (b.is(TAGS[i])) return LANDS[i];
        if (!b.value().hasPrecipitation()) return b.is(BiomeTags.IS_BADLANDS) ? "badlands" : b.is(Tags.Biomes.IS_SANDY) || b.is(Tags.Biomes.IS_DESERT) ? "desert" : "savanna";
        return b.value().getBaseTemperature() < 0.3F ? "cold" : "woodland";
    }

    /** The same as a number, for {@link com.esoterra.spires.city.Land#kind}: 0 for water and its shores, which any land may have. */
    static int kind(Holder<Biome> b) {
        if (b.is(ANY)) return 0;
        String land = land(b);
        for (int i = 0; i < LANDS.length; i++) if (LANDS[i].equals(land)) return i + 1;
        return 0;
    }

    /** How much a city is wished for there: deserts, badlands, jungles and cherry groves are rare, and a city shows them at their best. */
    static double charm(Holder<Biome> b) {
        return switch (land(b)) {
            case "desert" -> 1.1;
            case "badlands", "cherry", "jungle" -> 0.6;
            case "savanna", "wetland" -> 0.25;
            default -> 0;
        };
    }

    /** What lies over a city there. A cold land has snow only where it stays. */
    static Veil veil(Holder<Biome> b, Veil land) { return land == Veil.SNOW && b.value().getBaseTemperature() >= 0.15F ? Veil.GREEN : land; }

    /** 0 where next to nothing grows on stone, 1 where everything does. */
    static double lush(Holder<Biome> b) {
        Biome.ClimateSettings c = b.value().getModifiedClimateSettings();
        String land = land(b);
        if (land.equals("desert") || land.equals("badlands")) return 0.08;
        if (land.equals("savanna")) return 0.35;
        double wet = Math.max(0, Math.min(1, c.downfall()));
        // a prairie knows no rain, yet it is green
        if (!c.hasPrecipitation()) return 0.4;
        if (c.temperature() < 0.15F) return 0.22 + 0.2 * wet;
        return Math.max(0.3, Math.min(1, 0.3 + 0.7 * wet));
    }

    /** How deep sand lies in a city there, as a share of the deep desert's. */
    static double sand(Holder<Biome> b) { return land(b).equals("desert") ? Veil.SAND.sand : land(b).equals("badlands") ? Veil.DUST.sand : 0; }

    /**
     * How much moss a land has on its stones: all they can bear where it has beds of moss, much of it in a damp wood, less in the open, none at all where it is
     * dry or snow lies all year.
     */
    static double moss(Holder<Biome> b, double lush, @Nullable Growth g) {
        if (lush < 0.36 || b.value().getBaseTemperature() < 0.15F) return 0;
        if (g != null && (g.has("minecraft:moss_block") || g.has("minecraft:moss_carpet"))) return 1;
        return lush > 0.8 ? 0.85 : lush > 0.55 ? 0.62 : 0.35;
    }
}
