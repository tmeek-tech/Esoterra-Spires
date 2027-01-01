package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import com.esoterra.spires.city.City;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.fml.ModList;

import javax.annotation.Nullable;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.BiFunction;
import java.util.function.DoubleBinaryOperator;

/**
 * What this mod and Esoterra: Depths tell each other, so that a city and the land round it meet without a seam. We tell where the cities stand and how deep
 * in sand: Depths' dunes, pools and benches then run out before the walls by themselves, and its red sand gathers round a city that is buried in it. It tells
 * which way its wind blows, and how far the thin layers of its sand reach over the top blocks of the land, which are laid only after everything has grown.
 * Found by name ({@code BuiltLand}, in Depths from 0.50.7 on), so that nothing here needs that mod.
 */
public final class DepthsLand {
    private DepthsLand() {}

    private static volatile MethodHandle wind, fine;

    /** To be called once, when all mods are there. */
    public static void meet() {
        if (!ModList.get().isLoaded("esoterra_depths")) return;
        DepthsCaves.meet();
        try {
            Class<?> land = Class.forName("com.explorationremix.world.structure.BuiltLand");
            MethodHandles.Lookup l = MethodHandles.publicLookup();
            MethodHandle w = l.findStatic(land, "wind", MethodType.methodType(double[].class, ServerLevel.class));
            BiFunction<ServerLevel, BoundingBox, DoubleBinaryOperator[]> who = DepthsLand::town;
            l.findStatic(land, "tell", MethodType.methodType(void.class, ResourceLocation.class, BiFunction.class)).invoke(new ResourceLocation(Spires.MOD_ID, "city"), who);
            wind = w;
            // from 0.50.8 on
            fine = l.findStatic(land, "fine", MethodType.methodType(double.class, int.class, int.class));
        } catch (Throwable e) {
            Spires.LOGGER.info("This Esoterra: Depths {}: {}", met() ? "has no thin layers of sand in its deserts, only its cities do" : "does not know about cities, so its dunes and its bare rock stop some way before their walls",
                    e.toString());
        }
    }

    /** Whether Depths knows of the cities and leaves them the room they need. */
    static boolean met() { return wind != null; }

    /** The way the wind blows over a level; null where nobody tells. */
    @Nullable
    static double[] wind(ServerLevel level) {
        if (wind == null) return null;
        try {
            return (double[]) wind.invokeExact(level);
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    /** How far thin sand of the land's own will reach over the top block of a column in the chunk this thread makes, in blocks: 0 to 1. */
    static double fine(int x, int z) {
        if (fine == null) return 0;
        try {
            return (double) fine.invokeExact(x, z);
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * The city that reaches into a box of columns: how far a column lies outside it, the top block of the land itself there, and how deep sand lies in it, as
     * a share of what does so in the deep desert.
     */
    @Nullable
    private static DoubleBinaryOperator[] town(ServerLevel level, BoundingBox box) {
        Cities.World w = Cities.world(level);
        if (w == null || !level.structureManager().shouldGenerateStructures()) return null;
        Cities.Cell cell = w.near((box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2, Math.max(box.getXSpan(), box.getZSpan()) / 2 + 1);
        if (cell == null) return null;
        City c = cell.city();
        return new DoubleBinaryOperator[]{(x, z) -> c.outside(x + 0.5, z + 0.5), (x, z) -> Math.floor(c.land((int) x, (int) z) + 0.5), (x, z) -> c.veil.sand};
    }
}
