package com.esoterra.spires.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.WeightedPlacedFeature;
import net.minecraft.world.level.levelgen.feature.configurations.RandomBooleanFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.RandomFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleRandomFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What grows in a biome: its trees, and which plants there are at all. Read from the list of features the biome itself is grown from, whichever mods wrote
 * that, so a city never holds a plant that does not grow round it.
 */
final class Growth {
    /**
     * A kind of tree.
     *
     * @param log    its trunk
     * @param wood   the same with bark on every side
     * @param weight how common it is there beside the others
     * @param tall   how tall it may get
     * @param bands  which of the land's height bands it keeps to, a bit for each
     */
    record Tree(ConfiguredFeature<?, ?> feature, BlockState log, BlockState wood, BlockState leaves, double weight, int tall, int bands) {
        boolean like(Tree o) { return log.getBlock() == o.log.getBlock() && leaves.getBlock() == o.leaves.getBlock(); }

        boolean at(int band) { return (bands >> band & 1) != 0; }
    }

    /** Depths' height bands, by their names, and how high over the sea each gives way to the next where it is neither hot nor cold. */
    private static final List<String> BANDS = List.of("lowland", "foothills", "montane", "alpine", "snow");
    private static final int[] EDGES = {40, 80, 130, 175};
    private static final int EVERYWHERE = 31;

    /** The band of land that lies so many blocks over the sea. */
    static int band(int above) {
        int b = 0;
        while (b < EDGES.length && above >= EDGES[b]) b++;
        return b;
    }

    /** Everything it knows, by the biome; and trees that were asked about by themselves. */
    private static final Map<Biome, Growth> KNOWN = new ConcurrentHashMap<>();
    private static final Map<ConfiguredFeature<?, ?>, Optional<Tree>> TREES = new ConcurrentHashMap<>();

    private final List<Tree> trees = new ArrayList<>();
    private final Set<String> plants = new HashSet<>();

    private Growth() {}

    static Growth of(Holder<Biome> biome, RegistryAccess all) {
        return KNOWN.computeIfAbsent(biome.value(), b -> {
            Growth g = new Growth();
            Reader r = new Reader(all, g);
            List<HolderSet<PlacedFeature>> steps = b.getGenerationSettings().features();
            for (int i = GenerationStep.Decoration.VEGETAL_DECORATION.ordinal(); i < steps.size(); i++) for (Holder<PlacedFeature> f : steps.get(i)) r.placed(f.value(), 1, EVERYWHERE, 0);
            return g;
        });
    }

    static void forget() {
        KNOWN.clear();
        TREES.clear();
    }

    /** Whether a plant grows there, by its block's name. */
    boolean has(String block) { return plants.contains(block); }

    private volatile List<BlockState> flowers;

    /** One of the small flowers that grow there; null where none do. */
    @Nullable
    BlockState flower(double u) {
        List<BlockState> l = flowers;
        if (l == null) flowers = l = plants.stream().sorted().map(s -> BuiltInRegistries.BLOCK.get(new ResourceLocation(s)).defaultBlockState()).filter(s -> s.is(BlockTags.SMALL_FLOWERS)).toList();
        return l.isEmpty() ? null : l.get((int) (u * l.size()));
    }

    /** For {@link DevLand}. */
    @Override
    public String toString() {
        StringBuilder b = new StringBuilder("trees");
        for (Tree t : trees) b.append(String.format(" %s/%s %.2f (%d tall, bands %d)", BuiltInRegistries.BLOCK.getKey(t.log.getBlock()).getPath(), BuiltInRegistries.BLOCK.getKey(t.leaves.getBlock()).getPath(), t.weight, t.tall, t.bands));
        b.append("; climbs");
        for (String s : plants) if (s.contains("vine") || s.contains("ivy") || s.contains("moss") || s.contains("lily") || s.contains("roots") && !s.contains("mangrove")) b.append(' ').append(s.substring(s.indexOf(':') + 1));
        b.append("; tufts");
        for (String s : plants) if (s.contains("grass") || s.contains("fern") || s.contains("weeds") || s.contains("bush")) b.append(' ').append(s.substring(s.indexOf(':') + 1));
        b.append("; flowers");
        flower(0);
        for (BlockState s : flowers) b.append(' ').append(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath());
        return b.toString();
    }

