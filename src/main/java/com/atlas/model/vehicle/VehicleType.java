package com.atlas.model.vehicle;

import com.atlas.model.cargo.CargoCategory;

import java.util.EnumSet;
import java.util.Set;

/**
 * The kind of vehicle a player can buy. Carrying capacity for specific
 * {@link CargoCategory cargo categories} is declared here so cargo
 * compatibility checks stay in one place rather than being hardcoded in
 * {@code VehicleService}.
 *
 * <ul>
 *   <li>{@link #BUS} / {@link #MINIVAN} haul PASSENGERS only.</li>
 *   <li>{@link #TRUCK} hauls RAW_MATERIAL (ore, wood).</li>
 *   <li>{@link #FREIGHT_TRUCK} hauls FINISHED_GOOD (steel, paper).</li>
 * </ul>
 */
public enum VehicleType {
    BUS(EnumSet.of(CargoCategory.PASSENGERS)),
    MINIVAN(EnumSet.of(CargoCategory.PASSENGERS)),
    TRUCK(EnumSet.of(CargoCategory.RAW_MATERIAL)),
    FREIGHT_TRUCK(EnumSet.of(CargoCategory.FINISHED_GOOD));

    private final Set<CargoCategory> carriableCategories;

    VehicleType(Set<CargoCategory> carriableCategories) {
        this.carriableCategories = carriableCategories;
    }

    /**
     * Returns true if this vehicle type can carry cargo in the given category.
     */
    public boolean canCarry(CargoCategory category) {
        return carriableCategories.contains(category);
    }
}
