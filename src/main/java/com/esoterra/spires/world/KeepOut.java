package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import com.esoterra.spires.city.City;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.BambooFeature;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.VegetationPatchConfiguration;
import net.minecraft.world.level.levelgen.feature.foliageplacers.BushFoliagePlacer;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the wild may not do inside a city while the world is made. Grass, flowers, ferns, mushrooms and fallen leaves come up in the streets as they do
 * anywhere in that land, beside those that the city has there itself, and its trees take root in the courts, in the squares and in the middle of a lane here
 * and there. Its boulders, lakes and landslips stay outside the walls, and so do villages and other people's ruins. Farther out, among what is left of the
 * older wall and of the people who lived there, the wild has its way but for the stones themselves: no tree comes up through them and no boulder lies on
 * them. What lies deep in the ground is no business of the city's.
 */
public final class KeepOut {
    private KeepOut() {}

    private enum Rule {
        /** Comes up anywhere. */
        FREE,
        /** Kept out of the city's ground, by where it would stand. */
        BY_PLACE,
        /** Works a whole chunk's ground at once, or is too big to tell where it ends: kept out of every chunk of a city, and of those with ruins outside it. */
        BY_CHUNK,
        /** Dresses the mouths of caves, chunk by chunk: kept out of a city, and let be outside it, where half a mouth would look worse than a stone under moss. */
        MOUTH,
        /** Depths lays the ground of its lands so, and leaves a city its room by itself, if it knows of cities ({@link DepthsLand}). */
        GROUND,
        /** The land's own trees, bushes and bamboo: they come up where there is room and light. */
        TREE
    }

    /** How far under the city's ground its rule ends. */
    private static final int DEEP = 14;
    private static final Set<String> SMALL = Set.of("random_patch", "flower", "no_bonemeal_flower", "simple_block", "block_column", "multiface_growth", "vines", "seagrass", "kelp", "sea_pickle",
            "freeze_top_layer", "random_selector", "simple_random_selector", "random_boolean_selector", "ore", "scattered_ore", "no_op", "geode");
    /** Of Depths' features that shape the ground, those that keep to the columns of their own chunk. */
    private static final Set<String> DEPTHS_GROUND = Set.of("steep_ground", "cold_ground", "dry_ground", "karst_pavement", "coast_ground", "water_ground", "wet_land", "fern_gullies", "veridium_crags",
            "land_blend", "marsh_edge", "blown_sand", "fine_sand");
    /** And those that set something down on it or cut into it. */
    private static final Set<String> DEPTHS_LARGE = Set.of("boulder", "fallen_log", "mountain_rock", "mountain_pool", "dead_wood", "calcite_terraces", "root_knoll", "waterhole", "giant_mushroom"),
            DEPTHS_MOUTHS = Set.of("cave_rim_plants", "swamp_pools", "cave_rims", "cliff_caves");
    private static final Map<Feature<?>, Rule> RULES = new ConcurrentHashMap<>();

    private static Rule rule(Feature<?> f) {
        return RULES.computeIfAbsent(f, k -> {
            ResourceLocation id = BuiltInRegistries.FEATURE.getKey(k);
            if (id == null) return Rule.BY_PLACE;
            String name = id.getPath();
            if (id.getNamespace().equals(Spires.MOD_ID)) return Rule.FREE;
            if (k instanceof TreeFeature || k instanceof BambooFeature || name.equals("tree")) return Rule.TREE;
            if (id.getNamespace().equals("minecraft") && SMALL.contains(name)) return Rule.FREE;
            if (id.getNamespace().equals("esoterra_depths")) return DEPTHS_GROUND.contains(name) ? Rule.GROUND : DEPTHS_LARGE.contains(name) ? Rule.BY_CHUNK : DEPTHS_MOUTHS.contains(name) ? Rule.MOUTH : Rule.FREE;
            return Rule.BY_PLACE;
        });
    }

    /** Whether a feature is kept out of the place it was about to be set down in. */
    public static boolean feature(WorldGenLevel level, ChunkGenerator generator, ConfiguredFeature<?, ?> f, BlockPos at) {
        // saplings and bone meal in a finished world are the players' own
        if (!(level instanceof WorldGenRegion) || Builder.PLANTING.get()) return false;
        // nothing that starts in one of the cities below, or close outside: it might reach into a part of one that is built already. Within its own chunk ore may
        if (DeepCities.holds(level, generator, at, 14)) {
            ResourceLocation id = BuiltInRegistries.FEATURE.getKey(f.feature());
            return id == null || !id.getPath().contains("ore");
        }
        Rule rule = rule(f.feature());
        if (rule == Rule.FREE || rule == Rule.GROUND && DepthsLand.met()) return false;
        // beds of plants that only take earth and sand, such as dune grass, leave the city's stones alone
        if (f.config() instanceof VegetationPatchConfiguration v && !Blocks.STONE.defaultBlockState().is(v.replaceable)) return false;
        Cities.World w = Cities.world(generator, level.getSeed());
        if (w == null || !level.getLevel().structureManager().shouldGenerateStructures()) return false;
        int x = at.getX(), z = at.getZ();
        Cities.Cell c = w.near(x, z, Cities.REACH);
        if (c == null) return false;
        City city = c.city();
        if (rule == Rule.BY_CHUNK || rule == Rule.MOUTH || rule == Rule.GROUND) {
            int x0 = x & ~15, z0 = z & ~15;
            return city.outside(x0 + 8, z0 + 8) < 22 || rule == Rule.BY_CHUNK && at.getY() > city.land(x, z) - DEEP && city.ruined(x0 - 5, z0 - 5, x0 + 20, z0 + 20);
        }
        boolean low = f.config() instanceof TreeConfiguration t && t.foliagePlacer instanceof BushFoliagePlacer;
        if (city.outside(x, z) >= 9) {
            // among the ruins out there it is only the stones it must not come up through, and the old roads are kept open
            int by = low ? 1 : rule == Rule.TREE ? 2 : 6;
            return at.getY() > city.land(x, z) - DEEP && (city.ruined(x - by, z - by, x + by, z + by) || rule == Rule.TREE && city.road(x, z));
        }
        double over = at.getY() - city.level(x, z);
        if (over <= -DEEP) return false;
        // no tree on a roof, and the sand may lie deep in a street
        return rule != Rule.TREE || over > 16 || !city.roots(x, z, low);
    }

    /** Whether another structure is kept from starting in a chunk, a city being there. */
    public static boolean structure(Holder<Structure> structure, ChunkGenerator generator, long seed, ChunkPos chunk) {
        Structure s = structure.value();
        if (s instanceof CityStructure) return false;
        String id = structure.unwrapKey().map(k -> k.location().getPath()).orElse("");
        if (s.step() != GenerationStep.Decoration.SURFACE_STRUCTURES && !id.contains("mesa") && !id.contains("trail_ruins") && !id.contains("ruin")) return false;
        Cities.World w = Cities.world(generator, seed);
        if (w == null) return false;
        // the houses of a village stand as far as eighty blocks from where it starts, and the ruins as far from the walls; those whose people shoot at
        // whoever comes by are kept out of sight
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ(), far = id.contains("outpost") || id.contains("mansion") ? 260 : 170;
        Cities.Cell c = w.near(x, z, far + 10);
        return c != null && c.city().outside(x, z) < far;
    }
}
