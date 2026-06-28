package com.atlas.model.map;

import com.atlas.model.economy.Economy;
import com.atlas.model.economy.InsufficientFundsException;
import com.atlas.model.economy.TransactionType;

import java.util.ArrayDeque;
import java.util.Queue;

public class RoadService {

    public static final long ROAD_COST = 500L;
    public static final long FOREST_CLEARING_COST = 900L;

    private final GameMap gameMap;
    private final Economy economy;
        private static final int[][] CARDINAL_DIRS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1}
        };

    public RoadService(GameMap gameMap, Economy economy) {
        this.gameMap = gameMap;
        this.economy = economy;
    }

    public void buildRoad(int x, int y)
            throws InvalidTilePlacementException, InvalidRoadConnectionException, InsufficientFundsException {

        Tile tile = gameMap.getTile(x, y);
        TileType tileType = tile.getType();

        if (tileType != TileType.EMPTY && tileType != TileType.FOREST) {
            throw new InvalidTilePlacementException(tileType, x, y);
        }

        ensureConnectedToAnchorNetwork(x, y);

        long cost = tileType == TileType.FOREST ? FOREST_CLEARING_COST : ROAD_COST;
        economy.deduct(cost, TransactionType.ROAD_BUILD);
        tile.setType(TileType.ROAD);
    }

    private void ensureConnectedToAnchorNetwork(int x, int y) throws InvalidRoadConnectionException {
        boolean touchesAnchor = false;
        boolean touchesRoadNetwork = false;

        for (int[] dir : CARDINAL_DIRS) {
            int nx = x + dir[0];
            int ny = y + dir[1];
            if (!gameMap.isInBounds(nx, ny)) continue;
            TileType type = gameMap.getTile(nx, ny).getType();
            if (type == TileType.CITY || type == TileType.FACILITY || type == TileType.GARAGE) {
                touchesAnchor = true;
            } else if (isRoadNetworkTile(type)) {
                touchesRoadNetwork = true;
            }
        }

        if (touchesAnchor) return;
        if (touchesRoadNetwork && networkTouchesAnchorViaRoads(x, y)) return;

        throw new InvalidRoadConnectionException(x, y);
    }

    private boolean networkTouchesAnchorViaRoads(int startX, int startY) {
        boolean[][] visited = new boolean[gameMap.getWidth()][gameMap.getHeight()];
        Queue<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{startX, startY});
        visited[startX][startY] = true;

        while (!queue.isEmpty()) {
            int[] current = queue.poll();
            int x = current[0];
            int y = current[1];

            for (int[] dir : CARDINAL_DIRS) {
                int nx = x + dir[0];
                int ny = y + dir[1];
                if (!gameMap.isInBounds(nx, ny)) continue;

                TileType type = gameMap.getTile(nx, ny).getType();
                if (type == TileType.CITY || type == TileType.FACILITY || type == TileType.GARAGE) {
                    return true;
                }

                boolean traversable = (nx == startX && ny == startY) || isRoadNetworkTile(type);
                if (traversable && !visited[nx][ny]) {
                    visited[nx][ny] = true;
                    queue.add(new int[]{nx, ny});
                }
            }
        }
        return false;
    }

    private boolean isRoadNetworkTile(TileType type) {
        return type == TileType.ROAD || type == TileType.STOP || type == TileType.BRIDGE;
    }

    public void removeRoad(int x, int y) {
        Tile tile = gameMap.getTile(x, y);

        if (tile.getType() != TileType.ROAD) {
            throw new IllegalStateException(
                "No road to remove at (" + x + "," + y + ")"
            );
        }

        tile.setType(TileType.EMPTY);
    }
}
