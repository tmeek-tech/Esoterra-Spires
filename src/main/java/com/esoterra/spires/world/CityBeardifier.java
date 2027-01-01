package com.esoterra.spires.world;

import com.esoterra.spires.city.City;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;

/**
 * What a chunk's terrain gets from structures, with a city's ground in it: the land is drawn toward the level its streets were laid on, firmly
 * within the walls and less and less outside them, so the hills round a city run on into it without a seam. Rock over that level goes, hollows
 * close under it, and the caves farther down stay as they are. (A class of its own, so that nothing takes it for the game's and passes it over.)
 */
public final class CityBeardifier extends Beardifier {
    /** Rows under the ground that are made solid, and those over which that fades out. */
    private static final double SOUND = 9, FADE = 8;

    private final City city;
    private final int x0, z0;
    private final float[] target = new float[18 * 18], hold = new float[18 * 18];

    public CityBeardifier(ObjectListIterator<Rigid> pieces, ObjectListIterator<JigsawJunction> junctions, City city, ChunkPos chunk) {
        super(pieces, junctions);
        this.city = city;
        this.x0 = chunk.getMinBlockX() - 1;
        this.z0 = chunk.getMinBlockZ() - 1;
        for (int i = 0; i < 18; i++)
            for (int k = 0; k < 18; k++) {
                double h = city.hold(x0 + i, z0 + k);
                hold[i * 18 + k] = (float) h;
                target[i * 18 + k] = h <= 0 ? 0 : (float) city.land(x0 + i, z0 + k);
            }
    }

    @Override
    public double compute(DensityFunction.FunctionContext at) {
        double d = super.compute(at);
        int i = at.blockX() - x0, k = at.blockZ() - z0;
        if (i < 0 || k < 0 || i >= 18 || k >= 18) return d;
        double h = hold[i * 18 + k];
        if (h <= 0) return d;
        double up = at.blockY() - 0.5 - target[i * 18 + k], pull = 3 * h * h;
        if (up >= 0) return d - pull * Math.min(1, up / 2.5 + 0.05);
        double down = -up;
        return down >= SOUND + FADE ? d : d + pull * Math.min(1, down / 2.5) * Math.min(1, (SOUND + FADE - down) / FADE);
    }
}
