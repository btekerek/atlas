package com.atlas.model.cargo;

/**
 * Every moveable good in the game — raw materials, finished products, and
 * people. Each type has a broad {@link CargoCategory} (used for vehicle
 * compatibility) and a per-unit revenue rate that the economy uses to pay out
 * a flat lump sum on delivery.
 *
 * Raw materials are produced by extraction facilities (MINE, FOREST_CAMP) and
 * consumed by processing facilities (STEEL_MILL, PAPER_MILL), which in turn
 * produce the finished goods that cities demand.
 */
public enum CargoType {

    /** People picked up at cities and delivered to other cities. */
    PASSENGERS("Passengers", CargoCategory.PASSENGERS, 5L),

    /** Mined at a MINE; processed at a STEEL_MILL into {@link #STEEL}. */
    IRON_ORE("Iron ore", CargoCategory.RAW_MATERIAL, 8L),

    /** Finished product produced by a STEEL_MILL; demanded by cities. */
    STEEL("Steel", CargoCategory.FINISHED_GOOD, 20L),

    /** Harvested at a FOREST_CAMP; processed at a PAPER_MILL into {@link #PAPER}. */
    WOOD("Wood", CargoCategory.RAW_MATERIAL, 6L),

    /** Finished product produced by a PAPER_MILL; demanded by cities. */
    PAPER("Paper", CargoCategory.FINISHED_GOOD, 15L);

    private final String displayName;
    private final CargoCategory category;
    private final long revenuePerUnit;

    CargoType(String displayName, CargoCategory category, long revenuePerUnit) {
        this.displayName = displayName;
        this.category = category;
        this.revenuePerUnit = revenuePerUnit;
    }

    public String getDisplayName() {
        return displayName;
    }

    public CargoCategory getCategory() {
        return category;
    }

    public long getRevenuePerUnit() {
        return revenuePerUnit;
    }
}
