package com.atlas.model.map;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class StopService {

    private final GameMap gameMap;
    private final List<Stop> stops;
    private int stopCounter;

    public StopService(GameMap gameMap) {
        this.gameMap = gameMap;
        this.stops = new ArrayList<>();
        this.stopCounter = 1;
    }

    public Stop placeStop(int x, int y) throws InvalidTilePlacementException {
        Tile tile = gameMap.getTile(x, y);

        if (!isStopPlaceableRoad(tile.getType())) {
            throw new InvalidTilePlacementException(tile.getType(), x, y);
        }

        String name = "Stop " + stopCounter++;
        Stop stop = new Stop(x, y, name);
        linkToAdjacentEntity(stop);
        stops.add(stop);
        tile.setType(TileType.STOP);

        return stop;
    }

    private boolean isStopPlaceableRoad(TileType type) {
        return type == TileType.ROAD || type == TileType.BRIDGE;
    }

    private void linkToAdjacentEntity(Stop stop) {
        Facility facility = gameMap.getAdjacentFacility(stop.getX(), stop.getY());

        if (facility != null) {
            stop.linkTo(facility);
            return;
        }

        City city = gameMap.getAdjacentCity(stop.getX(), stop.getY());

        if (city != null) {
            stop.linkTo(city);
        }
    }

    public void removeStop(int x, int y) {
        Tile tile = gameMap.getTile(x, y);

        if (tile.getType() != TileType.STOP) {
            throw new IllegalStateException(
                    "No stop to remove at (" + x + "," + y + ")");
        }

        stops.removeIf(s -> s.getX() == x && s.getY() == y);
        tile.setType(tile.getBridgeType() == null ? TileType.ROAD : TileType.BRIDGE);
    }

    public void registerStop(Stop stop) {
        linkToAdjacentEntity(stop);
        stops.add(stop);
    }

    public void setStopCounter(int counter) {
        if (counter < 1) {
            throw new IllegalArgumentException("Stop counter must be >= 1, got " + counter);
        }

        this.stopCounter = counter;
    }

    public int getStopCounter() {
        return stopCounter;
    }

    public Stop getStopAt(int x, int y) {
        return stops.stream()
                .filter(s -> s.getX() == x && s.getY() == y)
                .findFirst()
                .orElse(null);
    }

    public List<Stop> getAllStops() {
        return Collections.unmodifiableList(stops);
    }
}