    /** One of its trees in a height band, the common ones more often; null where none grow. */
    @Nullable
    Tree tree(double u, int band) { return pick(trees.stream().filter(t -> t.at(band)).toList(), u); }

    /**
     * The tree people would have planted along a street there: a kind they were fond of if the land grows it, or else one of its own that does not get too
     * big; null for a land without trees.
     */
    @Nullable
    Tree planted(List<ConfiguredFeature<?, ?>> fond, RegistryAccess all, double u, int band) {
        List<Tree> here = trees.stream().filter(t -> t.at(band)).toList();
        for (ConfiguredFeature<?, ?> f : fond) {
            Tree t = TREES.computeIfAbsent(f, k -> {
                Growth g = new Growth();
                new Reader(all, g).configured(k, 1, EVERYWHERE, 0);
                return g.trees.stream().findFirst();
            }).orElse(null);
            if (t != null) for (Tree o : here) if (o.like(t)) return t;
        }
        List<Tree> low = here.stream().filter(t -> t.tall <= 16).toList();
        return pick(low.isEmpty() ? here : low, u);
    }

    @Nullable
    private static Tree pick(List<Tree> l, double u) {
        double all = 0;
        for (Tree t : l) all += t.weight;
        double v = u * all;
        for (Tree t : l) if ((v -= t.weight) < 0) return t;
        return l.isEmpty() ? null : l.get(l.size() - 1);
    }

    private static final class Reader {
        /** Where a tree only stands by a river, at the brink of a gorge or alone in miles of land: no sign that it would stand in a street. */
        private static final Set<String> SPECIAL = Set.of("near_water", "near_land", "gully", "landmark", "edge_depth");
        /** What only looks for places in caves. */
        private static final Set<String> CAVES = Set.of("environment_scan", "layer_range", "planned_upper", "rift_band", "rootvaults_look", "count_on_every_layer");
        /** The kinds of feature that set down the plants they name, and nothing but plants. */
        private static final Set<String> PLANTS = Set.of("tree", "flower", "no_bonemeal_flower", "simple_block", "block_column", "multiface_growth", "vines", "vegetation_patch", "waterlogged_vegetation_patch");
        private final RegistryOps<JsonElement> ops;
        private final Growth to;

        Reader(RegistryAccess all, Growth to) {
            this.ops = RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, all);
            this.to = to;
        }

        /** @param bands which height bands it grows in; 0 for one whose trees do not count */
        void placed(PlacedFeature f, double weight, int bands, int deep) {
            for (PlacementModifier m : f.placement()) {
                JsonElement e = json(PlacementModifier.CODEC, m);
                if (e == null || !e.isJsonObject()) continue;
                JsonObject o = e.getAsJsonObject();
                String type = path(o.get("type"));
                if (CAVES.contains(type) || type.equals("height_range") && under(o)) return;
                if (SPECIAL.contains(type)) bands = 0;
                else if (type.equals("height_band")) {
                    int some = 0;
                    for (JsonElement b : o.getAsJsonArray("bands")) some |= 1 << Math.max(0, BANDS.indexOf(b.getAsString()));
                    bands &= some;
                } else if (type.equals("count")) weight *= mean(o.get("count"));
                else if (type.equals("rarity_filter")) weight /= Math.max(1, o.get("chance").getAsDouble());
            }
            configured(f.feature().value(), weight, bands, deep);
        }

        /** Whether a range of heights ends below the sea. */
        private static boolean under(JsonObject o) {
            return o.get("height") instanceof JsonObject h && h.get("max_inclusive") instanceof JsonObject m && (m.has("above_bottom") || m.has("absolute") && m.get("absolute").getAsInt() < 60);
        }

        void configured(ConfiguredFeature<?, ?> f, double weight, int bands, int deep) {
            if (deep > 8) return;
            Object c = f.config();
            if (c instanceof RandomFeatureConfiguration r) {
                double left = 1;
                for (WeightedPlacedFeature w : r.features) {
                    placed(w.feature.value(), weight * left * w.chance, bands, deep + 1);
                    left *= 1 - w.chance;
                }
                placed(r.defaultFeature.value(), weight * left, bands, deep + 1);
            } else if (c instanceof SimpleRandomFeatureConfiguration r) {
                for (Holder<PlacedFeature> h : r.features) placed(h.value(), weight / r.features.size(), bands, deep + 1);
            } else if (c instanceof RandomBooleanFeatureConfiguration r) {
                placed(r.featureTrue.value(), weight / 2, bands, deep + 1);
                placed(r.featureFalse.value(), weight / 2, bands, deep + 1);
            } else if (c instanceof RandomPatchConfiguration r) placed(r.feature().value(), weight, bands, deep + 1);
            else {
                ResourceLocation id = BuiltInRegistries.FEATURE.getKey(f.feature());
                if (id == null || !PLANTS.contains(id.getPath()) && !(c instanceof TreeConfiguration)) return;
                JsonElement e = json(ConfiguredFeature.DIRECT_CODEC, f);
                if (e == null || !e.isJsonObject()) return;
                names(e);
                if (bands != 0 && e.getAsJsonObject().get("config") instanceof JsonObject o) tree(f, o, weight, bands);
            }
        }

