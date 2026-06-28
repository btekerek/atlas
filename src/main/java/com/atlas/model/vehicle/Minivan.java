package com.atlas.model.vehicle;

/**
 * A fast minivan for transporting small freight loads quickly.
 */
public class Minivan extends Vehicle {

    public Minivan(int startX, int startY) {
        super(VehicleType.MINIVAN, 6, 12, 100L, 2_500L, startX, startY);
    }
}