package com.atlas.model.simulation;

/**
 * Implemented by any game system that needs to update every simulation tick.
 */
public interface Tickable {
    /**
     * Called once per simulation tick.
     *
     * @param tickNumber the total number of ticks elapsed since simulation started
     */
    void onTick(long tickNumber);
}