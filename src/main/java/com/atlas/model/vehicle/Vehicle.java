package com.atlas.model.vehicle;

import com.atlas.model.cargo.CargoCategory;
import com.atlas.model.cargo.CargoType;
import com.atlas.model.route.Route;

/**
 * Base class for all road vehicles.
 *
 * <p>Also holds the vehicle's currently-loaded cargo (a single cargo type at
 * a time, up to the vehicle's {@link #capacity}). Cargo handling is the
 * vehicle's concern rather than the route's so the same vehicle can pick up
 * a different type on a later leg — e.g. a freight truck carrying steel to a
 * city, then deadheading back and picking up steel again.
 */
public abstract class Vehicle {

    private final VehicleType type;
    private final int speed;
    private final int capacity;
    private final long maintenanceCost;
    private final long purchasePrice;

    private int x;
    private int y;
    private int age;
    private VehicleState state;
    private Route route;

    private CargoType cargoType;
    private int cargoAmount;

    public Vehicle(VehicleType type, int speed, int capacity,
            long maintenanceCost, long purchasePrice, int startX, int startY) {
        this.type = type;
        this.speed = speed;
        this.capacity = capacity;
        this.maintenanceCost = maintenanceCost;
        this.purchasePrice = purchasePrice;
        this.x = startX;
        this.y = startY;
        this.age = 0;
        this.state = VehicleState.IN_GARAGE;
        this.route = null;
        this.cargoType = null;
        this.cargoAmount = 0;
    }

    public VehicleType getType() {
        return type;
    }

    public int getSpeed() {
        return speed;
    }

    public int getCapacity() {
        return capacity;
    }

    public long getMaintenanceCost() {
        return maintenanceCost;
    }

    public long getPurchasePrice() {
        return purchasePrice;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public void setX(int x) {
        this.x = x;
    }

    public void setY(int y) {
        this.y = y;
    }

    public int getAge() {
        return age;
    }

    public void incrementAge() {
        this.age++;
    }

    /**
     * Sets the vehicle's age directly. Used only when restoring a vehicle
     * from a saved game — during normal play, age should only advance via
     * {@link #incrementAge()}.
     */
    public void setAge(int age) {
        if (age < 0) {
            throw new IllegalArgumentException("Age cannot be negative: " + age);
        }
        this.age = age;
    }

    public VehicleState getState() {
        return state;
    }

    public void setState(VehicleState state) {
        this.state = state;
    }

    public Route getRoute() {
        return route;
    }

    public void setRoute(Route route) {
        this.route = route;
    }

    /** The cargo type currently loaded, or null if empty. */
    public CargoType getCargoType() {
        return cargoType;
    }

    /** Units of cargo currently loaded. */
    public int getCargoAmount() {
        return cargoAmount;
    }

    /** True if the vehicle currently carries no cargo. */
    public boolean isEmpty() {
        return cargoAmount == 0;
    }

    /** Remaining load space in units. */
    public int getFreeCapacity() {
        return Math.max(0, capacity - cargoAmount);
    }

    /**
     * Returns true if this vehicle could load {@code type} right now — either
     * it's empty (any compatible type works) or it's already carrying the
     * same type and has free capacity.
     */
    public boolean canLoad(CargoType type) {
        if (type == null) return false;
        if (!this.type.canCarry(type.getCategory())) return false;
        if (cargoAmount == 0) return true;
        return cargoType == type && getFreeCapacity() > 0;
    }

    /**
     * Loads {@code amount} units of the given cargo type. Clamps to remaining
     * capacity and throws if the type is incompatible or conflicts with
     * currently-loaded cargo. Returns how many units were actually loaded.
     */
    public int load(CargoType type, int amount) {
        if (amount <= 0) return 0;
        if (!this.type.canCarry(type.getCategory())) {
            throw new IllegalArgumentException(
                    "Vehicle type " + this.type + " cannot carry " + type.getCategory());
        }
        if (cargoAmount > 0 && cargoType != type) {
            throw new IllegalStateException(
                    "Vehicle already carries " + cargoType + "; cannot mix with " + type);
        }
        int loaded = Math.min(amount, getFreeCapacity());
        if (loaded > 0) {
            cargoType = type;
            cargoAmount += loaded;
        }
        return loaded;
    }

    /**
     * Unloads up to {@code amount} units. Returns the number actually
     * unloaded. When the load reaches zero the cargo type is cleared so the
     * vehicle is free to pick up a different compatible type next.
     */
    public int unload(int amount) {
        if (amount <= 0 || cargoAmount == 0) return 0;
        int unloaded = Math.min(amount, cargoAmount);
        cargoAmount -= unloaded;
        if (cargoAmount == 0) {
            cargoType = null;
        }
        return unloaded;
    }

    /**
     * Replaces current cargo wholesale. Used only by the persistence layer.
     * A null type with nonzero amount is rejected.
     */
    public void restoreCargo(CargoType type, int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Cargo amount cannot be negative: " + amount);
        }
        if (amount > 0 && type == null) {
            throw new IllegalArgumentException("Cargo amount > 0 requires a non-null cargo type");
        }
        if (amount > 0 && !this.type.canCarry(type.getCategory())) {
            throw new IllegalArgumentException(
                    "Vehicle type " + this.type + " cannot carry " + type.getCategory());
        }
        this.cargoAmount = Math.min(amount, capacity);
        this.cargoType = amount == 0 ? null : type;
    }

    /**
     * Convenience: true if this vehicle can carry anything in the given
     * cargo category.
     */
    public boolean canCarryCategory(CargoCategory category) {
        return this.type.canCarry(category);
    }

    @Override
    public String toString() {
        return type + " at (" + x + "," + y + ") state=" + state;
    }
}