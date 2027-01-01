package com.esoterra.spires.city;

/** What a city's planner asks of the land, before any of it is made. */
public interface Land {
    /**
     * What lies on the land at a place and how much grows there, as far as it shows in a city that stands on it.
     *
     * @param lush how damp it is, 0 to 1
     * @param sand how deep the wind heaps sand there, as a share of what it does in the deep desert: 0 in a land that is not of sand
     * @param moss how much moss it has on its stones, 0 to 1
     * @param snow whether snow stays there
     */
    record Cover(double lush, double sand, double moss, boolean snow) {}

    /** The top solid block of the ground at a column. */
    int ground(int x, int z);

    int sea();

    /** Whether a city may stand here at all: the biome's say. */
    default boolean allowed(int x, int z) { return true; }

    /**
     * Which kind of land it is there, by a number: a city stands in one kind and does not run on into another. 0 where any city may lie, as at a river or
     * on a beach.
     */
    default int kind(int x, int z) { return 0; }

    /** How much a city is wished for in the land there, over and above what its ground is worth: for lands one seldom comes to. */
    default double charm(int x, int z) { return 0; }

    /** What lies on it there; null where the city's own damp and {@link Veil} say it for all of its ground. Asked in the same order every time. */
    default Cover cover(int x, int z) { return null; }

    /** The way the wind blows over it, as a unit vector (x, z); null where nobody knows. */
    default double[] wind() { return null; }
}
