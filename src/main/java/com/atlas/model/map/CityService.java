package com.atlas.model.map;

import com.atlas.model.cargo.CargoType;
import com.atlas.model.simulation.Tickable;

import java.util.Random;

/**
 * Drives the slow random walk of city demand over time.
 *
 * <p>Per the spec, "demands change over time, but not instantly (slow increase
 * or decrease)" — so we move every configured demand by a small bounded delta
 * every {@link #DRIFT_PERIOD_TICKS} ticks. Cities that never had a demand for
 * a cargo type won't spontaneously develop one; this keeps the player's
 * long-term routing decisions (passenger vs steel vs paper) stable while
 * still forcing them to adapt volumes.
 *
 * <p>The RNG is seeded per instance for deterministic testability. Production
 * builds pass no seed and get a time-based one.
 */
public class CityService implements Tickable {

    /** Ticks between demand drift events. ~15s at 2 tps, longer at NORMAL speed. */
    public static final int DRIFT_PERIOD_TICKS = 30;

    /** Max magnitude of a single drift step. Keep small so drift is "slow". */
    private static final double MAX_STEP = 0.4;

    private final GameMap gameMap;
    private final Random random;

    public CityService(GameMap gameMap) {
        this(gameMap, new Random());
    }

    public CityService(GameMap gameMap, Random random) {
        this.gameMap = gameMap;
        this.random = random;
    }

    @Override
    public void onTick(long tickNumber) {
        if (tickNumber == 0 || tickNumber % DRIFT_PERIOD_TICKS != 0) {
            return;
        }
        for (City city : gameMap.getCities()) {
            driftCity(city);
        }
    }

    private void driftCity(City city) {
        // Only drift cargo types that were originally seeded - otherwise a
        // paper-mill city could spontaneously start demanding iron ore.
        for (CargoType type : city.getDemandSnapshot().keySet()) {
            double delta = (random.nextDouble() * 2 - 1) * MAX_STEP;
            city.driftDemand(type, delta);
        }
    }
}
