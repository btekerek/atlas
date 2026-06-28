package com.atlas.model.vehicle;

import com.atlas.model.cargo.CargoCategory;
import com.atlas.model.cargo.CargoType;
import com.atlas.model.economy.Economy;
import com.atlas.model.economy.InsufficientFundsException;
import com.atlas.model.economy.TransactionType;
import com.atlas.model.map.City;
import com.atlas.model.map.Facility;
import com.atlas.model.map.FacilityRole;
import com.atlas.model.map.GameMap;
import com.atlas.model.map.Stop;
import com.atlas.model.map.TileType;
import com.atlas.model.route.Route;
import com.atlas.model.simulation.Tickable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages all vehicles on the map.
 * Moves each vehicle one step along its route on every tick.
 * Implements Tickable so it receives clock ticks from SimulationClock.
 *
 * <p>Also handles cargo pickup and delivery at stops. When a vehicle reaches
 * a target stop, the service:
 * <ol>
 *   <li>Unloads any cargo the stop's linked entity will accept (demanded
 *       good at a city, raw input at a processing facility).</li>
 *   <li>Loads new cargo if the vehicle is empty or has free capacity and the
 *       stop's linked entity has something compatible.</li>
 *   <li>Credits the economy a lump sum per unit delivered, based on each
 *       {@link CargoType}'s configured per-unit revenue.</li>
 * </ol>
 * Economy may be {@code null} in test contexts — the pickup/delivery logic
 * still runs so simulation behaviour is observable; only the revenue payout
 * is skipped.
 */
public class VehicleService implements Tickable {

    /** Ticks between each age increment for every vehicle. */
    private static final int AGE_TICK_PERIOD = 90;
    /** Base maintenance interval (ticks) for a brand-new vehicle (age 0). */
    private static final int MAINTENANCE_BASE_INTERVAL = 360;
    /** Minimum maintenance interval regardless of age. */
    private static final int MAINTENANCE_MIN_INTERVAL = 90;
    /** Grace period after maintenance completes before the next cycle begins. */
    private static final int MAINTENANCE_GRACE_TICKS = 40;

    private final GameMap gameMap;
    private final Economy economy;
    private final List<Vehicle> vehicles;
    /** Tracks the tick at which each vehicle's next maintenance is due. */
    private final Map<Vehicle, Long> nextMaintenanceTickByVehicle;
    /** Remembers each vehicle's home garage tile so it can return there. */
    private final Map<Vehicle, int[]> homeGarageByVehicle;
    private final Map<Vehicle, Integer> bridgeWaitTicksByVehicle;

    public VehicleService(GameMap gameMap) {
        this(gameMap, null);
    }

    public VehicleService(GameMap gameMap, Economy economy) {
        this.gameMap = gameMap;
        this.economy = economy;
        this.vehicles = new ArrayList<>();
        this.nextMaintenanceTickByVehicle = new IdentityHashMap<>();
        this.homeGarageByVehicle = new IdentityHashMap<>();
        this.bridgeWaitTicksByVehicle = new IdentityHashMap<>();
    }

    /**
     * Adds a vehicle to the map at its current position.
     */
    public void addVehicle(Vehicle vehicle) {
        vehicles.add(vehicle);
        gameMap.getTile(vehicle.getX(), vehicle.getY())
                .setType(TileType.ROAD);
    }

    /**
     * Registers a pre-built vehicle without modifying the underlying tile.
     * Used only by the persistence layer when restoring a saved game — the
     * map tiles are already in the correct state from the save file, and
     * re-running {@link #addVehicle} would overwrite things like a STOP tile
     * the vehicle happens to be parked on.
     */
    public void registerVehicle(Vehicle vehicle) {
        vehicles.add(vehicle);
    }

