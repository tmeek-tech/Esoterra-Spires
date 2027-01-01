package com.esoterra.spires.city;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.esoterra.spires.city.Part.*;

/**
 * The hand-drawn pieces the cities are put together from: windows, doors, arcades, cornices, fountains and stones, typed block by block in
 * {@code esoterra_spires/pieces/*.txt} (that folder's README names the letters). A piece of a wall is drawn as it is seen from the
 * street, one drawing for each layer of its depth; a piece that stands free is drawn from above, one drawing for each row of its height.
 */
public final class Pieces {
    private Pieces() {}

    /** Leaves what is there; takes it away. */
    static final int KEEP = 0, OPEN = -1;

    /** A piece of a wall: {@code at[layer][row from the foot][column from the left]}. */
    public record Face(String name, int w, int h, int[] layers, int[][][] at) {}

    private static final Map<String, Face> FACES = new HashMap<>();
    private static final Map<String, Vox> THINGS = new HashMap<>();
    private static final String[] FILES = {"windows", "doors", "arcades", "courses", "things", "deep"};

    static {
        for (String f : FILES) load(f);
    }

    public static Face face(String name) {
        Face f = FACES.get(name);
        if (f == null) throw new IllegalArgumentException("no wall piece " + name);
        return f;
    }

    /** A thing that stands free, its first drawing at row 1 (or as its head line says). */
    public static Vox thing(String name) {
        Vox v = THINGS.get(name);
        if (v == null) throw new IllegalArgumentException("no thing " + name);
        return v;
    }

    /** The code of a letter, on a wall that faces south: left is west, right is east, in is north. */
    static int letter(char c) {
        return switch (c) {
            case '.' -> KEEP;
            case ':' -> OPEN;
            case '#' -> of(WALL);
            case 'c' -> of(CORE);
            case 'T' -> of(TRIM);
            case 'B' -> of(BASE);
            case 'C' -> of(COLUMN, PILLAR, 0);
            case 'I' -> of(COLUMN, POST, 0);
            case 'i' -> of(TRIM, POST, 0);
            case 'O' -> of(ORN);
            case 'G' -> of(GLYPH);
            case '*' -> of(LAMP);
            case '@' -> worn(of(LAMP), CRACKED);
            case '%' -> of(TRACERY, PANE, 0);
            case '$' -> of(GLASS, PANE, 0);
            case 'F' -> of(FLOOR);
            case 'P' -> of(PAVE);
            case 'K' -> of(INLAY);
            case 'R' -> of(ROOF);
            case 'M' -> of(METAL);
            case 'm' -> of(METAL, POST, 0);
            case 'S' -> of(STATUE);
            case 's' -> of(STATUE, POST, 0);
            case 'W' -> of(WATER);
            case 'D' -> of(SOIL);
            case 'L' -> of(LILY, PLANT, 0);
            case '_' -> of(TRIM, SLAB);
            case '-' -> of(TRIM, SLAB_TOP);
            case ',' -> of(WALL, SLAB);
            case '\'' -> of(WALL, SLAB_TOP);
            case '=' -> of(BASE, SLAB);
            case '~' -> of(STATUE, SLAB);
            case '(' -> stair(TRIM, 2);
            case ')' -> stair(TRIM, 0);
            case '[' -> stairTop(TRIM, 2);
            case ']' -> stairTop(TRIM, 0);
            case '<' -> stair(WALL, 2);
            case '>' -> stair(WALL, 0);
            case '{' -> stairTop(WALL, 2);
            case '}' -> stairTop(WALL, 0);
            case '^' -> stair(TRIM, 3);
            case 'v' -> stairTop(TRIM, 3);
            case 'n' -> stair(WALL, 3);
            case 'u' -> stairTop(WALL, 3);
            case 'A' -> stair(BASE, 3);
            case 'V' -> stairTop(BASE, 3);
            case 'w' -> stair(TRIM, 1);
            case 'z' -> stairTop(TRIM, 1);
            // stone that slopes to one side, for things drawn from above: its high side east, south, west or north
            case '1' -> stair(BASE, 0);
            case '2' -> stair(BASE, 1);
            case '3' -> stair(BASE, 2);
            case '4' -> stair(BASE, 3);
            case '5' -> stairTop(TRIM, 0);
            case '6' -> stairTop(TRIM, 1);
            case '7' -> stairTop(TRIM, 2);
            case '8' -> stairTop(TRIM, 3);
            case 'e' -> stair(STATUE, 0);
            case 'f' -> stair(STATUE, 1);
            case 'g' -> stair(STATUE, 2);
            case 'h' -> stair(STATUE, 3);
            case 'l' -> Fix.LANTERN.of();
            case 'j' -> Fix.HUNG.of();
            case 'x' -> Fix.CHAIN.of();
            case 'k' -> Fix.CANDLES.of(1);
            case 'q' -> Fix.JAR.of(1);
            case 'y' -> Fix.FIRE.of();
            case 'E' -> Fix.EMBERS.of();
            default -> throw new IllegalArgumentException("no such letter: " + c);
        };
    }

