package com.atlas.model.map;

import com.atlas.model.cargo.CargoType;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * A 3×3 populated area that demands passengers and finished goods.
 *
 * <p>Demand is stored as a {@code double} per {@link CargoType}, interpreted as
 * units of cargo the city would like to receive over some fixed window. It
 * drifts slowly via {@link com.atlas.model.map.CityService} so the player has
 * to adapt routes rather than setting up a single optimal network on turn 1.
 *
 * <p>Cities also act as a population source for passengers — picking up at a
 * city is always allowed as long as the vehicle is passenger-capable; see
 * {@link com.atlas.model.vehicle.VehicleService} for load/unload logic.
 *
 * <p>A single cumulative passenger counter ({@code passengersDelivered}) is
 * kept per city purely for the inspector sidebar; game logic never reads it.
 */
public class City {

    /** Hard cap for demand values */
    public static final double MAX_DEMAND = 20.0;
    /** Demand floor — demand can drift down to this but not below. */
    public static final double MIN_DEMAND = 0.0;

    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private final String name;
    private final Map<CargoType, Double> demand;

    private int passengersDelivered;
    private int freightDelivered;

    public City(int x, int y, int width, int height, String name) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.name = name;
        this.demand = new EnumMap<>(CargoType.class);
        this.passengersDelivered = 0;
        this.freightDelivered = 0;
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public String getName() { return name; }

    /** Returns demand for the given cargo type (0.0 if none configured). */
    public double getDemand(CargoType type) {
        Double v = demand.get(type);
        return v == null ? 0.0 : v;
    }

    /**
     * Sets the initial / post-restore demand for a type. Clamped to
     * [{@link #MIN_DEMAND}, {@link #MAX_DEMAND}].
     */
    public void setDemand(CargoType type, double value) {
        double clamped = Math.max(MIN_DEMAND, Math.min(MAX_DEMAND, value));
        demand.put(type, clamped);
    }

    /**
     * Drifts demand by delta, clamped to the valid range.
     * Used by {@code CityService} for the slow random walk.
     */
    public double driftDemand(CargoType type, double delta) {
        double current = getDemand(type);
        double next = Math.max(MIN_DEMAND, Math.min(MAX_DEMAND, current + delta));
        demand.put(type, next);
        return next;
    }

    /**
     * Records a passenger delivery and returns how many of the delivered
     * units actually counted toward demand (i.e. were wanted). Excess
     * delivered-but-unwanted units still pay revenue — the cap is on
     * satisfaction tracking, not on revenue.
     */
    public int recordDelivery(CargoType type, int amount) {
        if (amount <= 0) return 0;
        double wanted = getDemand(type);
        int counted = (int) Math.min(amount, Math.floor(wanted));
        driftDemand(type, -counted);
        if (type == CargoType.PASSENGERS) {
            passengersDelivered += amount;
        } else {
            freightDelivered += amount;
        }
        return counted;
    }

    public int getPassengersDelivered() { return passengersDelivered; }
    public int getFreightDelivered() { return freightDelivered; }

    /**
     * Sets cumulative delivery counters directly. Used only by the
     * persistence layer.
     */
    public void restoreDeliveryCounters(int passengers, int freight) {
        this.passengersDelivered = Math.max(0, passengers);
        this.freightDelivered = Math.max(0, freight);
    }

    /** True if any tile in the city's rectangle is at (tx, ty). */
    public boolean contains(int tx, int ty) {
        return tx >= x && tx < x + width && ty >= y && ty < y + height;
    }

    /** Read-only snapshot of current demand levels. Used by the UI and persistence. */
    public Map<CargoType, Double> getDemandSnapshot() {
        return Collections.unmodifiableMap(new EnumMap<>(demand));
    }

    /**
     * Replaces the demand map wholesale. Used only by the persistence layer.
     */
    public void restoreDemand(Map<CargoType, Double> restored) {
        demand.clear();
        if (restored != null) {
            for (Map.Entry<CargoType, Double> e : restored.entrySet()) {
                if (e.getValue() != null) {
                    setDemand(e.getKey(), e.getValue());
                }
            }
        }
    }

    @Override
    public String toString() {
        return "City[" + name + " at (" + x + "," + y + ")]";
    }
}
