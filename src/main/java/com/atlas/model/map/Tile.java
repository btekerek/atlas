package com.atlas.model.map;

/**
 * Represents a single tile on the game map.
 * Holds its position, type, forest tree count, and optional bridge metadata.
 */
public class Tile {

    private final int x;
    private final int y;
    private TileType type;
    private int treeCount;
    private BridgeType bridgeType;

    public Tile(int x, int y, TileType type) {
        this.x = x;
        this.y = y;
        this.type = type;
        this.treeCount = 0;
        this.bridgeType = type == TileType.BRIDGE ? BridgeType.WOODEN : null;
    }

    public int getX() { return x; }

    public int getY() { return y; }

    public TileType getType() { return type; }

    public void setType(TileType type) {
        this.type = type;

        if (type == TileType.BRIDGE && bridgeType == null) {
            bridgeType = BridgeType.WOODEN;
        } else if (type != TileType.BRIDGE && type != TileType.STOP) {
            bridgeType = null;
        }
    }

    public int getTreeCount() { return treeCount; }

    public void setTreeCount(int treeCount) {
        if (treeCount < 0 || treeCount > 4) {
            throw new IllegalArgumentException("Tree count must be between 0 and 4");
        }

        this.treeCount = treeCount;
    }

    public BridgeType getBridgeType() {
        return bridgeType;
    }

    public void setBridgeType(BridgeType bridgeType) {
        if (bridgeType != null && type != TileType.BRIDGE && type != TileType.STOP) {
            throw new IllegalStateException(
                    "Bridge type can only be set on bridge or bridge-stop tiles.");
        }

        this.bridgeType = bridgeType;
    }

    @Override
    public String toString() {
        String bridge = bridgeType == null ? "" : "," + bridgeType;
        return "Tile[" + x + "," + y + "," + type + bridge + "]";
    }
}