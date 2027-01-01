package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import com.esoterra.spires.city.Deep;
import com.esoterra.spires.city.Rand;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.fml.ModList;

import javax.annotation.Nullable;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

/**
 * The layers Esoterra: Depths makes under the pack's old floor, as far as the cities down there have to know them. Found by name, so that nothing here needs
 * that mod: without it there are no such layers, no city in the Deep Gardens, and the game's ancient cities stay as they are.
 */
final class DepthsCaves {
    private DepthsCaves() {}

    private static volatile MethodHandle installed, deep, terrain, density, fine;
    private static Class<?> land;
    private static boolean told;

    /** To be called once, when all mods are there. */
    static void meet() {
        if (!ModList.get().isLoaded("esoterra_depths")) return;
        try {
            Class<?> world = Class.forName("com.explorationremix.world.DeepWorld");
            land = Class.forName("com.explorationremix.world.terrain.Terrain");
            MethodHandles.Lookup l = MethodHandles.publicLookup();
            MethodHandle i = l.findStatic(world, "installed", MethodType.methodType(boolean.class));
            deep = l.findStatic(world, "isDeepGenerator", MethodType.methodType(boolean.class, Object.class));
            terrain = l.findStatic(world, "terrain", MethodType.methodType(land)).asType(MethodType.methodType(Object.class));
            density = l.findVirtual(land, "density", MethodType.methodType(double.class, int.class, int.class, int.class)).asType(MethodType.methodType(double.class, Object.class, int.class, int.class, int.class));
            fine = l.findVirtual(land, "fine", MethodType.methodType(double.class, int.class, int.class, int.class, double.class)).asType(MethodType.methodType(double.class, Object.class, int.class, int.class, int.class, double.class));
            installed = i;
        } catch (Throwable e) {
            Spires.LOGGER.warn("This Esoterra: Depths makes its deep layers in a way this version does not know, so no cities are built in them: {}", e.toString());
        }
    }

    /** Whether a generator makes those layers. */
    static boolean under(ChunkGenerator generator) {
        if (installed == null) return false;
        try {
            return (boolean) installed.invokeExact() && (boolean) deep.invokeExact((Object) generator);
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    /** Where there is rock in them; null where there are none. */
    @Nullable
    static Deep.Hollow hollow(ChunkGenerator generator) {
        if (!under(generator)) return null;
        try {
            Object land = (Object) terrain.invokeExact();
            return (x, y, z) -> {
                try {
                    return (double) fine.invokeExact(land, x, y, z, (double) density.invokeExact(land, x, y, z)) > 0;
                } catch (Throwable e) {
                    throw new IllegalStateException(e);
                }
            };
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    // what is asked once for each city, and not for every block: by reflection

    private static Object get(Object of, String field) throws ReflectiveOperationException { return of.getClass().getField(field).get(of); }

    private static int gardens() throws ReflectiveOperationException { return land.getField("GARDENS").getInt(null); }

    /** The Deep Gardens' lowest row, or null if there are none. */
    @Nullable
    static Integer floor(ChunkGenerator generator) {
        if (!under(generator)) return null;
        try {
            Object t = (Object) terrain.invokeExact();
            if (get(t, "gardens") == null) return null;
            Object shape = get(t, "shape");
            Method bottom = shape.getClass().getMethod("bottom", int.class);
            bottom.setAccessible(true);
            return (Integer) bottom.invoke(shape, gardens());
        } catch (Throwable e) {
            tell("no cities are built in the Deep Gardens", e);
            return null;
        }
    }

    /**
     * The ways out of the Deep Gardens near a place, each its x and z: the shafts of the green vents that lead on down, and the landing of the way down to the next
     * layer. No city may lie on them.
     */
    static List<double[]> ways(int x, int z, int reach) {
        List<double[]> l = new ArrayList<>();
        try {
            Object t = (Object) terrain.invokeExact(), field = get(t, "gardens"), plans = get(t, "plans");
            for (Object v : (List<?>) field.getClass().getMethod("limeVents", double.class, double.class, double.class, double.class).invoke(field, (double) x - reach, (double) z - reach, (double) x + reach, (double) z + reach)) l.add((double[]) v);
            Method gate = plans.getClass().getMethod("gate", int.class, int.class, int.class), cell = plans.getClass().getMethod("cellOf", double.class);
            int cx = (Integer) cell.invoke(plans, (double) x), cz = (Integer) cell.invoke(plans, (double) z);
            for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) {
                Object g = gate.invoke(plans, gardens() + 2, cx + i, cz + k);
                l.add(new double[]{(Double) get(g, "ux"), (Double) get(g, "uz")});
            }
        } catch (Throwable e) {
            tell("cities in the Deep Gardens may lie on the ways down", e);
        }
        return l;
    }

    /**
     * Sets the chimney spider of a den down in the mouth of its vent, as that mod does with those of its own vents: it reads from the blocks where it sits and by
     * which side it goes down and comes back. {@code plan} is the city as it will be, for the chunks round this one may not be built yet.
     */
    static void settle(WorldGenLevel level, Deep.Den d, long seed, BlockGetter plan) {
        try {
            String at = "com.explorationremix.creature.";
            Class<?> vents = Class.forName(at + "LurkerVents"), home = Class.forName(at + "LurkerVents$Home"), solid = Class.forName(at + "LurkerVents$Solid"), readable = Class.forName(at + "LurkerVents$Readable");
            Class<?> rock = Class.forName(at + "body.Terrain"), live = Class.forName("com.explorationremix.world.terrain.GardensField$LiveVent");
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            Object stands = Proxy.newProxyInstance(solid.getClassLoader(), new Class<?>[]{solid}, (o, m, q) -> !plan.getBlockState(p.set((Integer) q[0], (Integer) q[1], (Integer) q[2])).getCollisionShape(plan, p).isEmpty());
            Object all = Proxy.newProxyInstance(readable.getClassLoader(), new Class<?>[]{readable}, (o, m, q) -> true);
            Object vent = live.getConstructor(long.class, double.class, double.class, int.class, double.class, double.class, double.class, int.class, int.class, double[].class)
                    .newInstance(Rand.hash(seed, (int) d.x(), (int) d.z()), d.x(), d.z(), 0, (double) d.mouth(), d.flue(), d.flue() + 1.6, 1, d.colour(), new double[0]);
            Object h = vents.getMethod("find", solid, rock, live, int.class, readable, StringBuilder.class)
                    .invoke(null, stands, Class.forName(at + "body.LevelTerrain").getConstructor(BlockGetter.class).newInstance(plan), vent, 0, all, null);
            if (h == null || !(BuiltInRegistries.ENTITY_TYPE.get(new ResourceLocation("esoterra_depths", "chimney_lurker")).create(level.getLevel()) instanceof Mob e)) {
                Spires.LOGGER.debug("No chimney spider would live at {} {} {}", d.x(), d.mouth(), d.z());
                return;
            }
            e.getClass().getMethod("settleAt", home).invoke(e, h);
            e.finalizeSpawn(level, level.getCurrentDifficultyAt(e.blockPosition()), MobSpawnType.STRUCTURE, null, null);
            level.addFreshEntityWithPassengers(e);
        } catch (Throwable e) {
            tell("the dens in the Deep Gardens' cities stand empty", e);
        }
    }

    private static synchronized void tell(String what, Throwable e) {
        if (!told) Spires.LOGGER.warn("This Esoterra: Depths works in a way this version does not know, so {}: {}", what, (e instanceof InvocationTargetException && e.getCause() != null ? e.getCause() : e).toString());
        told = true;
    }
}
