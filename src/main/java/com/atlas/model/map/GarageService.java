package com.atlas.model.map;

import com.atlas.model.economy.Economy;
import com.atlas.model.economy.InsufficientFundsException;
import com.atlas.model.economy.TransactionType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Handles garage construction on the game map.
 * A garage occupies a 3x2 area of empty tiles and costs £5,000.
 */
public class GarageService {

    public static final long GARAGE_COST = 5_000L;
    public static final int GARAGE_WIDTH = 3;
    public static final int GARAGE_HEIGHT = 2;

    private final GameMap gameMap;
    private final Economy economy;
    private final List<Garage> garages;

    public GarageService(GameMap gameMap, Economy economy) {
        this.gameMap = gameMap;
        this.economy = economy;
        this.garages = new ArrayList<>();
    }

    /**
        * Builds a 3x2 garage at (x, y) — top-left corner.
     *
        * @throws InvalidTilePlacementException if any tile in the 3x2 area is not EMPTY
     * @throws InsufficientFundsException    if the player cannot afford the garage
     * @throws IllegalArgumentException      if coordinates are out of bounds
     */
    public Garage buildGarage(int x, int y)
            throws InvalidTilePlacementException, InsufficientFundsException {

        // Validate all footprint tiles are EMPTY.
        for (int dx = 0; dx < GARAGE_WIDTH; dx++) {
            for (int dy = 0; dy < GARAGE_HEIGHT; dy++) {
                int nx = x + dx;
                int ny = y + dy;
                if (!gameMap.isInBounds(nx, ny)) {
                    throw new IllegalArgumentException(
                        "Garage out of bounds at (" + nx + "," + ny + ")");
                }
                TileType type = gameMap.getTile(nx, ny).getType();
                if (type != TileType.EMPTY) {
                    throw new InvalidTilePlacementException(type, nx, ny);
                }
            }
        }

        economy.deduct(GARAGE_COST, TransactionType.GARAGE_BUILD);

        // Place garage tiles
        for (int dx = 0; dx < GARAGE_WIDTH; dx++) {
            for (int dy = 0; dy < GARAGE_HEIGHT; dy++) {
                gameMap.setTileType(x + dx, y + dy, TileType.GARAGE);
            }
        }

        Garage garage = new Garage(x, y);
        garages.add(garage);
        return garage;
    }

    public List<Garage> getGarages() {
        return Collections.unmodifiableList(garages);
    }

    /**
     * Registers a pre-built garage with the service without running the
     * placement validation or deducting any cost. Used only by the
     * persistence layer when restoring a saved game.
     */
    public void registerGarage(Garage garage) {
        garages.add(garage);
    }
}