package com.atlas.model.map;

import com.atlas.model.cargo.CargoType;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * A 2×2 industrial site that produces and/or consumes {@link CargoType}s
 * according to its {@link FacilityRole}. Tiles inside a facility are marked
 * {@link TileType#FACILITY} on the {@link GameMap}; per the spec, vehicles
 * cannot drive through a facility — they pick up and drop off at stops placed
 * along the facility's edge.
 *
 * <p>State stored here:
 * <ul>
 *   <li><b>stock</b> — how many units of each cargo type are currently waiting
 *       at the facility. Producers add to stock each tick; consumers draw
 *       from stock when their input is present.</li>
 * </ul>
 *
 * <p>Capacity per cargo type is capped in {@code FacilityService} rather than
 * here, keeping this class a pure data holder that round-trips cleanly through
 * save/load.
 */
public class Facility {

    /** Hard cap per cargo type — prevents unvisited facilities from ballooning. */
    public static final int MAX_STOCK_PER_TYPE = 50;

    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private final FacilityRole role;
    private final Map<CargoType, Integer> stock;

    public Facility(int x, int y, int width, int height, FacilityRole role) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.role = role;
        this.stock = new EnumMap<>(CargoType.class);
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public FacilityRole getRole() { return role; }

    /** Returns the stock for the given cargo type (0 if none). */
    public int getStock(CargoType type) {
        Integer v = stock.get(type);
        return v == null ? 0 : v;
    }

    /**
     * Adds the given delta to stock, clamping at {@link #MAX_STOCK_PER_TYPE}
     * and zero. Returns the amount actually added (may be less than delta if
     * the cap was hit).
     */
    public int addStock(CargoType type, int delta) {
        int current = getStock(type);
        int next = Math.max(0, Math.min(MAX_STOCK_PER_TYPE, current + delta));
        stock.put(type, next);
        return next - current;
    }

    /**
     * Attempts to remove up to {@code amount} units from stock.
     * Returns how many units were actually removed.
     */
    public int takeStock(CargoType type, int amount) {
        if (amount <= 0) return 0;
        int current = getStock(type);
        int taken = Math.min(current, amount);
        stock.put(type, current - taken);
        return taken;
    }

    /**
     * Returns true if any tile in the facility's rectangle is at (tx, ty).
     * Used by the view/inspector layer to look up which facility a clicked
     * tile belongs to.
     */
    public boolean contains(int tx, int ty) {
        return tx >= x && tx < x + width && ty >= y && ty < y + height;
    }

    /** Read-only snapshot of current stock levels. Used by the UI and persistence. */
    public Map<CargoType, Integer> getStockSnapshot() {
        return Collections.unmodifiableMap(new EnumMap<>(stock));
    }

    /**
     * Replaces the current stock map wholesale. Used only by the persistence
     * layer when restoring a saved game.
     */
    public void restoreStock(Map<CargoType, Integer> restored) {
        stock.clear();
        if (restored != null) {
            for (Map.Entry<CargoType, Integer> e : restored.entrySet()) {
                if (e.getValue() != null && e.getValue() > 0) {
                    int clamped = Math.min(MAX_STOCK_PER_TYPE, Math.max(0, e.getValue()));
                    stock.put(e.getKey(), clamped);
                }
            }
        }
    }

    @Override
    public String toString() {
        return "Facility[" + role + " at (" + x + "," + y + ")]";
    }
}
