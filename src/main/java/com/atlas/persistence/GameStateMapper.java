package com.atlas.persistence;

import com.atlas.model.cargo.CargoType;
import com.atlas.model.economy.Economy;
import com.atlas.model.economy.Transaction;
import com.atlas.model.economy.TransactionType;
import com.atlas.model.map.City;
import com.atlas.model.map.Facility;
import com.atlas.model.map.FacilityRole;
import com.atlas.model.map.GameMap;
import com.atlas.model.map.Garage;
import com.atlas.model.map.GarageService;
import com.atlas.model.map.Stop;
import com.atlas.model.map.StopService;
import com.atlas.model.map.Tile;
import com.atlas.model.map.TileType;
import com.atlas.model.route.Route;
import com.atlas.model.route.RouteService;
import com.atlas.model.simulation.SimulationClock;
import com.atlas.model.simulation.TimeSpeed;
import com.atlas.model.vehicle.Bus;
import com.atlas.model.vehicle.FreightTruck;
import com.atlas.model.vehicle.Minivan;
import com.atlas.model.vehicle.Truck;
import com.atlas.model.vehicle.Vehicle;
import com.atlas.model.vehicle.VehicleService;
import com.atlas.model.vehicle.VehicleState;
import com.atlas.model.vehicle.VehicleType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Translates between the live game services and the {@link SaveData} DTO.
 *
 * <p>Intentionally stateless — every method is pure with respect to its
 * arguments. This keeps the serialization boundary obvious and testable:
 * {@link #capture} takes a running game and returns a frozen snapshot;
 * {@link #restore} takes a snapshot and populates a freshly-constructed set
 * of services with its contents.
 *
 * <p>Cross-references (vehicle→route, route→stops) are resolved through
 * identity maps at capture time and index lookups at restore time.
 */
public final class GameStateMapper {

    private GameStateMapper() { }

    // ----- Capture -----------------------------------------------------

    /**
     * Freezes the current state of every live game service into a
     * {@link SaveData} snapshot. Does not mutate any input.
     */
    public static SaveData capture(
            GameMap gameMap,
            Economy economy,
            SimulationClock clock,
            StopService stopService,
            GarageService garageService,
            RouteService routeService,
            VehicleService vehicleService,
            int stopCounter,
            int routeCounter) {

        SaveData.MapData mapData = captureMap(gameMap);
        SaveData.EconomyData economyData = captureEconomy(economy);
        SaveData.ClockData clockData = new SaveData.ClockData(
                clock.getSpeed().name(), clock.getTickCount());

        List<Stop> stops = stopService.getAllStops();
        List<SaveData.StopData> stopDtos = new ArrayList<>(stops.size());
        Map<Stop, Integer> stopIndex = new IdentityHashMap<>();
        for (int i = 0; i < stops.size(); i++) {
            Stop s = stops.get(i);
            stopDtos.add(new SaveData.StopData(s.getX(), s.getY(), s.getName()));
            stopIndex.put(s, i);
        }

        List<SaveData.GarageData> garageDtos = new ArrayList<>();
        for (Garage g : garageService.getGarages()) {
            garageDtos.add(new SaveData.GarageData(g.getX(), g.getY()));
        }

        List<Route> routes = routeService.getRoutes();
        List<SaveData.RouteData> routeDtos = new ArrayList<>(routes.size());
        Map<Route, Integer> routeIdx = new IdentityHashMap<>();
        for (int i = 0; i < routes.size(); i++) {
            Route r = routes.get(i);
            routeIdx.put(r, i);
            List<Integer> stopIndices = new ArrayList<>(r.getStops().size());
            for (Stop s : r.getStops()) {
                Integer idx = stopIndex.get(s);
                if (idx == null) {
                    throw new IllegalStateException(
                            "Route '" + r.getName() + "' references stop "
                                    + s + " which is not registered with StopService");
                }
                stopIndices.add(idx);
            }
            routeDtos.add(new SaveData.RouteData(
                    r.getName(), stopIndices, r.getCurrentStopIndex(), r.getDirection()));
        }

        List<SaveData.VehicleData> vehicleDtos = new ArrayList<>();
        for (Vehicle v : vehicleService.getVehicles()) {
            Integer routeIndex = v.getRoute() == null ? null : routeIdx.get(v.getRoute());
            String cargoTypeName = v.getCargoType() == null ? null : v.getCargoType().name();
            vehicleDtos.add(new SaveData.VehicleData(
                    v.getType().name(),
                    v.getX(), v.getY(),
                    v.getAge(),
                    v.getState().name(),
                    routeIndex,
                    cargoTypeName,
                    v.getCargoAmount()));
        }

        List<SaveData.FacilityData> facilityDtos = new ArrayList<>();
        for (Facility f : gameMap.getFacilities()) {
            Map<String, Integer> stockDto = new HashMap<>();
            for (Map.Entry<CargoType, Integer> e : f.getStockSnapshot().entrySet()) {
                stockDto.put(e.getKey().name(), e.getValue());
            }
            facilityDtos.add(new SaveData.FacilityData(
                    f.getX(), f.getY(), f.getWidth(), f.getHeight(),
                    f.getRole().name(), stockDto));
        }

        List<SaveData.CityData> cityDtos = new ArrayList<>();
        for (City c : gameMap.getCities()) {
            Map<String, Double> demandDto = new HashMap<>();
            for (Map.Entry<CargoType, Double> e : c.getDemandSnapshot().entrySet()) {
                demandDto.put(e.getKey().name(), e.getValue());
            }
            cityDtos.add(new SaveData.CityData(
                    c.getX(), c.getY(), c.getWidth(), c.getHeight(),
                    c.getName(), demandDto,
                    c.getPassengersDelivered(), c.getFreightDelivered()));
        }

        return new SaveData(
                SaveData.CURRENT_VERSION,
                System.currentTimeMillis(),
                mapData,
                economyData,
                clockData,
                stopDtos,
                garageDtos,
                routeDtos,
                vehicleDtos,
                facilityDtos,
                cityDtos,
                stopCounter,
                routeCounter);
    }

    private static SaveData.MapData captureMap(GameMap gameMap) {
    int w = gameMap.getWidth();
    int h = gameMap.getHeight();

    String[][] tileTypes = new String[w][h];
    int[][] treeCounts = new int[w][h];
    String[][] bridgeTypes = new String[w][h];

    for (int x = 0; x < w; x++) {
        for (int y = 0; y < h; y++) {
            Tile t = gameMap.getTile(x, y);

            tileTypes[x][y] = t.getType().name();
            treeCounts[x][y] = t.getTreeCount();
            bridgeTypes[x][y] = t.getBridgeType() == null ? null : t.getBridgeType().name();
        }
    }

    return new SaveData.MapData(w, h, tileTypes, treeCounts, bridgeTypes);
}

    private static SaveData.EconomyData captureEconomy(Economy economy) {
        List<SaveData.TransactionData> txDtos = new ArrayList<>();
        for (Transaction t : economy.getTransactions()) {
            txDtos.add(new SaveData.TransactionData(
                    t.getAmount(),
                    t.getType().name(),
                    t.isIncome(),
                    t.getTimestamp().toEpochMilli()));
        }
        return new SaveData.EconomyData(
                economy.getCapital(), economy.isBankrupt(), txDtos);
    }

    // ----- Restore -----------------------------------------------------

    /**
     * Applies a {@link SaveData} snapshot onto freshly-constructed services.
     * Assumes all passed-in services are empty (as they are right after
     * {@code new XxxService(...)}).
     *
     * <p>The caller owns wiring — attaching economy listeners, registering
     * the vehicle service as a Tickable on the clock, and so on — because
     * those hooks are view-layer concerns.
     */
    public static void restore(
            SaveData save,
            GameMap gameMap,
            Economy economy,
            SimulationClock clock,
            StopService stopService,
            GarageService garageService,
            RouteService routeService,
            VehicleService vehicleService) {

        if (save.version() < 1 || save.version() > SaveData.CURRENT_VERSION) {
    throw new IllegalArgumentException(
            "Unsupported save format version: " + save.version()
                    + " (expected 1.." + SaveData.CURRENT_VERSION + ")");
}

        restoreMap(save.map(), gameMap);
        restoreFacilitiesAndCities(save, gameMap);
        restoreEconomy(save.economy(), economy);
        clock.setSpeed(TimeSpeed.valueOf(save.clock().speed()));
        clock.setTickCount(save.clock().tickCount());

        // Stops — register after facilities/cities so adjacency links resolve.
        List<Stop> liveStops = new ArrayList<>(save.stops().size());
        for (SaveData.StopData sd : save.stops()) {
            Stop stop = new Stop(sd.x(), sd.y(), sd.name());
            stopService.registerStop(stop);
            liveStops.add(stop);
        }
        stopService.setStopCounter(save.stopCounter());

        // Garages
        for (SaveData.GarageData gd : save.garages()) {
            garageService.registerGarage(new Garage(gd.x(), gd.y()));
        }

        // Routes — use the live Stop instances so Vehicle → Route → Stop
        // identity matches the StopService registry.
        List<Route> liveRoutes = new ArrayList<>(save.routes().size());
        for (SaveData.RouteData rd : save.routes()) {
            Route route = new Route(rd.name());
            for (Integer idx : rd.stopIndices()) {
                route.addStop(liveStops.get(idx));
            }
            route.restoreTraversalState(rd.currentStopIndex(), rd.direction());
            routeService.registerRoute(route);
            liveRoutes.add(route);
        }
        routeService.setRouteCounter(save.routeCounter());

        // Vehicles — dispatch subtype from the enum, then replay mutable state.
        for (SaveData.VehicleData vd : save.vehicles()) {
            VehicleType vt = VehicleType.valueOf(vd.vehicleType());
            Vehicle v = instantiateVehicle(vt, vd.x(), vd.y());
            v.setAge(vd.age());
            v.setState(VehicleState.valueOf(vd.state()));
            if (vd.routeIndex() != null) {
                v.setRoute(liveRoutes.get(vd.routeIndex()));
            }
            CargoType cargoType = vd.cargoType() == null
                    ? null : CargoType.valueOf(vd.cargoType());
            v.restoreCargo(cargoType, vd.cargoAmount());
            vehicleService.registerVehicle(v);
        }
    }

    /**
     * Replaces the GameMap's facility and city registries from the save.
     * Called right after tiles are restored so downstream code (stops,
     * services) sees a consistent world.
     */
    private static void restoreFacilitiesAndCities(SaveData save, GameMap gameMap) {
        List<Facility> facilities = new ArrayList<>();
        if (save.facilities() != null) {
            for (SaveData.FacilityData fd : save.facilities()) {
                Facility f = new Facility(fd.x(), fd.y(), fd.width(), fd.height(),
                        FacilityRole.valueOf(fd.role()));
                Map<CargoType, Integer> stock = new EnumMap<>(CargoType.class);
                if (fd.stock() != null) {
                    for (Map.Entry<String, Integer> e : fd.stock().entrySet()) {
                        if (e.getKey() == null || e.getValue() == null) continue;
                        stock.put(CargoType.valueOf(e.getKey()), e.getValue());
                    }
                }
                f.restoreStock(stock);
                facilities.add(f);
            }
        }

        List<City> cities = new ArrayList<>();
        if (save.cities() != null) {
            for (SaveData.CityData cd : save.cities()) {
                City c = new City(cd.x(), cd.y(), cd.width(), cd.height(), cd.name());
                Map<CargoType, Double> demand = new EnumMap<>(CargoType.class);
                if (cd.demand() != null) {
                    for (Map.Entry<String, Double> e : cd.demand().entrySet()) {
                        if (e.getKey() == null || e.getValue() == null) continue;
                        demand.put(CargoType.valueOf(e.getKey()), e.getValue());
                    }
                }
                c.restoreDemand(demand);
                c.restoreDeliveryCounters(cd.passengersDelivered(), cd.freightDelivered());
                cities.add(c);
            }
        }

        gameMap.restoreFacilitiesAndCities(facilities, cities);
    }

    private static void restoreMap(SaveData.MapData mapData, GameMap gameMap) {
    if (mapData.width() != gameMap.getWidth() || mapData.height() != gameMap.getHeight()) {
        throw new IllegalArgumentException(
                "Saved map dimensions (" + mapData.width() + "×" + mapData.height()
                        + ") don't match the provided GameMap ("
                        + gameMap.getWidth() + "×" + gameMap.getHeight() + ")");
    }

    for (int x = 0; x < mapData.width(); x++) {
        for (int y = 0; y < mapData.height(); y++) {
            Tile t = gameMap.getTile(x, y);

            t.setType(TileType.valueOf(mapData.tileTypes()[x][y]));
            t.setTreeCount(mapData.treeCounts()[x][y]);

            if (mapData.bridgeTypes() != null
                    && mapData.bridgeTypes()[x][y] != null
                    && (t.getType() == TileType.BRIDGE || t.getType() == TileType.STOP)) {
                t.setBridgeType(
                        com.atlas.model.map.BridgeType.valueOf(mapData.bridgeTypes()[x][y])
                );
            }
        }
    }
}

    private static void restoreEconomy(SaveData.EconomyData ed, Economy economy) {
        List<Transaction> txs = new ArrayList<>(ed.transactions().size());
        for (SaveData.TransactionData td : ed.transactions()) {
            txs.add(new Transaction(
                    td.amount(),
                    TransactionType.valueOf(td.type()),
                    td.isIncome(),
                    Instant.ofEpochMilli(td.timestampEpochMillis())));
        }
        economy.restoreState(ed.capital(), ed.bankrupt(), txs);
    }

    private static Vehicle instantiateVehicle(VehicleType type, int x, int y) {
        return switch (type) {
            case BUS            -> new Bus(x, y);
            case MINIVAN        -> new Minivan(x, y);
            case TRUCK          -> new Truck(x, y);
            case FREIGHT_TRUCK  -> new FreightTruck(x, y);
        };
    }
}