    /**
     * Buys a new vehicle of the given type and parks it at {@code (x, y)}.
     *
     * <p>Deducts the subclass's configured purchase price from the economy
     * before the vehicle is added to the world — if funds are insufficient,
     * {@link InsufficientFundsException} is thrown and no vehicle is created
     * or charged. When the service has no economy (test contexts), the
     * payment step is skipped but the vehicle is still created.
     *
     * <p>The vehicle starts in {@link VehicleState#IN_GARAGE} per the base
     * {@link Vehicle} constructor — the caller is expected to assign it a
     * route via {@link #assignRoute} to put it on the map. The tile at
     * {@code (x, y)} is expected to already be a GARAGE (or otherwise
     * traversable); unlike {@link #addVehicle}, this method does <em>not</em>
     * overwrite the tile to a ROAD.
     */
    public Vehicle purchaseVehicle(VehicleType type, int x, int y)
            throws InsufficientFundsException {
        Vehicle vehicle = switch (type) {
            case BUS -> new Bus(x, y);
            case MINIVAN -> new Minivan(x, y);
            case TRUCK -> new Truck(x, y);
            case FREIGHT_TRUCK -> new FreightTruck(x, y);
        };
        if (economy != null) {
            economy.deduct(vehicle.getPurchasePrice(), TransactionType.VEHICLE_PURCHASE);
        }
        registerVehicle(vehicle);
        return vehicle;
    }

    /**
     * Assigns a route to a vehicle and sets it moving.
     */
    public void assignRoute(Vehicle vehicle, Route route) {
        vehicle.setRoute(route);
        vehicle.setState(VehicleState.MOVING);
        route.resetIndex();
        Stop firstStop = route.getStops().get(0);
        vehicle.setX(firstStop.getX());
        vehicle.setY(firstStop.getY());
        // Record home garage and schedule first maintenance when route is assigned.
        rememberVehicleGarage(vehicle);
    }

    /**
     * Called every simulation tick.
     * Moves each active vehicle one step toward its next stop.
     */
    @Override
    public void onTick(long tickNumber) {
        for (Vehicle vehicle : vehicles) {
            // Age each vehicle periodically.
            if (tickNumber % AGE_TICK_PERIOD == 0) {
                vehicle.incrementAge();
            }

            // Trigger maintenance return when interval has elapsed.
            if (isMaintenanceDue(vehicle, tickNumber)
                    && vehicle.getState() != VehicleState.WAITING_FOR_MAINTENANCE) {
                vehicle.setState(VehicleState.WAITING_FOR_MAINTENANCE);
            }

            if (vehicle.getState() == VehicleState.WAITING_FOR_MAINTENANCE) {
                handleMaintenanceReturn(vehicle, tickNumber);
            } else if (vehicle.getState() == VehicleState.MOVING
                    && vehicle.getRoute() != null) {
                moveVehicle(vehicle);
            }
        }
    }

    private void handleMaintenanceReturn(Vehicle vehicle, long tickNumber) {
        int[] garage = homeGarageByVehicle.get(vehicle);
        if (garage == null) {
            // No known garage — complete maintenance in place.
            performMaintenance(vehicle, tickNumber);
            return;
        }
        if (vehicle.getX() == garage[0] && vehicle.getY() == garage[1]) {
            performMaintenance(vehicle, tickNumber);
            return;
        }
        // Move one step toward the garage tile.
        int[] step = findNextStepIncludingGarage(vehicle.getX(), vehicle.getY(), garage[0], garage[1]);
        if (step != null) {
            if (bridgeLimitAllowsMove(vehicle, step[0], step[1])) {
                vehicle.setX(step[0]);
                vehicle.setY(step[1]);
            }
        }   else {
            // Path blocked — complete maintenance wherever the vehicle is.
            performMaintenance(vehicle, tickNumber);
        }
    }

    private void performMaintenance(Vehicle vehicle, long tickNumber) {
        if (economy != null) {
            try {
                economy.deduct(vehicle.getMaintenanceCost(), TransactionType.VEHICLE_MAINTENANCE);
            } catch (InsufficientFundsException ex) {
                // Can't afford it — skip this cycle; try again next interval.
                scheduleNextMaintenance(vehicle, tickNumber);
                vehicle.setState(vehicle.getRoute() == null ? VehicleState.IN_GARAGE : VehicleState.MOVING);
                return;
            }
        }
        scheduleNextMaintenance(vehicle, tickNumber + MAINTENANCE_GRACE_TICKS);
        vehicle.setState(vehicle.getRoute() == null ? VehicleState.IN_GARAGE : VehicleState.MOVING);
    }

