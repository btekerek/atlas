package com.atlas.model.map;

import com.atlas.model.economy.Economy;
import com.atlas.model.economy.InsufficientFundsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RoadServiceTest {

    private GameMap map;
    private Economy economy;
    private RoadService roadService;

    @BeforeEach
    void setUp() {
        map = new GameMap(100, 55);
        economy = new Economy(50_000L);
        roadService = new RoadService(map, economy);
    }

    @Test
    void buildRoadOnEmptyTileSucceeds() throws Exception {
        roadService.buildRoad(9, 10);
        assertEquals(TileType.ROAD, map.getTile(9, 10).getType());
    }

    @Test
    void buildRoadDeductsCost() throws Exception {
        roadService.buildRoad(9, 10);
        assertEquals(50_000L - RoadService.ROAD_COST, economy.getCapital());
    }

    @Test
    void buildRoadOnCityTileThrows() {
        assertThrows(InvalidTilePlacementException.class,
            () -> roadService.buildRoad(2, 2));
    }

    @Test
    void buildRoadOnFacilityTileThrows() {
        // Facility (MINE) is placed at (4, 25) on the default map.
        assertThrows(InvalidTilePlacementException.class,
            () -> roadService.buildRoad(4, 25));
    }

    @Test
    void buildRoadOnWaterTileThrows() {
        map.setTileType(5, 5, TileType.WATER);
        assertThrows(InvalidTilePlacementException.class,
            () -> roadService.buildRoad(5, 5));
    }

    @Test
    void buildRoadOnExistingRoadThrows() throws Exception {
        roadService.buildRoad(9, 10);
        assertThrows(InvalidTilePlacementException.class,
            () -> roadService.buildRoad(9, 10));
    }

    @Test
    void buildRoadWithInsufficientFundsThrows() {
        Economy poorEconomy = new Economy(100L);
        RoadService poorService = new RoadService(map, poorEconomy);
        assertThrows(InsufficientFundsException.class,
            () -> poorService.buildRoad(9, 10));
    }

    @Test
    void capitalUnchangedAfterFailedBuild() {
        Economy poorEconomy = new Economy(100L);
        RoadService poorService = new RoadService(map, poorEconomy);
        try {
            poorService.buildRoad(9, 10);
        } catch (Exception e) {
            // expected
        }
        assertEquals(100L, poorEconomy.getCapital());
    }

    @Test
    void buildRoadOnForestChargesClearingCost() throws Exception {
        map.setTileType(9, 10, TileType.FOREST);
        roadService.buildRoad(9, 10);
        assertEquals(50_000L - RoadService.FOREST_CLEARING_COST, economy.getCapital());
        assertEquals(TileType.ROAD, map.getTile(9, 10).getType());
    }

    @Test
    void buildRoadDisconnectedFromAnyAnchorThrows() {
        assertThrows(InvalidRoadConnectionException.class,
            () -> roadService.buildRoad(50, 50));
    }

    @Test
    void buildRoadConnectedThroughExistingRoadNetworkSucceeds() throws Exception {
        roadService.buildRoad(9, 10);
        roadService.buildRoad(8, 10);

        assertEquals(TileType.ROAD, map.getTile(8, 10).getType());
        assertEquals(50_000L - (2 * RoadService.ROAD_COST), economy.getCapital());
    }

    @Test
    void removeRoadSucceeds() throws Exception {
        roadService.buildRoad(9, 10);
        roadService.removeRoad(9, 10);
        assertEquals(TileType.EMPTY, map.getTile(9, 10).getType());
    }

    @Test
    void removeRoadOnNonRoadTileThrows() {
        assertThrows(IllegalStateException.class,
            () -> roadService.removeRoad(0, 0));
    }
}