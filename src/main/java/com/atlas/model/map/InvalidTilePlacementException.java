package com.atlas.model.map;

/**
 * Thrown when a road or structure cannot be placed on a tile
 * due to the tile's current type.
 */
public class InvalidTilePlacementException extends Exception {

    private final TileType tileType;
    private final int x;
    private final int y;

    public InvalidTilePlacementException(TileType tileType, int x, int y) {
        super(buildMessage(tileType, x, y));
        this.tileType = tileType;
        this.x = x;
        this.y = y;
    }

    private static String buildMessage(TileType tileType, int x, int y) {
        return switch (tileType) {
            case CITY -> "Roads cannot be built on city tiles.";
            case FACILITY -> "Roads cannot be built on facility tiles.";
            case WATER -> "Roads cannot be built on water. Use a bridge to cross water.";
            case BRIDGE -> "A bridge already exists on this tile.";
            case ROAD -> "A road already exists on this tile.";
            case EMPTY -> "Stops can only be placed on road or bridge tiles.";
            case STOP -> "A stop already exists on this tile.";
            default -> "Cannot place here — tile (" + x + "," + y + ") is of type " + tileType;
        };
    }

    public TileType getTileType() {
        return tileType;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }
}