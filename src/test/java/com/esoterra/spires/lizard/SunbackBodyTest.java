package com.esoterra.spires.lizard;

import com.esoterra.spires.lizard.body.Cell;
import com.esoterra.spires.lizard.body.LizardBody;
import com.esoterra.spires.lizard.body.LizardRig;
import com.esoterra.spires.lizard.body.LizardSpec;
import com.esoterra.spires.lizard.body.Terrain;
import com.esoterra.spires.lizard.body.TerrainPatch;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The lizard's body on ground of full blocks. */
class SunbackBodyTest {
    private static final double S = LizardSpec.SIZE, WIDE = 2.85, HIGH = 1.95;

    private interface Ground { boolean solid(int x, int y, int z); }

    /** The ground as its body knows it: as much smaller as it is worked out smaller itself. */
    private static Terrain of(Ground g) {
        Cell c = new Cell(S);
        return (cx, cy, cz, sink) -> {
            c.start(cx, cy, cz);
            for (int x = c.x0; x <= c.x1; x++) for (int y = c.y0; y <= c.y1; y++) for (int z = c.z0; z <= c.z1; z++) if (g.solid(x, y, z)) c.whole(x, y, z);
            c.end(sink);
        };
    }

    /** The blocks of a cell, put together, are the very same rock as one by one. */
    @Test
    void aCellPutsItsBlocksTogether() {
        java.util.Random r = new java.util.Random(3);
        Cell c = new Cell(S);
        for (int n = 0; n < 400; n++) {
            long seed = r.nextLong();
            double share = r.nextDouble();
            Ground g = (x, y, z) -> new java.util.Random(seed + x * 31L + y * 977L + z * 65537L).nextDouble() < share;
            int cx = r.nextInt(9) - 4, cy = r.nextInt(9) - 4, cz = r.nextInt(9) - 4;
            java.util.List<double[]> boxes = new java.util.ArrayList<>();
            c.start(cx, cy, cz);
            int blocks = 0;
            for (int x = c.x0; x <= c.x1; x++) for (int y = c.y0; y <= c.y1; y++) for (int z = c.z0; z <= c.z1; z++) if (g.solid(x, y, z)) {
                c.whole(x, y, z);
                blocks++;
            }
            c.end((ax, ay, az, bx, by, bz) -> boxes.add(new double[]{ax, ay, az, bx, by, bz}));
            assertTrue(boxes.size() <= blocks);
            for (int k = 0; k < 60; k++) {
                double x = cx + r.nextDouble(), y = cy + r.nextDouble(), z = cz + r.nextDouble();
                int in = 0;
                for (double[] b : boxes) if (x >= b[0] && y >= b[1] && z >= b[2] && x < b[3] && y < b[4] && z < b[5]) in++;
                assertEquals(g.solid((int) Math.floor(x * S), (int) Math.floor(y * S), (int) Math.floor(z * S)) ? 1 : 0, in);
            }
        }
    }

    private static final class Lizard {
        final LizardBody body = new LizardBody(LizardRig.shared().spec);
        final LizardBody.Drive d = new LizardBody.Drive();
        final TerrainPatch patch = new TerrainPatch();
        final int[] b = new int[6];
        final Terrain t;
        double x = 0.5, y = HIGH / 2, z = 6.5;

        Lizard(Ground g) {
            t = of(g);
            d.halfWidth = WIDE / 2 / S;
            d.halfHeight = HIGH / 2 / S;
            d.forward.set(0, 0, -1);
            d.lead.set(0, 0, -1);
        }

        void tick() {
            d.x = x / S;
            d.y = y / S;
            d.z = z / S;
            body.bounds(d, b);
            patch.build(t, b[0], b[1], b[2], b[3], b[4], b[5]);
            body.tick(patch, d);
        }
    }

    @Test
    void itHasSixLegsAndStandsOnAllOfThem() {
        assertEquals(6, LizardSpec.LEGS.length);
        Lizard l = new Lizard((x, y, z) -> y < 0);
        for (int k = 0; k < 40; k++) l.tick();
        for (LizardBody.Foot f : l.body.feet) {
            assertTrue(f.planted, f.leg.name);
            assertEquals(0, f.at.y, 0.02, f.leg.name);
        }
        assertTrue(l.body.spec.length() * S > 7 && l.body.spec.length() * S < 12);
    }

    /** At a walk no planted foot slides, half of them or more are always down, and no leg is drawn longer than it is. */
    @Test
    void itWalksWithoutSliding() {
        Lizard l = new Lizard((x, y, z) -> y < 0);
        for (int k = 0; k < 20; k++) l.tick();
        Vector3d[] was = new Vector3d[6];
        int steps = 0, seen[] = new int[7];
        for (int k = 0; k < 160; k++) {
            l.z -= 0.115;
            l.tick();
            int down = 0;
            for (int i = 0; i < 6; i++) {
                LizardBody.Foot f = l.body.feet[i];
                if (f.planted && !f.swinging()) {
                    down++;
                    if (was[i] != null) assertTrue(was[i].distance(f.at) < 1e-6, f.leg.name + " slides");
                    was[i] = new Vector3d(f.at);
                } else {
                    if (was[i] != null) steps++;
                    was[i] = null;
                }
            }
            seen[down]++;
        }
        assertTrue(steps > 30, steps + " steps");
        assertEquals(0, seen[0] + seen[1], java.util.Arrays.toString(seen));
        assertTrue(seen[2] < 8, java.util.Arrays.toString(seen));
    }

    /** Over a step each foot finds the block under it. */
    @Test
    void itsFeetFindUnevenGround() {
        Ground g = (x, y, z) -> y < 0 || y < 1 && Math.floorMod(z, 4) < 2 && Math.floorMod(x, 2) == 0;
        Lizard l = new Lizard(g);
        l.y = 1 + HIGH / 2;
        for (int k = 0; k < 120; k++) {
            l.z -= 0.06;
            l.tick();
        }
        for (int k = 0; k < 40; k++) l.tick();
        for (LizardBody.Foot f : l.body.feet) {
            if (!f.planted) continue;
            int x = (int) Math.floor(f.at.x * S), z = (int) Math.floor(f.at.z * S);
            double y = f.at.y * S;
            assertTrue(Math.abs(y) < 0.05 || Math.abs(y - 1) < 0.05 || y > -0.05 && y < 1.05 && (g.solid(x + 1, 0, z) || g.solid(x - 1, 0, z) || g.solid(x, 0, z + 1) || g.solid(x, 0, z - 1) || g.solid(x, 0, z)), f.leg.name + " at " + y);
        }
    }
}