    private boolean isMaintenanceDue(Vehicle vehicle, long tickNumber) {
        Long dueTick = nextMaintenanceTickByVehicle.get(vehicle);
        if (dueTick == null) {
            scheduleNextMaintenance(vehicle, tickNumber);
            return false;
        }
        return tickNumber >= dueTick;
    }

    private void scheduleNextMaintenance(Vehicle vehicle, long fromTick) {
        // Interval shrinks by 2 ticks per age unit, down to the minimum.
        int interval = Math.max(MAINTENANCE_MIN_INTERVAL,
                MAINTENANCE_BASE_INTERVAL - (vehicle.getAge() * 2));
        nextMaintenanceTickByVehicle.put(vehicle, fromTick + interval);
    }

    private void rememberVehicleGarage(Vehicle vehicle) {
        int[] garage = isGarageTile(vehicle.getX(), vehicle.getY())
                ? new int[] { vehicle.getX(), vehicle.getY() }
                : findNearestGarageTile(vehicle.getX(), vehicle.getY());
        if (garage != null) {
            homeGarageByVehicle.put(vehicle, garage);
        }
        // Schedule first maintenance from now.
        scheduleNextMaintenance(vehicle, 0L);
    }

    private boolean isGarageTile(int x, int y) {
        return gameMap.isInBounds(x, y)
                && gameMap.getTile(x, y).getType() == TileType.GARAGE;
    }

    private int[] findNearestGarageTile(int x, int y) {
        int bestDist = Integer.MAX_VALUE;
        int[] best = null;
        for (int ix = 0; ix < gameMap.getWidth(); ix++) {
            for (int iy = 0; iy < gameMap.getHeight(); iy++) {
                if (gameMap.getTile(ix, iy).getType() == TileType.GARAGE) {
                    int dist = Math.abs(ix - x) + Math.abs(iy - y);
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = new int[] { ix, iy };
                    }
                }
            }
        }
        return best;
    }

    private void moveVehicle(Vehicle vehicle) {
        Stop target = vehicle.getRoute().getCurrentStop();

        int dx = Integer.signum(target.getX() - vehicle.getX());
        int dy = Integer.signum(target.getY() - vehicle.getY());

        if (dx == 0 && dy == 0) {
            handleStopArrival(vehicle, target);
            vehicle.getRoute().nextStop();
            return;
        }

        // Find next step along road path using BFS
        int[] nextStep = findNextStep(vehicle.getX(), vehicle.getY(), target.getX(), target.getY());
        if (nextStep == null)
            return;

        if (!bridgeLimitAllowsMove(vehicle, nextStep[0], nextStep[1])) {
            return;
        }

        vehicle.setX(nextStep[0]);
        vehicle.setY(nextStep[1]);
    }

    private boolean bridgeLimitAllowsMove(Vehicle vehicle, int nextX, int nextY) {
    int limit = bridgeSpeedLimitBetween(vehicle.getX(), vehicle.getY(), nextX, nextY);

    if (limit >= vehicle.getSpeed()) {
        bridgeWaitTicksByVehicle.remove(vehicle);
        return true;
    }

    int requiredTicks = Math.max(1, (int) Math.ceil(vehicle.getSpeed() / (double) limit));
    int waited = bridgeWaitTicksByVehicle.getOrDefault(vehicle, 0) + 1;

    if (waited >= requiredTicks) {
        bridgeWaitTicksByVehicle.remove(vehicle);
        return true;
    }

    bridgeWaitTicksByVehicle.put(vehicle, waited);
    return false;
}

