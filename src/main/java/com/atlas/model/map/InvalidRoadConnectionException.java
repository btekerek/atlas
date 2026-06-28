package com.atlas.model.map;

/**
 * Thrown when a new road tile would not connect to a city/facility/garage-backed network.
 */
public class InvalidRoadConnectionException extends Exception {

    private final int x;
    private final int y;

    public InvalidRoadConnectionException(int x, int y) {
        super("Roads must be consecutive and connected to a city, facility, or garage.");
        this.x = x;
        this.y = y;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }
}
