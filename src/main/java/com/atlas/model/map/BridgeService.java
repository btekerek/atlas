package com.atlas.model.map;

import com.atlas.model.economy.Economy;
import com.atlas.model.economy.InsufficientFundsException;
import com.atlas.model.economy.TransactionType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Builds and removes bridges over contiguous water spans.
 */
public class BridgeService {

    public record BridgeBuildResult(
            BridgeType bridgeType,
            int distance,
            long totalCost,
            boolean horizontal
    ) { }

    private record BridgeSpan(
            int startX,
            int startY,
            int dx,
            int dy,
            int distance,
            boolean horizontal
    ) { }

    private final GameMap gameMap;
    private final Economy economy;

    public BridgeService(GameMap gameMap, Economy economy) {
        this.gameMap = gameMap;
        this.economy = economy;
    }

    public BridgeBuildResult previewBridge(int x, int y, BridgeType bridgeType)
            throws InvalidBridgePlacementException {
        BridgeType type = bridgeType == null ? BridgeType.WOODEN : bridgeType;
        BridgeSpan span = findBuildableSpan(x, y, type);

        return new BridgeBuildResult(
                type,
                span.distance(),
                type.totalCostFor(span.distance()),
                span.horizontal()
        );
    }

    public BridgeBuildResult buildBridge(int x, int y, BridgeType bridgeType)
            throws InvalidBridgePlacementException, InsufficientFundsException {
        BridgeType type = bridgeType == null ? BridgeType.WOODEN : bridgeType;
        BridgeSpan span = findBuildableSpan(x, y, type);
        long totalCost = type.totalCostFor(span.distance());

        if (economy != null) {
            economy.deduct(totalCost, TransactionType.BRIDGE_BUILD);
        }

        for (int i = 0; i < span.distance(); i++) {
            int bx = span.startX() + span.dx() * i;
            int by = span.startY() + span.dy() * i;
            gameMap.setBridge(bx, by, type);
        }

        return new BridgeBuildResult(type, span.distance(), totalCost, span.horizontal());
    }

    public void removeBridgeTile(int x, int y) {
        Tile tile = gameMap.getTile(x, y);

        if (tile.getType() != TileType.BRIDGE) {
            throw new IllegalStateException("No bridge to remove at (" + x + "," + y + ")");
        }

        tile.setType(TileType.WATER);
    }

    private BridgeSpan findBuildableSpan(int x, int y, BridgeType bridgeType)
            throws InvalidBridgePlacementException {
        Tile selected = gameMap.getTile(x, y);

        if (selected.getType() != TileType.WATER) {
            throw new InvalidBridgePlacementException(
                    "Bridges can only be placed on water tiles.");
        }

        List<BridgeSpan> endpointValid = new ArrayList<>();

        for (BridgeSpan span : List.of(scanSpan(x, y, 1, 0), scanSpan(x, y, 0, 1))) {
            if (span != null && endpointsAreBuildable(span)) {
                endpointValid.add(span);
            }
        }

        if (endpointValid.isEmpty()) {
            throw new InvalidBridgePlacementException(
                    "A bridge must connect road-network tiles on both banks.");
        }

        endpointValid.sort(Comparator.comparingInt(BridgeSpan::distance));
        BridgeSpan shortest = endpointValid.get(0);

        if (shortest.distance() > bridgeType.getMaxDistance()) {
            throw new InvalidBridgePlacementException(
                    bridgeType.getDisplayName() + " bridge can span at most "
                            + bridgeType.getMaxDistance() + " water tiles; this crossing is "
                            + shortest.distance() + ".");
        }

        return shortest;
    }

    private BridgeSpan scanSpan(int x, int y, int dx, int dy) {
        int startX = x;
        int startY = y;

        while (gameMap.isInBounds(startX - dx, startY - dy)
                && gameMap.getTile(startX - dx, startY - dy).getType() == TileType.WATER) {
            startX -= dx;
            startY -= dy;
        }

        int endX = x;
        int endY = y;

        while (gameMap.isInBounds(endX + dx, endY + dy)
                && gameMap.getTile(endX + dx, endY + dy).getType() == TileType.WATER) {
            endX += dx;
            endY += dy;
        }

        int distance = Math.abs(endX - startX) + Math.abs(endY - startY) + 1;

        return new BridgeSpan(startX, startY, dx, dy, distance, dy == 0);
    }

    private boolean endpointsAreBuildable(BridgeSpan span) {
        int beforeX = span.startX() - span.dx();
        int beforeY = span.startY() - span.dy();

        int afterX = span.startX() + span.dx() * span.distance();
        int afterY = span.startY() + span.dy() * span.distance();

        return isBridgeEndpoint(beforeX, beforeY)
                && isBridgeEndpoint(afterX, afterY);
    }

    private boolean isBridgeEndpoint(int x, int y) {
        if (!gameMap.isInBounds(x, y)) {
            return false;
        }

        TileType type = gameMap.getTile(x, y).getType();

        return type == TileType.ROAD
                || type == TileType.STOP
                || type == TileType.BRIDGE
                || type == TileType.CITY
                || type == TileType.FACILITY
                || type == TileType.GARAGE;
    }
}