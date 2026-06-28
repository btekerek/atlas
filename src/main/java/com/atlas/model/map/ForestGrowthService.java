package com.atlas.model.map;

import com.atlas.model.simulation.Tickable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
 
/**
 * Simulates natural forest growth over time.
 *
 * <p>Rules:
 * <ul>
 *   <li>Forest tiles can grow their tree count from 1 up to 4.</li>
 *   <li>Existing forest can spread to adjacent EMPTY tiles.</li>
 * </ul>
 */
public class ForestGrowthService implements Tickable {

    private static final long DEFAULT_GROWTH_PERIOD = 24;
    private static final long DEFAULT_SPREAD_PERIOD = 30;
    private static final double DEFAULT_GROWTH_CHANCE = 0.18;
    private static final double DEFAULT_SPREAD_CHANCE = 0.14;

    private final GameMap gameMap;
    private final long growthPeriod;
    private final long spreadPeriod;
    private final double growthChance;
    private final double spreadChance;
    private final Random random;

    public ForestGrowthService(GameMap gameMap) {
        this(gameMap,
                DEFAULT_GROWTH_PERIOD,
                DEFAULT_SPREAD_PERIOD,
                DEFAULT_GROWTH_CHANCE,
                DEFAULT_SPREAD_CHANCE,
                new Random(0xF01235L));
    }

    ForestGrowthService(
            GameMap gameMap,
            long growthPeriod,
            long spreadPeriod,
            double growthChance,
            double spreadChance,
            Random random) {
        this.gameMap = gameMap;
        this.growthPeriod = Math.max(1L, growthPeriod);
        this.spreadPeriod = Math.max(1L, spreadPeriod);
        this.growthChance = clampProbability(growthChance);
        this.spreadChance = clampProbability(spreadChance);
        this.random = random;
    }

    @Override
    public void onTick(long tickNumber) {
        if (tickNumber % growthPeriod == 0) {
            growExistingForest();
        }
        if (tickNumber % spreadPeriod == 0) {
            spreadForestToAdjacentEmptyTiles();
        }
    }

    private void growExistingForest() {
        for (int x = 0; x < gameMap.getWidth(); x++) {
            for (int y = 0; y < gameMap.getHeight(); y++) {
                Tile tile = gameMap.getTile(x, y);
                if (tile.getType() != TileType.FOREST) continue;
                int trees = tile.getTreeCount();
                if (trees <= 0) {
                    tile.setTreeCount(1);
                    continue;
                }
                if (trees < 4 && random.nextDouble() < growthChance) {
                    tile.setTreeCount(trees + 1);
                }
            }
        }
    }

    private void spreadForestToAdjacentEmptyTiles() {
        Set<String> candidatesSeen = new HashSet<>();
        List<int[]> candidates = new ArrayList<>();
        int[][] dirs = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

        for (int x = 0; x < gameMap.getWidth(); x++) {
            for (int y = 0; y < gameMap.getHeight(); y++) {
                Tile tile = gameMap.getTile(x, y);
                if (tile.getType() != TileType.FOREST) continue;

                for (int[] d : dirs) {
                    int nx = x + d[0];
                    int ny = y + d[1];
                    if (!gameMap.isInBounds(nx, ny)) continue;
                    if (gameMap.getTile(nx, ny).getType() != TileType.EMPTY) continue;

                    String key = nx + "," + ny;
                    if (candidatesSeen.add(key)) {
                        candidates.add(new int[] { nx, ny });
                    }
                }
            }
        }

        if (candidates.isEmpty()) return;

        Collections.shuffle(candidates, random);
        int attempts = Math.max(1, candidates.size() / 12);
        for (int i = 0; i < attempts && i < candidates.size(); i++) {
            if (random.nextDouble() > spreadChance) continue;
            int[] cell = candidates.get(i);
            Tile tile = gameMap.getTile(cell[0], cell[1]);
            if (tile.getType() == TileType.EMPTY) {
                tile.setType(TileType.FOREST);
                tile.setTreeCount(1);
            }
        }
    }

    private static double clampProbability(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}