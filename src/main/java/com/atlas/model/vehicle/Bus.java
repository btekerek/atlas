package com.atlas.model.vehicle;

/**
 * A bus for transporting passengers between city stops.
 */
public class Bus extends Vehicle {

    public Bus(int startX, int startY) {
        super(VehicleType.BUS, 4, 40, 200L, 5_000L, startX, startY);
    }
}