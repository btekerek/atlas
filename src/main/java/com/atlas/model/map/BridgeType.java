package com.atlas.model.map;

/**
 * Available bridge variants. Each variant has a different construction cost,
 * maximum water span, and speed limit for vehicles crossing it.
 */
public enum BridgeType {
    WOODEN("Wooden", 1_500L, 2, 1),
    STONE("Stone", 3_000L, 4, 2),
    STEEL("Steel", 5_000L, 8, 4);

    private final String displayName;
    private final long costPerTile;
    private final int maxDistance;
    private final int speedLimit;

    BridgeType(String displayName, long costPerTile, int maxDistance, int speedLimit) {
        this.displayName = displayName;
        this.costPerTile = costPerTile;
        this.maxDistance = maxDistance;
        this.speedLimit = speedLimit;
    }

    public String getDisplayName() {
        return displayName;
    }

    public long getCostPerTile() {
        return costPerTile;
    }

    public int getMaxDistance() {
        return maxDistance;
    }

    public int getSpeedLimit() {
        return speedLimit;
    }

    public long totalCostFor(int distance) {
        return costPerTile * distance;
    }

    @Override
    public String toString() {
        return displayName + " (€" + String.format("%,d", costPerTile)
                + "/tile, max " + maxDistance + ", limit " + speedLimit + ")";
    }
}