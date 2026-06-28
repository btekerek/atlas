package com.atlas.model.map;

import com.atlas.model.cargo.CargoType;
import com.atlas.model.simulation.Tickable;

/**
 * Drives facility production and consumption each tick.
 *
 * <p>Two cadences:
 * <ul>
 *   <li><b>Extractors</b> (MINE, FOREST_CAMP) add 1 unit of their output to
 *       stock every {@link #PRODUCTION_PERIOD_TICKS} ticks, up to
 *       {@link Facility#MAX_STOCK_PER_TYPE}. This keeps raw-material supply
 *       steady without requiring input.</li>
 *   <li><b>Processors</b> (STEEL_MILL, PAPER_MILL) consume 1 unit of each of
 *       their inputs and produce 1 unit of their output in the same tick, but
 *       only when they have all inputs in stock. They run on the same period
 *       so supply and demand move in matching rhythm.</li>
 * </ul>
 *
 * <p>Everything is driven by tick number modulo the period, so save/load stays
 * deterministic — no internal counters that could drift across a restore.
 */
public class FacilityService implements Tickable {

    /** Ticks between production cycles. At 2 tps this is one produced unit every ~2.5s. */
    public static final int PRODUCTION_PERIOD_TICKS = 5;

    private final GameMap gameMap;

    public FacilityService(GameMap gameMap) {
        this.gameMap = gameMap;
    }

    @Override
    public void onTick(long tickNumber) {
        if (tickNumber % PRODUCTION_PERIOD_TICKS != 0) {
            return;
        }
        for (Facility f : gameMap.getFacilities()) {
            tickFacility(f);
        }
    }

    private void tickFacility(Facility facility) {
        FacilityRole role = facility.getRole();

        // Processor: consume all inputs, then produce outputs.
        if (!role.getConsumes().isEmpty()) {
            if (!role.hasAllInputs(facility::getStock)) {
                return;
            }
            for (CargoType input : role.getConsumes()) {
                facility.takeStock(input, 1);
            }
        }

        for (CargoType output : role.getProduces()) {
            facility.addStock(output, 1);
        }
    }
}
