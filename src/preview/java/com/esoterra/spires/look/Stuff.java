package com.esoterra.spires.look;

import com.esoterra.spires.city.Dress;
import com.google.gson.Gson;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Reads the lands and the stones from the mod's own files, and finds out which blocks there are from the unpacked assets LOOK_ASSETS names. */
public final class Stuff {
    private Stuff() {}

    private static final Path DATA = Path.of("src/main/resources/data/esoterra_spires/esoterra_spires");

    private static Map<String, Map<String, ?>> all(String folder) throws IOException {
        Map<String, Map<String, ?>> m = new HashMap<>();
        try (DirectoryStream<Path> d = Files.newDirectoryStream(DATA.resolve(folder), "*.json")) {
            for (Path p : d) m.put(p.getFileName().toString().replace(".json", ""), new Gson().fromJson(Files.readString(p), Map.class));
        }
        return m;
    }

    private static final Map<String, Boolean> THERE = new HashMap<>();

    public static boolean has(String block) {
        return THERE.computeIfAbsent(block, b -> {
            String[] q = b.split(":");
            for (String r : System.getenv("LOOK_ASSETS").split(":")) if (Files.exists(Path.of(r, q[0], "blockstates", q[1] + ".json"))) return true;
            return false;
        });
    }

    public static Dress dress(String land, long seed) throws IOException { return new Dress(land, all("lands").get(land), all("stones"), Stuff::has, seed); }

    /** The land a biome's cities are dressed for, about as the game's tags have it. */
    public static String land(String b) {
        if (b.contains("badlands") || b.contains("monolith") || b.contains("red_")) return "badlands";
        if (b.contains("desert") || b.contains("dune") || b.contains("oasis") || b.contains("salt")) return "desert";
        if (b.contains("savanna") || b.contains("scrub")) return "savanna";
        if (b.contains("jungle")) return "jungle";
        if (b.contains("cherry")) return "cherry";
        if (b.contains("swamp") || b.contains("fen") || b.contains("marsh")) return "wetland";
        if (b.contains("snow") || b.contains("ice") || b.contains("tundra") || b.contains("frost") || b.contains("taiga") || b.contains("moor") || b.contains("grove")) return "cold";
        return "woodland";
    }
}
