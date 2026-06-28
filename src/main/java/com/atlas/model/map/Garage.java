package com.atlas.model.map;

/**
 * Represents a 3x2 garage structure on the map.
 * Vehicles can be purchased from a garage.
 */
public class Garage {

    private final int x;
    private final int y;

    public Garage(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public int getX() { return x; }
    public int getY() { return y; }

    @Override
    public String toString() {
        return "Garage[(" + x + "," + y + ")]";
    }
}