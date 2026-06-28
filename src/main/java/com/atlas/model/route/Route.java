package com.atlas.model.route;

import com.atlas.model.map.Stop;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents a ping-pong vehicle route through an ordered list of stops.
 * Vehicles travel A → B → C → B → A → B → C repeatedly.
 */
public class Route {

    private final String name;
    private final List<Stop> stops;
    private int currentStopIndex;
    private int direction = 1;

    public Route(String name) {
        this.name = name;
        this.stops = new ArrayList<>();
        this.currentStopIndex = 0;
        this.direction = 1;
    }

    /**
     * Adds a stop to the end of the route.
     */
    public void addStop(Stop stop) {
        stops.add(stop);
    }

    /**
     * Advances to the next stop using ping-pong logic.
     * Direction reverses at each end of the route.
     */
    public void nextStop() {
        if (stops.size() <= 1)
            return;

        if (stops.size() == 2) {
            // Simple back and forth for 2 stops
            currentStopIndex = 1 - currentStopIndex;
            return;
        }

        currentStopIndex += direction;
        if (currentStopIndex >= stops.size()) {
            direction = -1;
            currentStopIndex = stops.size() - 2;
        } else if (currentStopIndex < 0) {
            direction = 1;
            currentStopIndex = 1;
        }
    }

    /**
     * Returns the current target stop without advancing the index.
     */
    public Stop getCurrentStop() {
        if (stops.isEmpty()) {
            throw new IllegalStateException("Route has no stops.");
        }
        return stops.get(currentStopIndex);
    }

    public boolean isValid() {
        return stops.size() >= 2;
    }

    /**
     * Resets the route back to the first stop.
     * Called when a vehicle is newly assigned to this route.
     */
    public void resetIndex() {
        currentStopIndex = 0;
        direction = 1;
    }

    public String getName() {
        return name;
    }

    public List<Stop> getStops() {
        return Collections.unmodifiableList(stops);
    }

    public int getStopCount() {
        return stops.size();
    }

    public int getCurrentStopIndex() {
        return currentStopIndex;
    }

    public int getDirection() {
        return direction;
    }

    /**
     * Restores the route's traversal state from a saved game.
     */
    public void restoreTraversalState(int currentStopIndex, int direction) {
        if (direction != 1 && direction != -1) {
            throw new IllegalArgumentException("Direction must be 1 or -1, got " + direction);
        }
        this.currentStopIndex = currentStopIndex;
        this.direction = direction;
    }

    @Override
    public String toString() {
        return "Route[" + name + ", stops=" + stops.size() + "]";
    }
}