    private static void load(String file) {
        String path = "/esoterra_spires/pieces/" + file + ".txt";
        try (InputStream in = Pieces.class.getResourceAsStream(path)) {
            if (in == null) throw new IOException("missing " + path);
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            String[] head = null;
            List<String> rows = new ArrayList<>();
            while ((line = r.readLine()) != null) {
                String t = line.strip();
                if (t.startsWith("//")) continue;
                if (t.startsWith("face ") || t.startsWith("thing ")) {
                    if (head != null) keep(path, head, rows);
                    head = t.split("\\s+");
                    rows = new ArrayList<>();
                } else if (!t.isEmpty()) rows.add(t);
            }
            if (head != null) keep(path, head, rows);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** {@code face name layers...}: rows top to bottom, layers side by side; {@code thing name first-row}: slices bottom to top, side by side. */
    private static void keep(String path, String[] head, List<String> rows) {
        String name = head[1];
        try {
            if (head[0].equals("face")) {
                int n = head.length - 2, h = rows.size();
                int[] layers = new int[n];
                for (int i = 0; i < n; i++) layers[i] = Integer.parseInt(head[2 + i]);
                int w = rows.get(0).split("\\s+")[0].length();
                int[][][] at = new int[n][h][w];
                for (int j = 0; j < h; j++) {
                    String[] p = rows.get(h - 1 - j).split("\\s+");
                    if (p.length != n) throw new IllegalArgumentException("row " + (h - j) + " has " + p.length + " layers, not " + n);
                    for (int l = 0; l < n; l++) {
                        if (p[l].length() != w) throw new IllegalArgumentException("row " + (h - j) + ": '" + p[l] + "' is not " + w + " wide");
                        for (int u = 0; u < w; u++) at[l][j][u] = letter(p[l].charAt(u));
                    }
                }
                FACES.put(name, new Face(name, w, h, layers, at));
            } else {
                // slices bottom to top, side by side, in as many bands of rows as they need, a line of dashes between bands
                int first = Integer.parseInt(head[2]);
                List<List<String[]>> bands = new ArrayList<>();
                bands.add(new ArrayList<>());
                for (String s : rows) {
                    if (s.startsWith("---")) bands.add(new ArrayList<>());
                    else bands.get(bands.size() - 1).add(s.split("\\s+"));
                }
                int d = bands.get(0).size(), w = bands.get(0).get(0)[0].length(), h = 0;
                for (List<String[]> b : bands) h += b.get(0).length;
                Vox v = new Vox(w, d, first, first + h - 1);
                int y = first;
                for (List<String[]> b : bands) {
                    if (b.size() != d) throw new IllegalArgumentException("a band of " + b.size() + " rows, not " + d);
                    for (int z = 0; z < d; z++)
                        for (int k = 0; k < b.get(0).length; k++) {
                            String s = b.get(z)[k];
                            if (s.length() != w) throw new IllegalArgumentException("'" + s + "' is not " + w + " wide");
                            for (int x = 0; x < w; x++) {
                                int c = letter(s.charAt(x));
                                v.set(x, y + k, z, c == OPEN ? of(VOID) : c);
                            }
                        }
                    y += b.get(0).length;
                }
                THINGS.put(name, v);
            }
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(path + ", " + name + ": " + e.getMessage(), e);
        }
    }
}
