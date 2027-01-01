package com.esoterra.spires;

import net.minecraftforge.common.ForgeConfigSpec;

/** What a player can turn off for themselves. (Where cities stand and how far apart is told by the data pack: worldgen/structure_set/cities.json.) */
public final class SpiresConfig {
    private SpiresConfig() {}

    public static final ForgeConfigSpec CLIENT;
    public static final ForgeConfigSpec.BooleanValue SOUNDS, MOTES, NAMES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        SOUNDS = b.comment("Quiet wind and the hum of the old rings inside a city. Their volume follows Ambient/Environment.").define("sounds", true);
        MOTES = b.comment("Dust and seeds in the light of a city, a few of them glowing at night.").define("motes", true);
        NAMES = b.comment("Shows a city's name as you walk into it.").define("names", true);
        CLIENT = b.build();
    }
}
