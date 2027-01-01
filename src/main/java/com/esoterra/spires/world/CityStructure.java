package com.esoterra.spires.world;

import com.esoterra.spires.city.City;
import com.esoterra.spires.city.Lot;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/** A city, or the part of one that one start answers for: squares of four chunks a side wherever it touches the land. */
public final class CityStructure extends Structure {
    public static final Codec<CityStructure> CODEC = simpleCodec(CityStructure::new);
    /** The side of a piece, in blocks. */
    private static final int SQUARE = 64;

    public CityStructure(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        Cities.World w = Cities.world(ctx.chunkGenerator(), ctx.seed());
        // somebody may ask with a generator of his own round the world's
        if (w == null) w = Cities.world(ctx.randomState());
        if (w == null) return Optional.empty();
        Cities.Cell cell = w.cell(ctx.chunkPos().x, ctx.chunkPos().z);
        if (cell.found == null) return Optional.empty();
        int sx = (ctx.chunkPos().x - 8) << 4, sz = (ctx.chunkPos().z - 8) << 4;
        City c = cell.city();
        BlockPos at = new BlockPos(cell.found.x(), (int) c.level(cell.found.x(), cell.found.z()) + 1, cell.found.z());
        return Optional.of(new GenerationStub(at, b -> {
            for (int i = 0; i < 4; i++)
                for (int k = 0; k < 4; k++) {
                    int x0 = sx + i * SQUARE, z0 = sz + k * SQUARE;
                    BoundingBox box = box(c, x0, z0, x0 + SQUARE - 1, z0 + SQUARE - 1);
                    if (box != null) b.addPiece(new CityPiece(box));
                }
        }));
    }

    /** The land was asked when the city was planned ({@link Cities}), all of it and not one block: a second answer could leave a city's place empty. */
    @Override
    public Optional<GenerationStub> findValidGenerationPoint(GenerationContext ctx) { return findGenerationPoint(ctx); }

    /** What a square of land holds of a city: from under its ground to its highest roof; null for nothing. */
    private static BoundingBox box(City c, int x0, int z0, int x1, int z1) {
        double lo = 1e9, hi = -1e9;
        boolean any = false;
        for (int x = x0; x <= x1; x += 9) for (int z = z0; z <= z1; z += 9) {
            if (c.hold(x, z) <= 0) continue;
            any = true;
            double y = c.level(x, z);
            lo = Math.min(lo, y);
            hi = Math.max(hi, y);
        }
        // the ruins outside the walls are left out: they belong to the land and its nights
        for (Lot l : c.lots) if (!l.outer() && l.touches(x0, z0, x1, z1)) {
            any = true;
            lo = Math.min(lo, l.y - 8);
            hi = Math.max(hi, l.y + 150);
        }
        return any ? new BoundingBox(x0, (int) lo - 24, z0, x1, (int) hi + 32, z1) : null;
    }

    @Override
    public StructureType<?> type() { return SpiresStructures.CITY.get(); }
}
