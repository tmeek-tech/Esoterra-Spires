package com.esoterra.spires.city;

/** What has been laying itself over a city since its people left. */
public enum Veil {
    /** Earth, and all that grows in it. */
    GREEN(0),
    /** The same under snow. */
    SNOW(0),
    /** The desert's sand, over the ground floors and higher. */
    SAND(1),
    /** Red sand off the badlands, less of it, with scrub on it. */
    DUST(0.62);

    /** How deep sand lies in the streets, as a share of the desert's. */
    public final double sand;

    Veil(double sand) { this.sand = sand; }

    public boolean buries() { return sand > 0; }
}
