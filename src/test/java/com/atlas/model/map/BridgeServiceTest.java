package com.atlas.model.map;

import com.atlas.model.economy.Economy;
import com.atlas.model.economy.InsufficientFundsException;
import com.atlas.model.economy.TransactionType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BridgeServiceTest {

    @Test
    void bridgeTypesHaveDifferentCostsDistancesAndSpeedLimits() {
        assertTrue(BridgeType.WOODEN.getCostPerTile() < BridgeType.STONE.getCostPerTile());
        assertTrue(BridgeType.STONE.getCostPerTile() < BridgeType.STEEL.getCostPerTile());

        assertTrue(BridgeType.WOODEN.getMaxDistance() < BridgeType.STONE.getMaxDistance());
        assertTrue(BridgeType.STONE.getMaxDistance() < BridgeType.STEEL.getMaxDistance());

        assertTrue(BridgeType.WOODEN.getSpeedLimit() < BridgeType.STONE.getSpeedLimit());
        assertTrue(BridgeType.STONE.getSpeedLimit() < BridgeType.STEEL.getSpeedLimit());
    }

    @Test
    void buildBridgeAcrossBoundedWaterSpanSucceedsAndChargesCost()
            throws InvalidBridgePlacementException, InsufficientFundsException {
        GameMap map = new GameMap(28, 28);
        Economy economy = new Economy(50_000L);
        BridgeService service = new BridgeService(map, economy);

        map.setTileType(9, 20, TileType.ROAD);
        map.setTileType(10, 20, TileType.WATER);
        map.setTileType(11, 20, TileType.WATER);
        map.setTileType(12, 20, TileType.ROAD);

        BridgeService.BridgeBuildResult result = service.buildBridge(10, 20, BridgeType.STONE);

        assertEquals(BridgeType.STONE, result.bridgeType());
        assertEquals(2, result.distance());
        assertEquals(TileType.BRIDGE, map.getTile(10, 20).getType());
        assertEquals(TileType.BRIDGE, map.getTile(11, 20).getType());
        assertEquals(BridgeType.STONE, map.getBridgeTypeAt(10, 20));
        assertEquals(50_000L - (2 * BridgeType.STONE.getCostPerTile()), economy.getCapital());
        assertEquals(TransactionType.BRIDGE_BUILD, economy.getTransactions().get(0).getType());
    }

    @Test
    void woodenBridgeRejectsTooLongCrossing() {
        GameMap map = new GameMap(28, 28);
        BridgeService service = new BridgeService(map, new Economy(50_000L));

        map.setTileType(9, 20, TileType.ROAD);

        for (int x = 10; x <= 12; x++) {
            map.setTileType(x, 20, TileType.WATER);
        }

        map.setTileType(13, 20, TileType.ROAD);

        InvalidBridgePlacementException ex = assertThrows(
                InvalidBridgePlacementException.class,
                () -> service.buildBridge(11, 20, BridgeType.WOODEN)
        );

        assertTrue(ex.getMessage().contains("at most"));
    }

    @Test
    void bridgeRequiresRoadNetworkOnBothBanks() {
        GameMap map = new GameMap(28, 28);
        BridgeService service = new BridgeService(map, new Economy(50_000L));

        map.setTileType(10, 20, TileType.WATER);
        map.setTileType(11, 20, TileType.WATER);

        assertThrows(
                InvalidBridgePlacementException.class,
                () -> service.buildBridge(10, 20, BridgeType.STEEL)
        );
    }

    @Test
    void insufficientFundsDoNotMutateWaterTiles() {
        GameMap map = new GameMap(28, 28);
        BridgeService service = new BridgeService(map, new Economy(1L));

        map.setTileType(9, 20, TileType.ROAD);
        map.setTileType(10, 20, TileType.WATER);
        map.setTileType(11, 20, TileType.ROAD);

        assertThrows(
                InsufficientFundsException.class,
                () -> service.buildBridge(10, 20, BridgeType.WOODEN)
        );

        assertEquals(TileType.WATER, map.getTile(10, 20).getType());
    }
}