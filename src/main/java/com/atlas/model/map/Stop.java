package com.atlas.model.map;

/**
 * Represents a stop placed on a road tile.
 * Vehicles load and unload cargo and passengers at stops.
 *
 * <p>A stop can optionally be <i>linked</i> to a neighbouring {@link Facility}
 * or {@link City}. When a vehicle arrives, the linked entity is what it
 * interacts with: loading raw materials from a facility's stock, dropping off
 * finished goods into a city, etc. An unlinked stop (one placed on a stretch
 * of road not adjacent to anything) is effectively a waypoint — vehicles pass
 * through without exchanging cargo.
 *
 * <p>The link is resolved at placement time by {@link StopService} and at
 * load time by the persistence layer.
 */
public class Stop {

    private final int x;
    private final int y;
    private final String name;

    private Facility linkedFacility;
    private City linkedCity;

    public Stop(int x, int y, String name) {
        this.x = x;
        this.y = y;
        this.name = name;
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public String getName() { return name; }

    /** The facility this stop serves, or null if none. */
    public Facility getLinkedFacility() {
        return linkedFacility;
    }

    /** The city this stop serves, or null if none. */
    public City getLinkedCity() {
        return linkedCity;
    }

    /**
     * A stop links to at most one of a facility OR a city (never both).
     * Passing a facility clears any linked city, and vice versa.
     */
    public void linkTo(Facility facility) {
        this.linkedFacility = facility;
        this.linkedCity = null;
    }

    public void linkTo(City city) {
        this.linkedCity = city;
        this.linkedFacility = null;
    }

    /** Clears any existing facility/city link. */
    public void clearLink() {
        this.linkedFacility = null;
        this.linkedCity = null;
    }

    @Override
    public String toString() {
        return "Stop[" + name + " at (" + x + "," + y + ")]";
    }
}
