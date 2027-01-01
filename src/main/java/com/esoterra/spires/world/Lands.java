package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import com.esoterra.spires.city.Dress;
import com.google.gson.Gson;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.event.AddReloadListenerEvent;

import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The files that say what cities are built of and what grows in them: {@code data/<any>/esoterra_spires/lands/*.json} and {@code .../stones/*.json}.
 * A data pack may add stones, or put its own file in the place of one of ours.
 */
public final class Lands extends SimplePreparableReloadListener<Lands.Files> {
    record Files(Map<String, Map<String, ?>> lands, Map<String, Map<String, ?>> stones) {}

    private static volatile Files files = new Files(Map.of(), Map.of());
    /** What a city is built of when every file is broken. */
    private static final Files BARE = new Files(Map.of("woodland", Map.of("great", Map.of("stone", 1), "houses", Map.of("stone", 1), "moss", List.of("minecraft:moss_block"), "turf", List.of("minecraft:grass_block"),
            "earth", List.of("minecraft:dirt"), "lamp", List.of("minecraft:glowstone"))), Map.of("stone", Map.of("wall", List.of("minecraft:stone_bricks"))));

    public static void listen(AddReloadListenerEvent e) { e.addListener(new Lands()); }

    @Override
    protected Files prepare(ResourceManager all, ProfilerFiller p) { return new Files(read(all, "lands"), read(all, "stones")); }

    @Override
    protected void apply(Files f, ResourceManager all, ProfilerFiller p) { files = f; }

    private static Map<String, Map<String, ?>> read(ResourceManager all, String folder) {
        Map<String, Map<String, ?>> m = new HashMap<>();
        String at = Spires.MOD_ID + "/" + folder;
        for (Map.Entry<ResourceLocation, Resource> e : all.listResources(at, l -> l.getPath().endsWith(".json")).entrySet()) {
            String path = e.getKey().getPath(), name = path.substring(at.length() + 1, path.length() - 5);
            // another's file goes before ours of the same name
            if (m.containsKey(name) && e.getKey().getNamespace().equals(Spires.MOD_ID)) continue;
            try (Reader r = e.getValue().openAsReader()) {
                Map<String, ?> v = new Gson().fromJson(r, Map.class);
                if (v != null) m.put(name, v);
            } catch (Exception x) {
                Spires.LOGGER.error("{} cannot be read", e.getKey(), x);
            }
        }
        return m;
    }

    static boolean has(String block) {
        ResourceLocation id = ResourceLocation.tryParse(block);
        return id != null && BuiltInRegistries.BLOCK.containsKey(id);
    }

    /** What a city of a land is made of. Whatever is wrong with the files, it is made of something. */
    static Dress dress(String land, long seed) {
        Files f = files;
        for (String name : new String[]{land, "woodland"}) {
            Map<String, ?> l = f.lands.get(name);
            if (l == null) continue;
            try {
                return new Dress(name, l, f.stones, Lands::has, seed);
            } catch (RuntimeException e) {
                Spires.LOGGER.error("Cities of the land {} cannot be built as its file says", name, e);
            }
        }
        return new Dress("woodland", BARE.lands.get("woodland"), BARE.stones, Lands::has, seed);
    }
}
