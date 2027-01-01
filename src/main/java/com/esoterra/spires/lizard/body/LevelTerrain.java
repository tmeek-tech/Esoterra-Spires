package com.esoterra.spires.lizard.body;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The game's rock for a body, in the body's own measure: each block's collision boxes as the level has them (a slab half a block, a carpet a sliver, plants,
 * vines and water nothing), but shrunk by {@link LizardSpec#SIZE}, for the body is worked out at the size of the cave lizards it came from and drawn larger.
 * A cell of the body's world therefore holds pieces of several blocks; those of whole blocks that lie together are given as one box ({@link Cell}), or the
 * body would have ten times the faces to look at. Nothing is read from chunks that are not there.
 */
public final class LevelTerrain implements Terrain {
    private static final double SIZE = LizardSpec.SIZE;
    private final Level level;
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
    private final Cell cell = new Cell(SIZE);

    public LevelTerrain(Level level) { this.level = level; }

    @Override
    public void boxes(int cx, int cy, int cz, BoxSink sink) {
        cell.start(cx, cy, cz);
        for (int x = cell.x0; x <= cell.x1; x++) for (int z = cell.z0; z <= cell.z1; z++) {
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            BlockGetter here = level.getChunk(x >> 4, z >> 4);
            for (int y = cell.y0; y <= cell.y1; y++) {
                BlockState state = here.getBlockState(at.set(x, y, z));
                if (state.isAir()) continue;
                VoxelShape shape = state.getCollisionShape(level, at);
                if (shape.isEmpty()) continue;
                if (shape == Shapes.block()) cell.whole(x, y, z);
                else {
                    int bx = x, by = y, bz = z;
                    shape.forAllBoxes((ax, ay, az, ex, ey, ez) -> cell.put(bx + ax, by + ay, bz + az, bx + ex, by + ey, bz + ez, sink));
                }
            }
        }
        cell.end(sink);
    }
}
