package com.atlas.model.map;

import com.atlas.model.cargo.CargoType;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * The kind of industrial work a {@link Facility} performs.
 *
 * <p>Each role declares what cargo types it <i>produces</i> (dropped into the
 * facility's stock every production tick) and what it <i>consumes</i> (pulled
 * from stock when processing a finished good). The supply chains:
 * <pre>
 *     MINE        → IRON_ORE  ─┐
 *                              ├→  STEEL_MILL  → STEEL   → (city demand)
 *     FOREST_CAMP → WOOD      ─┤
 *                              └→  PAPER_MILL  → PAPER   → (city demand)
 * </pre>
 *
 * <p>For simplicity each role has exactly one consumed input (possibly empty)
 * and one produced output. Adding multi-input chains later is just a matter of
 * broadening the sets without touching call sites, since services iterate.
 */
public enum FacilityRole {

    /** Extracts iron ore. No inputs. */
    MINE("Mine",
            EnumSet.noneOf(CargoType.class),
            EnumSet.of(CargoType.IRON_ORE)),

    /** Turns iron ore into steel. */
    STEEL_MILL("Steel mill",
            EnumSet.of(CargoType.IRON_ORE),
            EnumSet.of(CargoType.STEEL)),

    /** Harvests wood. No inputs. */
    FOREST_CAMP("Forest camp",
            EnumSet.noneOf(CargoType.class),
            EnumSet.of(CargoType.WOOD)),

    /** Turns wood into paper. */
    PAPER_MILL("Paper mill",
            EnumSet.of(CargoType.WOOD),
            EnumSet.of(CargoType.PAPER));

    private final String displayName;
    private final Set<CargoType> consumes;
    private final Set<CargoType> produces;

    FacilityRole(String displayName, Set<CargoType> consumes, Set<CargoType> produces) {
        this.displayName = displayName;
        this.consumes = Collections.unmodifiableSet(consumes);
        this.produces = Collections.unmodifiableSet(produces);
    }

    public String getDisplayName() {
        return displayName;
    }

    public Set<CargoType> getConsumes() {
        return consumes;
    }

    public Set<CargoType> getProduces() {
        return produces;
    }

    /**
     * True if this role can process a unit of output given its current
     * stockpiled inputs. Extractors (no consumed inputs) always return true.
     */
    public boolean hasAllInputs(java.util.function.ToIntFunction<CargoType> stockLookup) {
        for (CargoType c : consumes) {
            if (stockLookup.applyAsInt(c) <= 0) {
                return false;
            }
        }
        return true;
    }
}