        /** Takes a feature for a tree if it has a trunk and leaves, as the game's and Depths' trees do, and is no bush. */
        private void tree(ConfiguredFeature<?, ?> f, JsonObject o, double weight, int bands) {
            BlockState log = state(o.has("trunk") ? o.get("trunk") : o.get("trunk_provider")), leaves = state(o.has("leaves") ? o.get("leaves") : o.get("foliage_provider"));
            if (log == null || leaves == null || leaves.isAir() || log.isAir() || weight <= 0) return;
            int tall = 8;
            if (o.has("height")) tall = most(o.get("height"));
            else if (o.get("trunk_placer") instanceof JsonObject t && t.has("base_height"))
                tall = t.get("base_height").getAsInt() + (t.has("height_rand_a") ? t.get("height_rand_a").getAsInt() : 0) + (t.has("height_rand_b") ? t.get("height_rand_b").getAsInt() : 0);
            if (tall < 4) return;
            if (leaves.hasProperty(BlockStateProperties.PERSISTENT)) leaves = leaves.setValue(BlockStateProperties.PERSISTENT, true);
            to.trees.add(new Tree(f, log, bark(log), leaves, weight, tall, bands));
        }

        /** The block of a trunk with bark on every side, if there is one. */
        private static BlockState bark(BlockState log) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(log.getBlock());
            String p = id.getPath(), b = p.endsWith("_log") ? p.substring(0, p.length() - 3) + "wood" : p.endsWith("_stem") ? p.substring(0, p.length() - 4) + "hyphae" : null;
            ResourceLocation w = b == null ? null : new ResourceLocation(id.getNamespace(), b);
            return w != null && BuiltInRegistries.BLOCK.containsKey(w) ? BuiltInRegistries.BLOCK.get(w).defaultBlockState() : log;
        }

        /** Every block a feature's file speaks of, and vines where they come by another name. */
        private void names(JsonElement e) {
            if (e.isJsonObject()) for (Map.Entry<String, JsonElement> m : e.getAsJsonObject().entrySet()) names(m.getValue());
            else if (e.isJsonArray()) for (JsonElement m : e.getAsJsonArray()) names(m);
            else if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
                String s = e.getAsString();
                if (s.equals("minecraft:vines") || s.equals("minecraft:leave_vine") || s.equals("minecraft:trunk_vine")) to.plants.add("minecraft:vine");
                ResourceLocation id = s.indexOf(':') < 0 ? null : ResourceLocation.tryParse(s);
                if (id != null && BuiltInRegistries.BLOCK.containsKey(id)) to.plants.add(s);
            }
        }

        @Nullable
        private <T> JsonElement json(Codec<T> codec, T of) {
            try {
                return codec.encodeStart(ops, of).result().orElse(null);
            } catch (RuntimeException e) {
                return null;
            }
        }

        @Nullable
        private BlockState state(@Nullable JsonElement provider) {
            if (provider == null) return null;
            return BlockStateProvider.CODEC.parse(ops, provider).result().map(p -> p.getState(RandomSource.create(1), BlockPos.ZERO)).orElse(null);
        }

        private static String path(@Nullable JsonElement type) {
            String s = type == null ? "" : type.getAsString();
            return s.substring(s.indexOf(':') + 1);
        }

        private double mean(JsonElement e) { return IntProvider.CODEC.parse(ops, e).result().map(p -> (p.getMinValue() + p.getMaxValue()) / 2.0).orElse(1.0); }

        private int most(JsonElement e) { return IntProvider.CODEC.parse(ops, e).result().map(IntProvider::getMaxValue).orElse(8); }
    }
}
