package com.esoterra.spires.city;

/** What the plan knows of one house in the packed quarters: its walls, and what stands against each of them. */
final class House {
    /** Room left round a house's drawing for what stands out from it. */
    static final int PAD = 3;

    /** What closed it at the top. A roof of timber left nothing but its gables or a bare wall's head. */
    enum Top { BARE, GABLES, FLAT, DOME, BARREL, SLATES }

    /** Its walls' outer length along x and along z, its storeys, and the rows from floor to floor. */
    final int w, d, storeys, rise;
    /** What it has in common with the houses it was built together with. */
    final long kin;
    Top top = Top.BARE;
    /** Rough walls with dressed corners, rather than dressed walls. */
    boolean rough;
    /** Whose house it is: 0 for the cities on the land, 1 for the ancient ones in the Blue Reaches, 2 for those in the Deep Gardens. */
    int look;
    /** Built against the sun: small screened windows, flat roofs, shafts that catch the wind. */
    boolean dry;
    /** Stone floors on vaults, of which some still hold. */
    boolean floors;
    /** The sides (a bit each: 1 east, 2 south, 4 west, 8 north) whose upper storeys stand out over the street by a block. */
    int jut;
    /** The side its door is in, and the door's middle, counted from that side's left end as one sees it from outside; -1 for none. */
    int front = -1, door = -1;
    /** The sides (a bit each, as above) that look onto a street. */
    int streets;
    /** Whether the street its door is on is one people traded in. */
    boolean shops;
    /**
     * For each side, block by block from its left end as one sees it from outside: the row, counted from its own floor, up to which something
     * stands against it. Less than one: nothing does.
     */
    final short[][] cover = new short[4][];
    /** Ways through to the houses beside it: side, place along it, row of the threshold. */
    int[][] through = new int[0][];
    /** Up to which row over its floor something leans on its walls; only the cities below keep it here. */
    int braced;
    /** A tree that has grown up in it (1) or on the head of its walls (2). */
    int tree;

    House(int w, int d, int storeys, int rise, long kin) {
        this.w = w;
        this.d = d;
        this.storeys = storeys;
        this.rise = rise;
        this.kin = kin;
        for (int f = 0; f < 4; f++) cover[f] = new short[(f & 1) == 0 ? d : w];
    }

    /** The rows up to its walls' head. */
    int tall() { return storeys * rise + 1; }

    /** The room its drawing leaves round its walls: more where a tree spreads over it. */
    int pad() { return tree > 0 ? 8 : PAD; }

    /** Whether nothing stands against a stretch of a side from a row upward. */
    boolean clear(int side, int from, int to, int row) {
        short[] c = cover[side];
        if (from < 0 || to >= c.length) return false;
        for (int u = from; u <= to; u++) if (c[u] >= row) return false;
        return true;
    }
}