private int bridgeSpeedLimitBetween(int currentX, int currentY, int nextX, int nextY) {
    int limit = Integer.MAX_VALUE;

    com.atlas.model.map.BridgeType currentBridge = gameMap.getBridgeTypeAt(currentX, currentY);
    com.atlas.model.map.BridgeType nextBridge = gameMap.getBridgeTypeAt(nextX, nextY);

    if (currentBridge != null) {
        limit = Math.min(limit, currentBridge.getSpeedLimit());
    }

    if (nextBridge != null) {
        limit = Math.min(limit, nextBridge.getSpeedLimit());
    }

    return limit == Integer.MAX_VALUE ? Integer.MAX_VALUE : Math.max(1, limit);
}

    private void handleStopArrival(Vehicle vehicle, Stop stop) {
        Facility facility = stop.getLinkedFacility();
        City city = stop.getLinkedCity();
        if (facility != null) {
            unloadToFacility(vehicle, facility);
            loadFromFacility(vehicle, facility);
        } else if (city != null) {
            unloadToCity(vehicle, city);
            loadFromCity(vehicle, city);
        }
    }

    private void unloadToFacility(Vehicle vehicle, Facility facility) {
        if (vehicle.isEmpty()) return;
        CargoType type = vehicle.getCargoType();
        FacilityRole role = facility.getRole();
        if (!role.getConsumes().contains(type)) return;

        int space = Facility.MAX_STOCK_PER_TYPE - facility.getStock(type);
        if (space <= 0) return;

        int delivered = vehicle.unload(Math.min(space, vehicle.getCargoAmount()));
        facility.addStock(type, delivered);
        payFreight(type, delivered);
    }

    private void loadFromFacility(Vehicle vehicle, Facility facility) {
        int free = vehicle.getFreeCapacity();
        if (free <= 0) return;

        for (CargoType produced : facility.getRole().getProduces()) {
            if (!vehicle.canLoad(produced)) continue;
            int available = facility.getStock(produced);
            if (available <= 0) continue;

            int toLoad = Math.min(free, available);
            int taken = facility.takeStock(produced, toLoad);
            int loaded = vehicle.load(produced, taken);
            // Return any unloaded surplus back to stock (shouldn't happen in
            // practice, but defensive against future capacity bugs).
            if (loaded < taken) {
                facility.addStock(produced, taken - loaded);
            }
            free = vehicle.getFreeCapacity();
            if (free <= 0) break;
        }
    }

    private void unloadToCity(Vehicle vehicle, City city) {
        if (vehicle.isEmpty()) return;
        CargoType type = vehicle.getCargoType();
        CargoCategory category = type.getCategory();

        if (category != CargoCategory.PASSENGERS
                && category != CargoCategory.FINISHED_GOOD) {
            return;
        }

        int delivered = vehicle.unload(vehicle.getCargoAmount());
        if (delivered <= 0) return;
        city.recordDelivery(type, delivered);

        if (category == CargoCategory.PASSENGERS) {
            payPassenger(type, delivered);
        } else {
            payFreight(type, delivered);
        }
    }

    private void loadFromCity(Vehicle vehicle, City city) {
        if (!vehicle.canCarryCategory(CargoCategory.PASSENGERS)) return;
        int free = vehicle.getFreeCapacity();
        if (free <= 0) return;
        vehicle.load(CargoType.PASSENGERS, free);
    }

    private void payFreight(CargoType type, int units) {
        if (economy == null || units <= 0) return;
        long revenue = type.getRevenuePerUnit() * units;
        if (revenue > 0) {
            economy.earn(revenue, TransactionType.FREIGHT_DELIVERY);
        }
    }

    private void payPassenger(CargoType type, int units) {
        if (economy == null || units <= 0) return;
        long revenue = type.getRevenuePerUnit() * units;
        if (revenue > 0) {
            economy.earn(revenue, TransactionType.PASSENGER_DELIVERY);
        }
    }

    /** BFS step that also allows traversal through GARAGE tiles (for maintenance return). */
    private int[] findNextStepIncludingGarage(int startX, int startY, int endX, int endY) {
        java.util.List<int[]> path = bfsFullPathIncludingGarage(startX, startY, endX, endY);
        if (path == null || path.size() < 2) return null;
        return path.get(1);
    }

    private java.util.List<int[]> bfsFullPathIncludingGarage(int startX, int startY, int endX, int endY) {
        java.util.Queue<int[]> queue = new java.util.LinkedList<>();
        java.util.Map<String, int[]> cameFrom = new java.util.HashMap<>();
        queue.add(new int[] { startX, startY });
        cameFrom.put(startX + "," + startY, null);
        int[][] dirs = { { 0, 1 }, { 0, -1 }, { 1, 0 }, { -1, 0 } };
        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            if (cur[0] == endX && cur[1] == endY) {
                java.util.List<int[]> path = new java.util.ArrayList<>();
                int[] step = new int[] { endX, endY };
                while (step != null) {
                    path.add(0, step);
                    step = cameFrom.get(step[0] + "," + step[1]);
                }
                return path;
            }
            for (int[] d : dirs) {
                int nx = cur[0] + d[0];
                int ny = cur[1] + d[1];
                String key = nx + "," + ny;
                if (gameMap.isInBounds(nx, ny) && !cameFrom.containsKey(key)) {
                    TileType t = gameMap.getTile(nx, ny).getType();
                    if (t == TileType.ROAD || t == TileType.STOP
                            || t == TileType.BRIDGE || t == TileType.CITY
                            || t == TileType.GARAGE) {
                        cameFrom.put(key, new int[] { cur[0], cur[1] });
                        queue.add(new int[] { nx, ny });
                    }
                }
            }
        }
        return null;
    }

    private int[] findNextStep(int startX, int startY, int endX, int endY) {
        java.util.List<int[]> path = findFullPath(startX, startY, endX, endY);
        if (path == null || path.size() < 2) return null;
        return path.get(1);
    }

    private java.util.List<int[]> findFullPath(int startX, int startY, int endX, int endY) {
        boolean swap = (startY > endY) || (startY == endY && startX > endX);
        int sx = swap ? endX : startX;
        int sy = swap ? endY : startY;
        int ex = swap ? startX : endX;
        int ey = swap ? startY : endY;
        java.util.List<int[]> path = bfsFullPath(sx, sy, ex, ey);
        if (path == null) return null;
        if (swap) java.util.Collections.reverse(path);
        return path;
    }

    private java.util.List<int[]> bfsFullPath(int startX, int startY, int endX, int endY) {
        java.util.Queue<int[]> queue = new java.util.LinkedList<>();
        java.util.Map<String, int[]> cameFrom = new java.util.HashMap<>();
        queue.add(new int[] { startX, startY });
        cameFrom.put(startX + "," + startY, null);
        int[][] dirs = { { 0, 1 }, { 0, -1 }, { 1, 0 }, { -1, 0 } };

        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            if (cur[0] == endX && cur[1] == endY) {
                java.util.List<int[]> path = new java.util.ArrayList<>();
                int[] step = new int[] { endX, endY };
                while (step != null) {
                    path.add(0, step);
                    step = cameFrom.get(step[0] + "," + step[1]);
                }
                return path;
            }
            for (int[] d : dirs) {
                int nx = cur[0] + d[0];
                int ny = cur[1] + d[1];
                String key = nx + "," + ny;
                if (gameMap.isInBounds(nx, ny) && !cameFrom.containsKey(key)) {
                    TileType type = gameMap.getTile(nx, ny).getType();
                    if (type == TileType.ROAD || type == TileType.STOP
                            || type == TileType.BRIDGE || type == TileType.CITY) {
                        cameFrom.put(key, new int[] { cur[0], cur[1] });
                        queue.add(new int[] { nx, ny });
                    }
                }
            }
        }
        return null; // No path found
    }

    public List<Vehicle> getVehicles() {
        return Collections.unmodifiableList(vehicles);
    }
}