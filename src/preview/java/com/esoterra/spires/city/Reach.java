package com.esoterra.spires.city;

import java.nio.file.Path;
import java.util.ArrayDeque;

/** Which streets cannot be walked to, and why. */
public final class Reach {
    public static void main(String[] a) throws Exception {
        LookPlan.Tile land = new LookPlan.Tile(Path.of(a[0]));
        for (int k = 0; k < 6; k++) {
            City c = null;
            for (Site s : Site.find(7 + k, land.x0 + 300, land.z0 + 300, 424, 150, 6, land)) if ((c = City.plan(7 + k, s.x, s.z, s.size, 0.6, Veil.GREEN, land)) != null) break;
            for (double step : new double[]{1.3, 99}) {
                int n = 2 * c.radius, all = 0, got = 0;
                boolean[][] seen = new boolean[n][n];
                ArrayDeque<int[]> open = new ArrayDeque<>();
                for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) if (City.trodden(c.use(c.cx - c.radius + x, c.cz - c.radius + z))) {
                    all++;
                    if (open.isEmpty() && c.use(c.cx - c.radius + x, c.cz - c.radius + z) == City.AVENUE) {
                        open.add(new int[]{x, z});
                        seen[x][z] = true;
                    }
                }
                while (!open.isEmpty()) {
                    int[] p = open.poll();
                    got++;
                    for (int q = 0; q < 4; q++) {
                        int x = p[0] + Part.DX[q], z = p[1] + Part.DZ[q], wx = c.cx - c.radius, wz = c.cz - c.radius;
                        if (x < 0 || z < 0 || x >= n || z >= n || seen[x][z] || !City.trodden(c.use(wx + x, wz + z)) && c.use(wx + x, wz + z) != City.STAIR && c.use(wx + x, wz + z) != City.TERRACE || Math.abs(c.level(wx + x, wz + z) - c.level(wx + p[0], wz + p[1])) > step) continue;
                        seen[x][z] = true;
                        open.add(new int[]{x, z});
                    }
                }
                StringBuilder b = new StringBuilder();
                int told = 0;
                for (int x = 0; x < n && told < 6; x += 5) for (int z = 0; z < n && told < 6; z += 5) if (City.trodden(c.use(c.cx - c.radius + x, c.cz - c.radius + z)) && !seen[x][z]) {
                    b.append(" (").append(x - c.radius).append(' ').append(z - c.radius).append(" use ").append(c.use(c.cx - c.radius + x, c.cz - c.radius + z)).append(')');
                    told++;
                    z += 40;
                }
                System.out.println("step " + step + ": " + got + " of " + all + b);
            }
        }
    }
}
