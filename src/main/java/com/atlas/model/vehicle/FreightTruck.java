package com.atlas.model.vehicle;

/**
 * A heavy freight truck for transporting large bulk cargo loads.
 * Slow but very high capacity.
 */
public class FreightTruck extends Vehicle {

    public FreightTruck(int startX, int startY) {
        super(VehicleType.FREIGHT_TRUCK, 1, 80, 600L, 20_000L, startX, startY);
    }
}