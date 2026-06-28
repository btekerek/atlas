package com.atlas.model.map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ForestGrowthServiceTest {

    private GameMap map;

    @BeforeEach
    void setUp() {
        map = new GameMap(100, 55);
        for (int x = 0; x < map.getWidth(); x++) {
            for (int y = 0; y < map.getHeight(); y++) {
                if (map.getTile(x, y).getType() == TileType.FOREST) {
                    map.setTileType(x, y, TileType.EMPTY);
                    map.getTile(x, y).setTreeCount(0);
                }
            }
        }
    }

    @Test
    void forestTileTreeCountCanIncreaseUpToFour() {
        map.setTileType(22, 22, TileType.FOREST);
        map.getTile(22, 22).setTreeCount(1);

        ForestGrowthService growth = new ForestGrowthService(
                map,
                1,
                99,
                1.0,
                0.0,
                new Random(1));

        growth.onTick(1);
        growth.onTick(2);
        growth.onTick(3);
        growth.onTick(4);

        assertEquals(4, map.getTile(22, 22).getTreeCount());
    }

    @Test
    void forestCanSpreadToAdjacentEmptyTile() {
        map.setTileType(30, 30, TileType.FOREST);
        map.getTile(30, 30).setTreeCount(4);

        ForestGrowthService growth = new ForestGrowthService(
                map,
                99,
                1,
                0.0,
                1.0,
                new Random(2));

        growth.onTick(1);

        boolean spreadHappened =
                map.getTile(31, 30).getType() == TileType.FOREST
                        || map.getTile(29, 30).getType() == TileType.FOREST
                        || map.getTile(30, 31).getType() == TileType.FOREST
                        || map.getTile(30, 29).getType() == TileType.FOREST;

        assertTrue(spreadHappened, "Expected forest to spread to at least one adjacent EMPTY tile");
    }

    @Test
    void spreadDoesNotOverwriteNonEmptyTiles() {
        map.setTileType(40, 40, TileType.FOREST);
        map.getTile(40, 40).setTreeCount(4);
        map.setTileType(41, 40, TileType.ROAD);

        ForestGrowthService growth = new ForestGrowthService(
                map,
                99,
                1,
                0.0,
                1.0,
                new Random(3));

        growth.onTick(1);

        assertEquals(TileType.ROAD, map.getTile(41, 40).getType());
    }

    @Test
    void growthSeedsEmptyTreeCountToOne() {
        map.setTileType(10, 10, TileType.FOREST);
        map.getTile(10, 10).setTreeCount(0);

        ForestGrowthService growth = new ForestGrowthService(
                map,
                1,
                99,
                0.0,
                0.0,
                new Random(4));

        growth.onTick(1);

        assertEquals(1, map.getTile(10, 10).getTreeCount());
    }

    @Test
    void probabilitiesAreClampedToValidRange() {
        map.setTileType(12, 12, TileType.FOREST);
        map.getTile(12, 12).setTreeCount(1);
        map.setTileType(13, 12, TileType.EMPTY);

        ForestGrowthService growth = new ForestGrowthService(
                map,
                0,
                0,
                2.0,
                2.0,
                new Random(5));

        growth.onTick(1);

        assertTrue(map.getTile(12, 12).getTreeCount() >= 2,
                "growthChance >1 should clamp to 1.0 and always allow growth attempts");
        boolean spreadHappened =
            map.getTile(13, 12).getType() == TileType.FOREST
                || map.getTile(11, 12).getType() == TileType.FOREST
                || map.getTile(12, 13).getType() == TileType.FOREST
                || map.getTile(12, 11).getType() == TileType.FOREST;
        assertTrue(spreadHappened,
            "spreadChance >1 should clamp to 1.0 and allow spreading");
    }

    @Test
    void zeroProbabilityPreventsGrowthAndSpread() {
        map.setTileType(50, 50, TileType.FOREST);
        map.getTile(50, 50).setTreeCount(2);
        map.setTileType(51, 50, TileType.EMPTY);

        ForestGrowthService growth = new ForestGrowthService(
                map,
                1,
                1,
                -1.0,
                -1.0,
                new Random(6));

        growth.onTick(1);

        assertEquals(2, map.getTile(50, 50).getTreeCount());
        assertEquals(TileType.EMPTY, map.getTile(51, 50).getType());
    }
}