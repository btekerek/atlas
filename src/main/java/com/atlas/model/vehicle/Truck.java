package com.atlas.model.vehicle;

/**
 * A truck for transporting medium freight loads.
 */
public class Truck extends Vehicle {

    public Truck(int startX, int startY) {
        super(VehicleType.TRUCK, 3, 30, 300L, 8_000L, startX, startY);
    }
}