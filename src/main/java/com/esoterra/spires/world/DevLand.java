package com.esoterra.spires.world;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Writes a stretch of the land to a file, for the offline look (src/preview). */
public final class DevLand {
    private DevLand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("spires").requires(s -> s.hasPermission(2)).then(Commands.literal("cities").executes(c -> cities(c.getSource(), 1))
                .then(Commands.argument("cells", IntegerArgumentType.integer(0, 12)).executes(c -> cities(c.getSource(), IntegerArgumentType.getInteger(c, "cells")))))
                .then(Commands.literal("dev").then(Commands.literal("grows").executes(c -> grows(c.getSource()))).then(Commands.literal("ruins")
                .then(Commands.argument("x", IntegerArgumentType.integer()).then(Commands.argument("z", IntegerArgumentType.integer())
                        .then(Commands.argument("file", StringArgumentType.word()).executes(c -> ruins(c.getSource(), IntegerArgumentType.getInteger(c, "x"),
                                IntegerArgumentType.getInteger(c, "z"), StringArgumentType.getString(c, "file"))))))).then(Commands.literal("land")
                .then(Commands.argument("x", IntegerArgumentType.integer()).then(Commands.argument("z", IntegerArgumentType.integer())
                        .then(Commands.argument("size", IntegerArgumentType.integer(1)).then(Commands.argument("step", IntegerArgumentType.integer(1))
                                .then(Commands.argument("file", StringArgumentType.word()).executes(c -> dump(c.getSource(), IntegerArgumentType.getInteger(c, "x"),
                                        IntegerArgumentType.getInteger(c, "z"), IntegerArgumentType.getInteger(c, "size"), IntegerArgumentType.getInteger(c, "step"),
                                        StringArgumentType.getString(c, "file")))))))))));
    }

    /** Tells the cities round here, the nearest first. */
    private static int cities(CommandSourceStack src, int cells) {
        ServerLevel l = src.getLevel();
        Cities.World w = Cities.world(l);
        if (w == null) {
            src.sendFailure(Component.translatable("commands.esoterra_spires.cities.none"));
            return 0;
        }
        int x = (int) src.getPosition().x, z = (int) src.getPosition().z, s = w.placement().spacing(), n = 0;
        java.util.List<Cities.Cell> found = new java.util.ArrayList<>();
        long t = System.nanoTime();
        for (int i = -cells; i <= cells; i++) for (int k = -cells; k <= cells; k++) {
            Cities.Cell c = w.cell((x >> 4) + i * s, (z >> 4) + k * s);
            if (c.found != null) found.add(c);
        }
        double ms = (System.nanoTime() - t) / 1e6;
        found.sort(java.util.Comparator.comparingDouble(c -> Math.hypot(c.found.x() - x, c.found.z() - z)));
        for (Cities.Cell c : found) {
            String biome = w.lay().biome(c.found.x(), c.found.z()).unwrapKey().map(k -> k.location().toString()).orElse("?");
            src.sendSuccess(() -> Component.translatable("commands.esoterra_spires.cities.one", c.found.x(), c.middle().getY(), c.found.z(), 2 * c.found.radius(), biome, c.palette().dress.stones()), false);
        }
        src.sendSuccess(() -> Component.translatable("commands.esoterra_spires.cities.all", found.size(), (2 * cells + 1) * (2 * cells + 1), String.format("%.0f", ms)), false);
        return found.size();
    }

    /** Writes down what the cities would grow in every biome of this world, into {@code grows.txt} beside the server. */
    private static int grows(CommandSourceStack src) {
        ServerLevel l = src.getLevel();
        java.util.List<String> all = new java.util.ArrayList<>();
        for (Holder<Biome> b : l.getChunkSource().getGenerator().getBiomeSource().possibleBiomes()) {
            Growth g = Growth.of(b, l.registryAccess());
            double lush = Climate.lush(b);
            all.add(String.format("%s: %s, lush %.2f, moss %.2f, %s", b.unwrapKey().map(k -> k.location().toString()).orElse("?"), Climate.land(b), lush, Climate.moss(b, lush, g), g));
        }
        java.util.Collections.sort(all);
        try {
            Files.write(Path.of("grows.txt"), all);
        } catch (java.io.IOException e) {
            src.sendFailure(Component.literal(e.toString()));
            return 0;
        }
        src.sendSuccess(() -> Component.literal(all.size() + " biomes"), true);
        return all.size();
    }

    /** Writes down what stands outside the walls of the city whose cell a place lies in, into a file beside the server. */
    private static int ruins(CommandSourceStack src, int x, int z, String file) {
        Cities.World w = Cities.world(src.getLevel());
        Cities.Cell c = w == null ? null : w.cell(x >> 4, z >> 4);
        if (c == null || c.found == null) {
            src.sendFailure(Component.translatable("commands.esoterra_spires.cities.none"));
            return 0;
        }
        try {
            Files.writeString(Path.of(file + ".ruins"), c.city().ruins());
        } catch (java.io.IOException e) {
            src.sendFailure(Component.literal(e.toString()));
            return 0;
        }
        src.sendSuccess(() -> Component.literal(file + ": the city at " + c.found.x() + " " + c.found.z()), true);
        return 1;
    }

    private static int dump(CommandSourceStack src, int x0, int z0, int size, int step, String file) {
        ServerLevel l = src.getLevel();
        Lay lay = Lay.of(l.getChunkSource().getGenerator(), l.getChunkSource().randomState(), l);
        long t = System.nanoTime();
        int n = size / step;
        Map<String, Integer> names = new LinkedHashMap<>();
        try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of(file + ".land"))))) {
            o.writeInt(x0);
            o.writeInt(z0);
            o.writeInt(n);
            o.writeInt(step);
            o.writeInt(lay.sea());
            long tg = 0, tb = 0;
            for (int i = 0; i < n; i++)
                for (int j = 0; j < n; j++) {
                    int x = x0 + i * step, z = z0 + j * step;
                    long a = System.nanoTime();
                    int g = lay.ground(x, z);
                    long b = System.nanoTime();
                    Holder<Biome> h = lay.biome(x, z);
                    tb += System.nanoTime() - b;
                    tg += b - a;
                    String id = h.unwrapKey().map(k -> k.location().toString()).orElse("?");
                    o.writeShort(g);
                    o.writeShort(names.computeIfAbsent(id, k -> names.size()));
                }
            Files.write(Path.of(file + ".biomes"), names.keySet());
            String s = String.format("%s: %d columns of %s in %.1f s (ground %.1f us, biome %.1f us each)", file, n * n, lay.getClass().getSimpleName(),
                    (System.nanoTime() - t) / 1e9, tg / 1e3 / n / n, tb / 1e3 / n / n);
            src.sendSuccess(() -> Component.literal(s), true);
        } catch (Exception e) {
            src.sendFailure(Component.literal(e.toString()));
            return 0;
        }
        return n * n;
    }
}
